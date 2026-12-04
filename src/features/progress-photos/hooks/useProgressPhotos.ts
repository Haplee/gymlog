/**
 * Hooks React para gestión de fotos de progreso físico.
 *
 * Incluye:
 * - useProgressPhotos: lista completa con signed URLs (staleTime 45min, refetchOnWindowFocus)
 * - useProgressPhotosByMonth: fotos de un mes específico
 * - useMonthlyReminder: estado del recordatorio mensual (re-verifica al cambiar mes/visibilidad)
 * - useUploadProgressPhoto: mutación para subir foto
 * - useDeleteProgressPhoto: mutación para borrar foto
 * - useUpdateProgressPhoto: mutación para actualizar notas/peso
 * - useProgressMonths: meses disponibles para comparador
 */

import { useCallback, useEffect, useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useAuthStore } from '@features/auth/stores/authStore';
import { useTranslation } from 'react-i18next';
import {
  fetchProgressPhotos,
  fetchProgressPhotosByMonth,
  uploadProgressPhoto,
  deleteProgressPhoto,
  updateProgressPhoto,
  fetchProgressMonths,
  shouldShowMonthlyReminder,
  dismissMonthlyReminder,
  getMonthlyReminderState,
  setMonthlyReminderState,
  type ProgressPhotoInput,
} from '../utils/progressPhotosApi';

// ============================================================
// QUERY KEYS
// ============================================================
export const progressPhotosKeys = {
  all: ['progressPhotos'] as const,
  list: (userId: string) => [...progressPhotosKeys.all, 'list', userId] as const,
  byMonth: (userId: string, monthKey: string) =>
    [...progressPhotosKeys.all, 'month', userId, monthKey] as const,
  months: (userId: string) => [...progressPhotosKeys.all, 'months', userId] as const,
};

// ============================================================
// HOOK: Lista completa de fotos de progreso
// ============================================================
export function useProgressPhotos() {
  const user = useAuthStore((s) => s.user);

  return useQuery({
    queryKey: user?.id ? progressPhotosKeys.list(user.id) : ['progressPhotos', 'no-user'],
    queryFn: () => fetchProgressPhotos(user!.id),
    enabled: !!user?.id,
    staleTime: 1000 * 60 * 45, // 45 min (signed URLs expiran en 1h)
    refetchOnWindowFocus: true, // Refresca URLs al volver a la pestaña
    throwOnError: false, // No lanzar errores en render; manejo manual en UI
    retry: 1, // Solo un reintento para errores de red
  });
}

// ============================================================
// HOOK: Fotos de un mes específico
// ============================================================
export function useProgressPhotosByMonth(monthKey: string) {
  const user = useAuthStore((s) => s.user);

  return useQuery({
    queryKey: user?.id
      ? progressPhotosKeys.byMonth(user.id, monthKey)
      : ['progressPhotos', 'month', 'no-user'],
    queryFn: () => fetchProgressPhotosByMonth(user!.id, monthKey),
    enabled: !!user?.id && !!monthKey,
    staleTime: 1000 * 60 * 45,
    refetchOnWindowFocus: true,
  });
}

// ============================================================
// HOOK: Meses con fotos (para selector de comparador)
// ============================================================
export function useProgressMonths() {
  const user = useAuthStore((s) => s.user);
  const { i18n } = useTranslation();

  // Fallback a 'es' si i18n no está disponible (tests, etc.)
  const locale = i18n?.language ?? 'es';

  return useQuery({
    queryKey: user?.id
      ? progressPhotosKeys.months(user.id)
      : ['progressPhotos', 'months', 'no-user'],
    queryFn: () => fetchProgressMonths(user!.id, locale),
    enabled: !!user?.id,
    staleTime: 1000 * 60 * 10, // 10 min
  });
}

// ============================================================
// HOOK: Recordatorio mensual
// ============================================================
export function useMonthlyReminder() {
  const user = useAuthStore((s) => s.user);
  const [showReminder, setShowReminder] = useState(false);
  const [checked, setChecked] = useState(false);

  // Verificar si mostrar recordatorio al montar o cambiar usuario
  useEffect(() => {
    if (!user?.id) {
      queueMicrotask(() => {
        setShowReminder(false);
        setChecked(true);
      });
      return;
    }

    const checkReminder = async () => {
      const shouldShow = await shouldShowMonthlyReminder(user.id);
      queueMicrotask(() => {
        setShowReminder(shouldShow);
        setChecked(true);
      });
    };

    checkReminder();
  }, [user?.id]);

  // Re-verificar al cambiar de mes (cada hora) y al volver a la pestaña
  useEffect(() => {
    if (!user?.id) return;

    const checkReminder = async () => {
      const shouldShow = await shouldShowMonthlyReminder(user.id);
      setShowReminder(shouldShow);
    };

    // Intervalo cada hora para detectar cambio de mes
    const intervalId = window.setInterval(checkReminder, 1000 * 60 * 60);

    // Re-verificar al volver a la pestaña (visibilitychange)
    const onVisibilityChange = () => {
      if (document.visibilityState === 'visible') {
        checkReminder();
      }
    };
    document.addEventListener('visibilitychange', onVisibilityChange);

    return () => {
      window.clearInterval(intervalId);
      document.removeEventListener('visibilitychange', onVisibilityChange);
    };
  }, [user?.id]);

  const dismiss = useCallback(() => {
    dismissMonthlyReminder();
    setShowReminder(false);
  }, []);

  const reset = useCallback(() => {
    if (user?.id) {
      const state = getMonthlyReminderState();
      const monthKey = new Date().toISOString().substring(0, 7);
      state.dismissedMonths = state.dismissedMonths.filter((m) => m !== monthKey);
      setMonthlyReminderState(state);
      // Re-verificar
      shouldShowMonthlyReminder(user.id).then(setShowReminder);
    }
  }, [user]);

  return {
    showReminder,
    checked,
    dismiss,
    reset,
  };
}

// ============================================================
// HOOK: Mutación para subir foto de progreso
// ============================================================
export function useUploadProgressPhoto() {
  const queryClient = useQueryClient();
  const user = useAuthStore((s) => s.user);

  return useMutation({
    mutationFn: (input: ProgressPhotoInput) => {
      if (!user?.id) throw new Error('Usuario no autenticado');
      return uploadProgressPhoto(user.id, input);
    },
    onSuccess: (newPhoto) => {
      // Invalidar queries relacionadas
      if (user?.id) {
        queryClient.invalidateQueries({ queryKey: progressPhotosKeys.list(user.id) });
        queryClient.invalidateQueries({
          queryKey: progressPhotosKeys.byMonth(user.id, newPhoto.month_key),
        });
        queryClient.invalidateQueries({ queryKey: progressPhotosKeys.months(user.id) });
      }
    },
  });
}

// ============================================================
// HOOK: Mutación para borrar foto de progreso
// ============================================================
export function useDeleteProgressPhoto() {
  const queryClient = useQueryClient();
  const user = useAuthStore((s) => s.user);

  return useMutation({
    mutationFn: (photoId: string) => {
      if (!user?.id) throw new Error('Usuario no autenticado');
      return deleteProgressPhoto(user.id, photoId);
    },
    onSuccess: () => {
      // Invalidar queries relacionadas
      if (user?.id) {
        queryClient.invalidateQueries({ queryKey: progressPhotosKeys.list(user.id) });
        queryClient.invalidateQueries({ queryKey: progressPhotosKeys.months(user.id) });
      }
    },
  });
}

// ============================================================
// HOOK: Mutación para actualizar foto (notas/peso)
// ============================================================
export function useUpdateProgressPhoto() {
  const queryClient = useQueryClient();
  const user = useAuthStore((s) => s.user);

  return useMutation({
    mutationFn: ({
      photoId,
      updates,
    }: {
      photoId: string;
      updates: { notes?: string | null; weight_kg?: number | null };
    }) => {
      if (!user?.id) throw new Error('Usuario no autenticado');
      return updateProgressPhoto(user.id, photoId, updates);
    },
    onSuccess: (updatedPhoto) => {
      if (user?.id) {
        queryClient.invalidateQueries({ queryKey: progressPhotosKeys.list(user.id) });
        queryClient.invalidateQueries({
          queryKey: progressPhotosKeys.byMonth(user.id, updatedPhoto.month_key),
        });
      }
    },
  });
}

// ============================================================
// HOOK: Captura de foto (cámara/galería) con Capacitor
// ============================================================
export function useCaptureProgressPhoto() {
  const [capturing, setCapturing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const capture = useCallback(
    async (source: 'camera' | 'gallery' | 'prompt' = 'prompt'): Promise<File | null> => {
      setCapturing(true);
      setError(null);

      try {
        // En web, usar input file nativo
        if (typeof window !== 'undefined' && !window.Capacitor?.isNativePlatform?.()) {
          return await pickFileFromInput(source);
        }

        // En móvil (Capacitor)
        const { Camera, CameraResultType, CameraSource } = await import('@capacitor/camera');

        const result = await Camera.getPhoto({
          quality: 90,
          allowEditing: false,
          resultType: CameraResultType.Uri,
          source:
            source === 'camera'
              ? CameraSource.Camera
              : source === 'gallery'
                ? CameraSource.Photos
                : CameraSource.Prompt,
          correctOrientation: true,
          presentationStyle: 'popover',
        });

        if (!result.webPath) throw new Error('No se obtuvo la imagen');

        // Convertir URI a File
        const response = await fetch(result.webPath);
        const blob = await response.blob();
        const file = new File([blob], `progress-${Date.now()}.jpg`, { type: 'image/jpeg' });

        // Validar tamaño y tipo ANTES de devolver (bucket: 5MB, JPEG/PNG/WebP)
        const validation = validateImageFile(file);
        if (!validation.valid) {
          throw new Error(validation.error);
        }

        return file;
      } catch (err: unknown) {
        const e = err as { message?: string; code?: string };
        // Usuario canceló (no es error real)
        if (
          e.message?.includes('cancel') ||
          e.message?.includes('user cancelled') ||
          e.code === 'E_CANCELLED'
        ) {
          return null;
        }
        const msg = e.message || 'Error al capturar la foto';
        setError(msg);
        throw err;
      } finally {
        setCapturing(false);
      }
    },
    [],
  );

  return { capture, capturing, error };
}

// Helper para input file en web
function pickFileFromInput(
  source: 'camera' | 'gallery' | 'prompt' = 'prompt',
): Promise<File | null> {
  return new Promise((resolve) => {
    const input = document.createElement('input');
    input.type = 'file';
    input.accept = 'image/jpeg,image/png,image/webp';
    // Solo asignar capture='environment' cuando el usuario quiere la cámara
    if (source === 'camera') {
      input.capture = 'environment';
    }
    // Para 'gallery' o 'prompt', no asignar capture -> abre selector de galería/archivos nativo
    input.style.display = 'none';

    input.onchange = () => {
      const file = input.files?.[0] ?? null;
      document.body.removeChild(input);
      resolve(file);
    };

    input.oncancel = () => {
      document.body.removeChild(input);
      resolve(null);
    };

    document.body.appendChild(input);
    input.click();
  });
}

// Re-export validateImageFile for use in capture hook
import { validateImageFile } from '../utils/imageCompression';

declare global {
  interface Window {
    Capacitor?: {
      isNativePlatform?: () => boolean;
    };
  }
}
