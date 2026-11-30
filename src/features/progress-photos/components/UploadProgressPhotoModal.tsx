import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { m, AnimatePresence } from 'framer-motion';
import { useAuthStore } from '@features/auth/stores/authStore';
import { toast } from 'sonner';
import { Camera, Upload, Loader } from '@shared/components/icons';
import { Button } from '@shared/components/ui/Button';
import { Modal } from '@shared/components/ui/Modal';
import { Input } from '@shared/components/ui/Input';
import { useUploadProgressPhoto } from '../hooks/useProgressPhotos';
import { getLatestUserWeight } from '../utils/progressPhotosApi';
import { validateImageFile } from '../utils/imageCompression';
import { toLocalDateKey } from '@shared/lib/dateKeys';
import { useSettingsStore } from '@shared/stores/settingsStore';

interface UploadProgressPhotoModalProps {
  file: File;
  onClose: () => void;
  onSuccess: () => void;
}

type Pose = 'front' | 'side' | 'back' | 'other';

const POSE_LABELS: Record<Pose, string> = {
  front: 'Frontal',
  side: 'Perfil',
  back: 'Espalda',
  other: 'Otra',
};

export function UploadProgressPhotoModal({
  file,
  onClose,
  onSuccess,
}: UploadProgressPhotoModalProps) {
  const { t } = useTranslation();
  const user = useAuthStore((s) => s.user);
  const unitSystem = useSettingsStore((s) => s.unitSystem);
  // previewUrl se calcula en render para evitar useEffect con setState
  const previewUrl = URL.createObjectURL(file);
  const [pose, setPose] = useState<Pose>('front');
  const [photoDate, setPhotoDate] = useState<string>(toLocalDateKey(new Date()));
  const [weightKg, setWeightKg] = useState<string>('');
  const [notes, setNotes] = useState<string>('');
  const [loadingWeight, setLoadingWeight] = useState(false);
  const [showCameraPicker, setShowCameraPicker] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const uploadMutation = useUploadProgressPhoto();

  // Cargar peso automáticamente al montar
  /* eslint-disable react-hooks/set-state-in-effect -- legitimate data fetching pattern */
  useEffect(() => {
    if (!user?.id) return;
    setLoadingWeight(true);
    getLatestUserWeight(user.id)
      .then((latestWeight) => {
        if (latestWeight !== null) {
          setWeightKg(latestWeight.toString());
        }
      })
      .catch(() => {
        // Silenciar error, el usuario puede ingresar peso manual
      })
      .finally(() => {
        setLoadingWeight(false);
      });
  }, [user?.id]);
  /* eslint-enable react-hooks/set-state-in-effect */

  const handleChangePhoto = () => {
    setShowCameraPicker(true);
  };

  const handlePickFromCamera = () => {
    setShowCameraPicker(false);
    // El flujo de cámara se maneja en el padre (StatsPage) mediante handleCapturePhoto
    // Aquí solo cerramos y dejamos que el padre maneje la captura
    onClose();
    // El padre re-abrirá el modal con el nuevo archivo
  };

  const handlePickFromGallery = () => {
    setShowCameraPicker(false);
    // Similar a cámara, el padre maneja la selección de galería
    onClose();
  };

  const handleSubmit = async () => {
    const validation = validateImageFile(file);
    if (!validation.valid) {
      setError(validation.error ?? 'Error de validación');
      return;
    }

    const weightValue = weightKg ? parseFloat(weightKg.replace(',', '.')) : null;
    if (
      weightValue !== null &&
      (!Number.isFinite(weightValue) || weightValue <= 0 || weightValue > 500)
    ) {
      setError(t('progressPhotos.upload.weight_invalid'));
      return;
    }

    if (notes.length > 500) {
      setError(t('progressPhotos.upload.notes_too_long'));
      return;
    }

    try {
      await uploadMutation.mutateAsync({
        photo_date: photoDate,
        pose,
        file,
        weight_kg: weightValue,
        notes: notes.trim() || null,
      });
      toast.success(t('progressPhotos.upload.success'));
      onSuccess();
      onClose();
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : t('common.error');
      setError(msg);
    }
  };

  const maxDate = toLocalDateKey(new Date());

  return (
    <Modal open onClose={onClose} title={t('progressPhotos.upload.title')} size="lg">
      <div className="space-y-5">
        {/* Previsualización con botón cambiar */}
        <div className="relative aspect-square rounded-lg overflow-hidden bg-surface-2">
          <img
            src={previewUrl}
            alt={t('progressPhotos.upload.preview_alt')}
            className="w-full h-full object-cover"
          />
          <button
            type="button"
            onClick={handleChangePhoto}
            className="absolute top-2 right-2 p-1.5 rounded-full bg-black/60 text-white hover:bg-black/70 transition-colors"
            aria-label={t('progressPhotos.upload.change_photo')}
          >
            <Camera className="h-5 w-5" />
          </button>
        </div>

        {/* Selector de pose - 4 botones táctiles */}
        <div className="space-y-2">
          <label className="label-caps text-fg-subtle block">
            {t('progressPhotos.upload.pose_label')}
          </label>
          <div
            className="grid grid-cols-4 gap-2"
            role="radiogroup"
            aria-label={t('progressPhotos.upload.pose_label')}
          >
            {(['front', 'side', 'back', 'other'] as const).map((p) => (
              <button
                key={p}
                type="button"
                role="radio"
                aria-checked={pose === p}
                onClick={() => setPose(p)}
                className={`min-h-11 flex flex-col items-center justify-center gap-1 rounded-lg border-2 transition-colors ${
                  pose === p
                    ? 'border-accent bg-accent/10 text-accent'
                    : 'border-line bg-surface-2 text-fg hover:border-accent/50'
                }`}
              >
                <span className="font-medium text-sm">{t(`progressPhotos.pose.${p}`)}</span>
                <span className="text-2xs text-fg-subtle">{POSE_LABELS[p]}</span>
              </button>
            ))}
          </div>
        </div>

        {/* Fecha */}
        <div>
          <label className="label-caps text-fg-subtle mb-1 block">
            {t('progressPhotos.upload.date_label')}
          </label>
          <Input
            type="date"
            value={photoDate}
            onChange={(e) => setPhotoDate(e.target.value)}
            max={maxDate}
            aria-label={t('progressPhotos.upload.date_label')}
          />
        </div>

        {/* Peso corporal */}
        <div>
          <label className="label-caps text-fg-subtle mb-1 block">
            {t('progressPhotos.upload.weight_label')}
            {loadingWeight && <Loader className="h-4 w-4 ml-1.5 animate-spin text-accent" />}
          </label>
          <Input
            type="number"
            step="0.1"
            min="0"
            max="500"
            value={weightKg}
            onChange={(e) => {
              setWeightKg(e.target.value.replace(/[^0-9.,]/g, '').replace(',', '.'));
              if (error) setError(null);
            }}
            placeholder={t('progressPhotos.upload.weight_placeholder')}
            inputMode="decimal"
            aria-label={t('progressPhotos.upload.weight_label')}
            disabled={loadingWeight}
          />
          {unitSystem === 'lb' && weightKg && (
            <p className="text-2xs text-fg-subtle mt-1">
              ≈ {(parseFloat(weightKg.replace(',', '.')) * 2.20462).toFixed(1)} lbs
            </p>
          )}
        </div>

        {/* Notas */}
        <div>
          <label className="label-caps text-fg-subtle mb-1 block">
            {t('progressPhotos.upload.notes_label')}
          </label>
          <textarea
            value={notes}
            onChange={(e) => {
              setNotes(e.target.value);
              if (error) setError(null);
            }}
            placeholder={t('progressPhotos.upload.notes_placeholder')}
            maxLength={500}
            rows={3}
            className="w-full bg-surface-2 border border-line-interactive rounded-lg px-4 py-3 text-base text-fg placeholder:text-fg-subtle focus:outline-none focus:border-accent transition-all duration-150 resize-none"
          />
          <p className="text-2xs text-fg-subtle mt-1 text-right">{notes.length}/500</p>
        </div>

        {/* Error inline */}
        {error && (
          <div className="rounded-lg bg-red-500/10 border border-red-500/30 p-3 text-red-400 text-sm">
            {error}
          </div>
        )}

        {/* Acciones */}
        <div className="flex justify-end gap-2 pt-2">
          <Button variant="secondary" onClick={onClose} disabled={uploadMutation.isPending}>
            {t('common.cancel')}
          </Button>
          <Button
            onClick={handleSubmit}
            loading={uploadMutation.isPending}
            disabled={uploadMutation.isPending}
          >
            {uploadMutation.isPending ? t('progressPhotos.upload.saving') : t('common.save')}
          </Button>
        </div>

        {/* Selector cámara/galería */}
        <AnimatePresence>
          {showCameraPicker && (
            <m.div
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: 10 }}
              className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm"
              onClick={() => setShowCameraPicker(false)}
              role="dialog"
              aria-modal="true"
            >
              <div
                className="w-full max-w-sm rounded-2xl bg-canvas p-4"
                onClick={(e) => e.stopPropagation()}
              >
                <h3 className="font-display text-lg font-bold text-fg mb-4">
                  {t('progressPhotos.capture.source_prompt')}
                </h3>
                <div className="grid grid-cols-2 gap-3">
                  <button
                    type="button"
                    onClick={handlePickFromCamera}
                    className="flex flex-col items-center gap-2 p-4 rounded-xl bg-surface-2 border border-line hover:border-accent/50 transition-colors"
                  >
                    <Camera className="h-8 w-8 text-accent" />
                    <span className="font-medium">{t('progressPhotos.capture.camera')}</span>
                  </button>
                  <button
                    type="button"
                    onClick={handlePickFromGallery}
                    className="flex flex-col items-center gap-2 p-4 rounded-xl bg-surface-2 border border-line hover:border-accent/50 transition-colors"
                  >
                    <Upload className="h-8 w-8 text-accent" />
                    <span className="font-medium">{t('progressPhotos.capture.gallery')}</span>
                  </button>
                </div>
                <button
                  type="button"
                  onClick={() => setShowCameraPicker(false)}
                  className="mt-4 w-full text-center text-fg-subtle"
                >
                  {t('common.cancel')}
                </button>
              </div>
            </m.div>
          )}
        </AnimatePresence>
      </div>
    </Modal>
  );
}
