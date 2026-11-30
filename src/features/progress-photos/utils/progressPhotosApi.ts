/**
 * API y hooks para gestión de fotos de progreso físico.
 *
 * Incluye:
 * - Subida a Storage privado con signed URLs
 * - CRUD en tabla progress_photos
 * - Autocompletado de peso desde última medición
 * - Eliminación atómica (DB primero, luego storage)
 * - Soporte para múltiples fotos por pose/mes
 */

import { supabase } from '@shared/lib/supabase';
import { devError, devLog } from '@shared/lib/devtools';
import type { CompressedImage } from './imageCompression';
import {
  generateStoragePath,
  getCurrentMonthKey,
  validateImageFile,
  formatMonthKey,
} from './imageCompression';

export interface ProgressPhoto {
  id: string;
  user_id: string;
  photo_date: string;
  month_key: string;
  pose: 'front' | 'side' | 'back' | 'other';
  storage_path: string;
  weight_kg: number | null;
  notes: string | null;
  created_at: string;
  // Campo calculado para UI
  signed_url?: string;
}

export interface ProgressPhotoInput {
  photo_date: string; // YYYY-MM-DD
  pose: 'front' | 'side' | 'back' | 'other';
  file: File;
  weight_kg?: number | null;
  notes?: string | null;
}

export interface ProgressPhotoUpdateInput {
  photo_date?: string; // YYYY-MM-DD
  pose?: 'front' | 'side' | 'back' | 'other';
  weight_kg?: number | null;
  notes?: string | null;
}

export interface MonthlyReminderState {
  hasPhotoThisMonth: boolean;
  dismissedMonths: string[]; // month_keys que el usuario ha pospuesto
}

/**
 * Obtiene el peso más reciente del usuario (RPC).
 * Devuelve null si no hay peso registrado.
 */
export async function getLatestUserWeight(userId: string): Promise<number | null> {
  try {
    const { data, error } = await supabase.rpc('get_latest_user_weight', {
      p_user_id: userId,
    });

    if (error) {
      devLog('[WARN] [getLatestUserWeight] RPC error:', error.message);
      return null;
    }

    return data ?? null;
  } catch (err) {
    devError('[getLatestUserWeight] Unexpected error:', err);
    return null;
  }
}

/**
 * Sube una foto de progreso: comprime, crea registro en DB, sube a Storage.
 * Devuelve la foto creada con signed URL lista para mostrar.
 * Orden: DB primero (con constraint UNIQUE), luego Storage.
 * Si falla Storage, se hace rollback en DB.
 */
export async function uploadProgressPhoto(
  userId: string,
  input: ProgressPhotoInput,
): Promise<ProgressPhoto> {
  // Validar archivo
  const validation = validateImageFile(input.file);
  if (!validation.valid) {
    throw new Error(validation.error);
  }

  // Comprimir imagen
  const compressed = await compressImageClient(input.file);

  // Generar ruta de storage
  const monthKey = input.photo_date.substring(0, 7); // YYYY-MM
  const storagePath = generateStoragePath(userId, monthKey, input.pose);

  // Determinar peso: usar el proporcionado o autocompletar desde última medición
  let weightKg = input.weight_kg ?? null;
  if (weightKg === null) {
    weightKg = await getLatestUserWeight(userId);
  }

  // 1. Insertar en base de datos PRIMERO (constraint UNIQUE evita duplicados)
  const { data, error } = await supabase
    .from('progress_photos')
    .insert({
      user_id: userId,
      photo_date: input.photo_date,
      month_key: monthKey,
      pose: input.pose,
      storage_path: storagePath,
      weight_kg: weightKg,
      notes: input.notes?.trim() || null,
    })
    .select()
    .single();

  if (error) {
    // Constraint violation (duplicate pose/month) -> error claro
    if (error.code === '23505') {
      throw new Error(
        'Ya existe una foto para esta pose este mes. Edita la existente o elige otra pose.',
      );
    }
    devError('[uploadProgressPhoto] DB insert error:', error);
    throw new Error('Error al guardar la foto. Inténtalo de nuevo.');
  }

  // 2. Subir a Storage (bucket privado)
  const { error: uploadError } = await supabase.storage
    .from('progress-photos')
    .upload(storagePath, compressed.file, {
      contentType: compressed.mimeType,
      upsert: false, // No sobrescribir: DB ya garantiza unicidad
    });

  if (uploadError) {
    // Rollback: borrar registro de DB si falla storage
    await supabase.from('progress_photos').delete().eq('id', data.id).eq('user_id', userId);
    devError('[uploadProgressPhoto] Storage upload error:', uploadError);
    throw new Error('Error al subir la imagen. Inténtalo de nuevo.');
  }

  // Generar signed URL para respuesta inmediata
  const signedUrl = await getSignedUrl(storagePath);

  devLog('[uploadProgressPhoto] Photo uploaded:', data.id);

  return {
    ...data,
    signed_url: signedUrl,
  };
}

/**
 * Comprime imagen en cliente (wrapper para usar en API).
 * Re-exporta para testing.
 */
export { compressImage } from './imageCompression';

async function compressImageClient(file: File): Promise<CompressedImage> {
  const { compressImage } = await import('./imageCompression');
  return compressImage(file);
}

/**
 * Obtiene una signed URL de 1 hora (3600s) para una foto en Storage.
 */
export async function getSignedUrl(storagePath: string): Promise<string> {
  const { data, error } = await supabase.storage
    .from('progress-photos')
    .createSignedUrl(storagePath, 3600); // 1 hora

  if (error || !data?.signedUrl) {
    devError('[getSignedUrl] Error:', error);
    throw new Error('No se pudo generar la URL de la imagen');
  }

  return data.signedUrl;
}

/**
 * Obtiene signed URLs para múltiples fotos (batch).
 */
export async function getSignedUrls(paths: string[]): Promise<Record<string, string>> {
  const { data, error } = await supabase.storage
    .from('progress-photos')
    .createSignedUrls(paths, 3600);

  if (error) {
    devError('[getSignedUrls] Error:', error);
    throw new Error('No se pudieron generar las URLs de las imágenes');
  }

  const urls: Record<string, string> = {};
  for (const item of data ?? []) {
    if (item.signedUrl && item.path) {
      urls[item.path] = item.signedUrl;
    }
  }

  return urls;
}

/**
 * Obtiene todas las fotos de progreso de un usuario, agrupadas por mes.
 * Incluye signed URLs para visualización inmediata.
 */
export async function fetchProgressPhotos(userId: string): Promise<ProgressPhoto[]> {
  const { data, error } = await supabase
    .from('progress_photos')
    .select('*')
    .eq('user_id', userId)
    .order('photo_date', { ascending: false });

  if (error) {
    devError('[fetchProgressPhotos] Error:', error);
    throw new Error('Error al cargar las fotos de progreso');
  }

  if (!data?.length) return [];

  // Obtener signed URLs en batch
  const paths = data.map((p) => p.storage_path);
  const urls = await getSignedUrls(paths);

  return data.map((photo) => ({
    ...photo,
    signed_url: urls[photo.storage_path] ?? null,
  }));
}

/**
 * Obtiene fotos de un mes específico.
 */
export async function fetchProgressPhotosByMonth(
  userId: string,
  monthKey: string,
): Promise<ProgressPhoto[]> {
  const { data, error } = await supabase
    .from('progress_photos')
    .select('*')
    .eq('user_id', userId)
    .eq('month_key', monthKey)
    .order('pose');

  if (error) {
    devError('[fetchProgressPhotosByMonth] Error:', error);
    throw new Error('Error al cargar las fotos del mes');
  }

  if (!data?.length) return [];

  const paths = data.map((p) => p.storage_path);
  const urls = await getSignedUrls(paths);

  return data.map((photo) => ({
    ...photo,
    signed_url: urls[photo.storage_path] ?? null,
  }));
}

/**
 * Elimina una foto de progreso: borra de BD primero, luego Storage.
 * Si falla Storage, el registro ya no existe (consistente).
 */
export async function deleteProgressPhoto(userId: string, photoId: string): Promise<void> {
  // Primero obtener la foto para saber el storage_path
  const { data: photo, error: fetchError } = await supabase
    .from('progress_photos')
    .select('storage_path')
    .eq('id', photoId)
    .eq('user_id', userId)
    .single();

  if (fetchError || !photo) {
    devError('[deleteProgressPhoto] Photo not found:', fetchError);
    throw new Error('Foto no encontrada');
  }

  // 1. Borrar de BD PRIMERO
  const { error: dbError } = await supabase
    .from('progress_photos')
    .delete()
    .eq('id', photoId)
    .eq('user_id', userId);

  if (dbError) {
    devError('[deleteProgressPhoto] DB delete error:', dbError);
    throw new Error('Error al eliminar la foto de la base de datos');
  }

  // 2. Borrar de Storage (best effort, no bloquea si falla)
  const { error: storageError } = await supabase.storage
    .from('progress-photos')
    .remove([photo.storage_path]);

  if (storageError) {
    devError('[deleteProgressPhoto] Storage delete error:', storageError);
    // No lanzamos error: la BD ya está limpia
  }

  devLog('[deleteProgressPhoto] Photo deleted:', photoId);
}

/**
 * Actualiza una foto existente: notas, peso, pose y/o fecha.
 * Si cambia photo_date, recalcula month_key.
 * Si cambia storage_path (no aplica aquí), regeneraría signed_url.
 */
export async function updateProgressPhoto(
  userId: string,
  photoId: string,
  updates: ProgressPhotoUpdateInput,
): Promise<ProgressPhoto> {
  // Si cambia photo_date, recalcular month_key
  const updateData: Record<string, unknown> = { ...updates };
  if (updates.photo_date) {
    updateData.month_key = updates.photo_date.substring(0, 7); // YYYY-MM
  }

  const { data, error } = await supabase
    .from('progress_photos')
    .update(updateData)
    .eq('id', photoId)
    .eq('user_id', userId)
    .select()
    .single();

  if (error) {
    devError('[updateProgressPhoto] Error:', error);
    throw new Error('Error al actualizar la foto');
  }

  // NO regenerar signed_url: la URL original sigue válida (1h)
  // Solo se regeneraría si cambia storage_path (no pasa en este update)

  return { ...data, signed_url: data.signed_url ?? null };
}

/**
 * Verifica si el usuario tiene foto para el mes actual.
 * Usado para el banner de recordatorio mensual.
 */
export async function hasPhotoThisMonth(userId: string): Promise<boolean> {
  const monthKey = getCurrentMonthKey();

  const { data, error } = await supabase
    .from('progress_photos')
    .select('id')
    .eq('user_id', userId)
    .eq('month_key', monthKey)
    .limit(1);

  if (error) {
    devError('[hasPhotoThisMonth] Error:', error);
    return false; // Fail-open: no bloquear al usuario
  }

  return (data?.length ?? 0) > 0;
}

/**
 * Obtiene el estado del recordatorio mensual desde localStorage.
 */
export function getMonthlyReminderState(): MonthlyReminderState {
  try {
    const stored = localStorage.getItem('progress-photos-reminder');
    if (stored) {
      return JSON.parse(stored) as MonthlyReminderState;
    }
  } catch {
    // Ignorar errores de parsing
  }
  return { hasPhotoThisMonth: false, dismissedMonths: [] };
}

/**
 * Guarda el estado del recordatorio mensual en localStorage.
 */
export function setMonthlyReminderState(state: MonthlyReminderState): void {
  try {
    localStorage.setItem('progress-photos-reminder', JSON.stringify(state));
  } catch {
    // Ignorar errores de storage
  }
}

/**
 * Marca el mes actual como pospuesto/ocultado para el recordatorio.
 * Limpia meses antiguos (>12 meses) para no crecer indefinidamente.
 * Solo guarda en localStorage si hay cambios reales.
 */
export function dismissMonthlyReminder(): void {
  const state = getMonthlyReminderState();
  const monthKey = getCurrentMonthKey();

  const hadMonth = state.dismissedMonths.includes(monthKey);
  if (!hadMonth) {
    state.dismissedMonths.push(monthKey);
  }

  // Limpiar meses > 12 meses atrás
  const cutoff = new Date();
  cutoff.setFullYear(cutoff.getFullYear() - 1);
  const cutoffKey = `${cutoff.getFullYear()}-${String(cutoff.getMonth() + 1).padStart(2, '0')}`;

  const originalLength = state.dismissedMonths.length;
  state.dismissedMonths = state.dismissedMonths.filter((m) => m >= cutoffKey);
  const cleanedOld = state.dismissedMonths.length !== originalLength;

  // Solo guardar si se añadió el mes actual o se limpiaron meses antiguos
  if (!hadMonth || cleanedOld) {
    setMonthlyReminderState(state);
  }
}

/**
 * Verifica si debe mostrarse el recordatorio mensual.
 * Se muestra si:
 * - Es día 1 o posterior del mes
 * - No hay foto subida este mes
 * - El usuario no ha pospuesto este mes
 */
export async function shouldShowMonthlyReminder(userId: string): Promise<boolean> {
  const today = new Date();
  const dayOfMonth = today.getDate();

  // Solo mostrar a partir del día 1 (podríamos cambiar a día 3, 7, etc.)
  if (dayOfMonth < 1) return false;

  const state = getMonthlyReminderState();
  const monthKey = getCurrentMonthKey();

  // Si ya pospuso este mes, no mostrar
  if (state.dismissedMonths.includes(monthKey)) return false;

  // Verificar si tiene foto este mes
  const hasPhoto = await hasPhotoThisMonth(userId);
  if (hasPhoto) return false;

  return true;
}

/**
 * Obtiene lista de meses con fotos para el selector de comparador.
 * Devuelve array de { monthKey, label, photos[] }
 * Recibe locale para formatear el mes correctamente.
 */
export async function fetchProgressMonths(
  userId: string,
  locale = 'es',
): Promise<
  Array<{
    monthKey: string;
    label: string;
    photos: ProgressPhoto[];
  }>
> {
  const photos = await fetchProgressPhotos(userId);

  // Agrupar por month_key
  const byMonth = new Map<string, ProgressPhoto[]>();
  for (const photo of photos) {
    const existing = byMonth.get(photo.month_key) ?? [];
    existing.push(photo);
    byMonth.set(photo.month_key, existing);
  }

  // Convertir a array ordenado descendente
  return Array.from(byMonth.entries())
    .map(([monthKey, monthPhotos]) => ({
      monthKey,
      label: formatMonthKey(monthKey, locale),
      photos: monthPhotos,
    }))
    .sort((a, b) => b.monthKey.localeCompare(a.monthKey));
}

// Re-exportar getCurrentMonthKey
export { getCurrentMonthKey };
