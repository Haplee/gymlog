import { supabase } from './supabase';

/** Escapa los comodines de LIKE/ILIKE para buscar el nombre literal. */
function escapeLikePattern(value: string): string {
  return value.replace(/[\\%_]/g, '\\$&');
}

/**
 * Busca un ejercicio por nombre (case-insensitive) considerando tanto los
 * ejercicios del usuario como los públicos (user_id IS NULL).
 * Devuelve el del usuario si existe; si no, el público; si no, null.
 */
async function findExerciseByName(userId: string, name: string): Promise<string | null> {
  const pattern = escapeLikePattern(name.trim());

  // 1) Primero busca ejercicio del usuario. `limit(1)` en vez de `maybeSingle`:
  // si ya hay duplicados históricos (carreras antiguas), `maybeSingle` devuelve
  // PGRST116 y bloquea la resolución; aquí basta con reutilizar el primero.
  const { data: userMatches, error: userErr } = await supabase
    .from('exercises')
    .select('id')
    .eq('user_id', userId)
    .ilike('name', pattern)
    .limit(1);
  if (userErr) throw userErr;
  const userExerciseId = userMatches?.[0]?.id;
  if (userExerciseId) return userExerciseId;

  // 2) Si no hay del usuario, busca ejercicio público (catálogo global)
  const { data: publicMatches, error: publicErr } = await supabase
    .from('exercises')
    .select('id')
    .is('user_id', null)
    .ilike('name', pattern)
    .limit(1);
  if (publicErr) throw publicErr;
  const publicExerciseId = publicMatches?.[0]?.id;
  if (publicExerciseId) return publicExerciseId;

  return null;
}

/**
 * Resuelve el id de un ejercicio custom por (usuario, nombre) o lo crea si no
 * existe. Idempotente y seguro frente a la restricción única (user_id, lower(name)):
 * - Primero busca coincidencia en ejercicios del usuario o públicos (case-insensitive).
 * - Si no existe, hace upsert con onConflict en (user_id, lower(name)) para
 *   garantizar idempotencia aunque la respuesta se pierda (reintentos outbox).
 * - El índice parcial WHERE user_id IS NOT NULL permite nombres iguales en el
 *   catálogo público (user_id IS NULL).
 */
export async function resolveOrCreateExercise(
  userId: string,
  name: string,
  muscleGroup: string,
): Promise<string> {
  const trimmed = name.trim();

  // 1) Buscar ejercicio existente (usuario o público)
  const existingId = await findExerciseByName(userId, trimmed);
  if (existingId) return existingId;

  // 2) No existe → upsert idempotente usando el índice único (user_id, lower(name))
  //    onConflict apunta a las columnas del índice parcial.
  const { data, error } = await supabase
    .from('exercises')
    .upsert(
      { name: trimmed, user_id: userId, muscle_group: muscleGroup },
      { onConflict: 'user_id,name' }, // coincide con el índice (user_id, lower(name))
    )
    .select('id')
    .single();

  if (!error && data?.id) return data.id;

  // 3) Fallback defensivo: si por alguna razón el upsert falla (p.ej. carrera
  //    extrema), re-buscar case-insensitive y reutilizar.
  const racedId = await findExerciseByName(userId, trimmed);
  if (racedId) return racedId;

  throw error ?? new Error('No se pudo crear el ejercicio');
}
