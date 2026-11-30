/**
 * Comparador Antes/Después de fotos de progreso.
 * Permite seleccionar dos fechas/meses distintos y comparar:
 * - Lado a lado (mobile: apilado, desktop: lado a lado)
 * - Slider deslizable (reveal)
 * Muestra diferencia de días y Δ kg entre ambas tomas.
 */

import { useState, useMemo, useCallback, useRef } from 'react';
import { useTranslation } from 'react-i18next';
import { m, AnimatePresence } from 'framer-motion';
import { X, Refresh, RowHorizontal, Sliders, Layout, Camera } from '@shared/components/icons';
import { Button } from '@shared/components/ui/Button';
import { Modal } from '@shared/components/ui/Modal';
import type { ProgressPhoto } from '../utils/progressPhotosApi';
import { formatMonthKey } from '../utils/imageCompression';
import { useWeight } from '@shared/hooks/useWeight';

interface ProgressComparisonProps {
  photos: ProgressPhoto[];
  onClose?: () => void;
  initialPhotoA?: ProgressPhoto;
  initialPhotoB?: ProgressPhoto;
}

type ViewMode = 'side-by-side' | 'slider';

export function ProgressComparison({
  photos,
  initialPhotoA,
  initialPhotoB,
}: ProgressComparisonProps) {
  const { t } = useTranslation();
  const [photoA, setPhotoA] = useState<ProgressPhoto | null>(initialPhotoA ?? null);
  const [photoB, setPhotoB] = useState<ProgressPhoto | null>(initialPhotoB ?? null);
  const [viewMode, setViewMode] = useState<ViewMode>('side-by-side');
  const [sliderPosition, setSliderPosition] = useState(50);
  const [showSelectorA, setShowSelectorA] = useState(false);
  const [showSelectorB, setShowSelectorB] = useState(false);
  const sliderRef = useRef<HTMLDivElement | null>(null);

  // Agrupar fotos por mes para el selector
  const photosByMonth = useMemo(() => {
    const groups = new Map<string, ProgressPhoto[]>();
    for (const photo of photos) {
      const existing = groups.get(photo.month_key) ?? [];
      existing.push(photo);
      groups.set(photo.month_key, existing);
    }
    return Array.from(groups.entries())
      .map(([monthKey, monthPhotos]) => ({
        monthKey,
        label: formatMonthKey(monthKey),
        photos: monthPhotos.sort((a, b) => b.photo_date.localeCompare(a.photo_date)),
      }))
      .sort((a, b) => b.monthKey.localeCompare(a.monthKey));
  }, [photos]);

  // Calcular diferencias (usar UTC noon para evitar problemas de zona horaria)
  const comparison = useMemo(() => {
    if (!photoA || !photoB) return null;

    const dateA = new Date(photoA.photo_date + 'T12:00:00Z');
    const dateB = new Date(photoB.photo_date + 'T12:00:00Z');
    const diffDays = Math.abs(
      Math.round((dateB.getTime() - dateA.getTime()) / (1000 * 60 * 60 * 24)),
    );

    let weightDiff: number | null = null;
    if (photoA.weight_kg !== null && photoB.weight_kg !== null) {
      weightDiff = photoB.weight_kg - photoA.weight_kg;
    }

    return {
      diffDays,
      weightDiff,
      earlier: dateA < dateB ? photoA : photoB,
      later: dateA < dateB ? photoB : photoA,
    };
  }, [photoA, photoB]);

  const handleSelectPhoto = useCallback((photo: ProgressPhoto, target: 'A' | 'B') => {
    if (target === 'A') {
      setPhotoA(photo);
      setShowSelectorA(false);
    } else {
      setPhotoB(photo);
      setShowSelectorB(false);
    }
  }, []);

  const handleSwap = useCallback(() => {
    setPhotoA(photoB);
    setPhotoB(photoA);
  }, [photoA, photoB]);

  const handleClear = useCallback((target: 'A' | 'B') => {
    if (target === 'A') setPhotoA(null);
    else setPhotoB(null);
  }, []);

  // Slider drag handler
  const handleSliderMouseDown = useCallback((_e: React.MouseEvent | React.TouchEvent) => {
    const handleMove = (clientX: number) => {
      if (!sliderRef.current) return;
      const rect = sliderRef.current.getBoundingClientRect();
      const position = ((clientX - rect.left) / rect.width) * 100;
      setSliderPosition(Math.max(0, Math.min(100, position)));
    };

    const handleUp = () => {
      window.removeEventListener('mousemove', onMouseMove);
      window.removeEventListener('mouseup', handleUp);
      window.removeEventListener('touchmove', onTouchMove);
      window.removeEventListener('touchend', handleUp);
    };

    const onMouseMove = (e: MouseEvent) => handleMove(e.clientX);
    const onTouchMove = (e: TouchEvent) => handleMove(e.touches[0].clientX);

    window.addEventListener('mousemove', onMouseMove);
    window.addEventListener('mouseup', handleUp);
    window.addEventListener('touchmove', onTouchMove, { passive: true });
    window.addEventListener('touchend', handleUp);
  }, []);

  if (photos.length === 0) {
    return (
      <div className="text-center py-12">
        <div className="mx-auto w-16 h-16 rounded-full bg-surface-2 flex items-center justify-center mb-4">
          <RowHorizontal className="h-8 w-8 text-fg-subtle" />
        </div>
        <h3 className="font-display text-lg font-bold text-fg mb-1">
          {t('progressPhotos.comparison.empty_title')}
        </h3>
        <p className="text-fg-subtle max-w-xs mx-auto">
          {t('progressPhotos.comparison.empty_desc')}
        </p>
      </div>
    );
  }

  return (
    <section className="space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h2 className="font-display text-xl font-bold text-fg">
            {t('progressPhotos.comparison.title')}
          </h2>
          <p className="text-sm text-fg-subtle">{t('progressPhotos.comparison.subtitle')}</p>
        </div>

        <div className="flex items-center gap-2">
          <Button
            variant="ghost"
            size="sm"
            onClick={() => setViewMode('side-by-side')}
            className={viewMode === 'side-by-side' ? 'bg-accent/10 text-accent' : ''}
          >
            <span className="hidden sm:inline">{t('progressPhotos.comparison.side_by_side')}</span>
            <span className="sm:hidden" aria-hidden="true">
              <Layout className="h-4 w-4" />
            </span>
          </Button>
          <Button
            variant="ghost"
            size="sm"
            onClick={() => setViewMode('slider')}
            className={viewMode === 'slider' ? 'bg-accent/10 text-accent' : ''}
          >
            <span className="hidden sm:inline">{t('progressPhotos.comparison.slider')}</span>
            <span className="sm:hidden" aria-hidden="true">
              <Sliders className="h-4 w-4" />
            </span>
          </Button>
        </div>
      </div>

      {/* Selectores de fotos */}
      <div className="grid grid-cols-2 gap-4">
        <PhotoSelector
          label={t('progressPhotos.comparison.photo_a')}
          photo={photoA}
          onSelect={() => setShowSelectorA(true)}
          onClear={() => handleClear('A')}
          disabled={!!photoB && photos.length === 1}
        />
        <PhotoSelector
          label={t('progressPhotos.comparison.photo_b')}
          photo={photoB}
          onSelect={() => setShowSelectorB(true)}
          onClear={() => handleClear('B')}
          disabled={!!photoA && photos.length === 1}
        />
      </div>

      {/* Botón de swap */}
      {(photoA || photoB) && (
        <div className="flex justify-center">
          <Button
            variant="ghost"
            size="sm"
            onClick={handleSwap}
            className="gap-2"
            disabled={!photoA || !photoB}
          >
            <Refresh className="h-4 w-4" />
            <span>{t('progressPhotos.comparison.swap')}</span>
          </Button>
        </div>
      )}

      {/* Vista de comparación */}
      <AnimatePresence mode="wait">
        {viewMode === 'side-by-side' ? (
          <m.div
            key="side-by-side"
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -10 }}
            className="space-y-4"
          >
            <SideBySideView photoA={photoA} photoB={photoB} comparison={comparison} />
          </m.div>
        ) : (
          <m.div
            key="slider"
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -10 }}
            className="space-y-4"
          >
            <SliderView
              photoA={photoA}
              photoB={photoB}
              sliderPosition={sliderPosition}
              onSliderChange={setSliderPosition}
              onSliderDrag={handleSliderMouseDown}
              sliderRef={sliderRef}
            />
          </m.div>
        )}
      </AnimatePresence>

      {/* Resumen de diferencias */}
      {comparison && (
        <div className="rounded-card p-4 bg-surface border border-line">
          <h3 className="font-display text-sm font-bold text-fg mb-3">
            {t('progressPhotos.comparison.differences')}
          </h3>
          <div className="grid grid-cols-2 gap-4 text-center">
            <div>
              <div className="text-2xl font-display font-bold tabular text-accent">
                {comparison.diffDays}
              </div>
              <div className="text-2xs text-fg-subtle">
                {t('progressPhotos.comparison.days_diff')}
              </div>
            </div>
            <div>
              <div className="text-2xl font-display font-bold tabular {comparison.weightDiff !== null ? (comparison.weightDiff > 0 ? 'text-green-400' : 'text-red-400') : 'text-fg-subtle'}">
                {comparison.weightDiff !== null
                  ? `${comparison.weightDiff > 0 ? '+' : ''}{comparison.weightDiff.toFixed(1)} kg`
                  : '—'}
              </div>
              <div className="text-2xs text-fg-subtle">
                {t('progressPhotos.comparison.weight_diff')}
              </div>
            </div>
          </div>

          {comparison.weightDiff !== null && (
            <p className="text-xs text-fg-muted mt-2 text-center">
              {comparison.earlier.photo_date} → {comparison.later.photo_date}:
              {comparison.weightDiff > 0
                ? t('progressPhotos.comparison.gained', { kg: comparison.weightDiff.toFixed(1) })
                : t('progressPhotos.comparison.lost', {
                    kg: Math.abs(comparison.weightDiff).toFixed(1),
                  })}
            </p>
          )}
        </div>
      )}

      {/* Selector modal para Foto A */}
      <AnimatePresence>
        {showSelectorA && (
          <PhotoSelectorModal
            open
            onClose={() => setShowSelectorA(false)}
            onSelect={(photo) => handleSelectPhoto(photo, 'A')}
            photosByMonth={photosByMonth}
            excludePhoto={photoB}
            title={t('progressPhotos.comparison.select_photo_a')}
          />
        )}
      </AnimatePresence>

      {/* Selector modal para Foto B */}
      <AnimatePresence>
        {showSelectorB && (
          <PhotoSelectorModal
            open
            onClose={() => setShowSelectorB(false)}
            onSelect={(photo) => handleSelectPhoto(photo, 'B')}
            photosByMonth={photosByMonth}
            excludePhoto={photoA}
            title={t('progressPhotos.comparison.select_photo_b')}
          />
        )}
      </AnimatePresence>
    </section>
  );
}

// ============================================================
// Sub-componentes
// ============================================================

interface PhotoSelectorProps {
  label: string;
  photo: ProgressPhoto | null;
  onSelect: () => void;
  onClear: () => void;
  disabled?: boolean;
}

function PhotoSelector({ label, photo, onSelect, onClear, disabled }: PhotoSelectorProps) {
  const { t } = useTranslation();
  const { format: formatKg } = useWeight();

  return (
    <div className="rounded-card p-4 bg-surface border border-line relative">
      <label className="label-caps text-fg-subtle mb-2 block">{label}</label>

      {photo ? (
        <div className="space-y-2">
          <div className="aspect-square rounded-lg overflow-hidden relative">
            {photo.signed_url ? (
              <img src={photo.signed_url} alt="" className="w-full h-full object-cover" />
            ) : (
              <div className="w-full h-full flex items-center justify-center bg-surface-2 text-fg-subtle">
                Cargando...
              </div>
            )}
            <button
              type="button"
              onClick={onClear}
              className="absolute top-2 right-2 p-1 rounded-full bg-black/50 text-white hover:bg-black/70 transition-colors"
              aria-label={t('common.remove')}
            >
              <X className="h-4 w-4" />
            </button>
          </div>
          <div className="flex items-center justify-between text-sm">
            <time className="text-fg-subtle">
              {new Date(photo.photo_date + 'T00:00:00').toLocaleDateString('es', {
                day: 'numeric',
                month: 'short',
              })}
            </time>
            {photo.weight_kg && (
              <span className="font-medium text-accent tabular">
                {formatKg(photo.weight_kg, 1)} kg
              </span>
            )}
          </div>
          <Button
            variant="ghost"
            size="sm"
            className="w-full"
            onClick={onSelect}
            disabled={disabled}
          >
            {t('progressPhotos.comparison.change')}
          </Button>
        </div>
      ) : (
        <Button
          variant="secondary"
          className="w-full aspect-square"
          onClick={onSelect}
          disabled={disabled}
        >
          <div className="flex flex-col items-center justify-center gap-2 text-center">
            <Camera className="h-8 w-8 text-fg-subtle" />
            <span className="font-medium">{t('progressPhotos.comparison.select')}</span>
          </div>
        </Button>
      )}
    </div>
  );
}

interface SideBySideViewProps {
  photoA: ProgressPhoto | null;
  photoB: ProgressPhoto | null;
  comparison: {
    diffDays: number;
    weightDiff: number | null;
    earlier: ProgressPhoto;
    later: ProgressPhoto;
  } | null;
}

function SideBySideView({ photoA, photoB, comparison }: SideBySideViewProps) {
  const { t } = useTranslation();

  return (
    <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
      <ComparisonPhotoSlot
        photo={photoA}
        label={t('progressPhotos.comparison.photo_a')}
        isEarlier={comparison?.earlier.id === photoA?.id}
      />
      <ComparisonPhotoSlot
        photo={photoB}
        label={t('progressPhotos.comparison.photo_b')}
        isEarlier={comparison?.earlier.id === photoB?.id}
      />
    </div>
  );
}

interface ComparisonPhotoSlotProps {
  photo: ProgressPhoto | null;
  label: string;
  isEarlier?: boolean;
}

function ComparisonPhotoSlot({ photo, label, isEarlier }: ComparisonPhotoSlotProps) {
  const { t } = useTranslation();
  const { format: formatKg } = useWeight();

  return (
    <div className="rounded-card overflow-hidden bg-surface border border-line relative">
      <div className="absolute top-2 left-2 z-10 px-2 py-1 text-xs font-medium rounded-full bg-canvas/90 backdrop-blur text-fg">
        {label}
      </div>

      {photo ? (
        <>
          <div className="aspect-square relative">
            {photo.signed_url ? (
              <img src={photo.signed_url} alt="" className="w-full h-full object-cover" />
            ) : (
              <div className="w-full h-full flex items-center justify-center bg-surface-2 text-fg-subtle">
                Cargando...
              </div>
            )}

            {isEarlier && (
              <div className="absolute bottom-2 left-2 px-2 py-1 text-xs font-medium rounded-full bg-green-500/90 text-white">
                {t('progressPhotos.comparison.earlier')}
              </div>
            )}
            {!isEarlier && photo && (
              <div className="absolute bottom-2 left-2 px-2 py-1 text-xs font-medium rounded-full bg-blue-500/90 text-white">
                {t('progressPhotos.comparison.later')}
              </div>
            )}
          </div>

          <div className="p-3 space-y-1 border-t border-line">
            <time className="text-sm text-fg-subtle">
              {new Date(photo.photo_date + 'T00:00:00').toLocaleDateString('es', {
                day: 'numeric',
                month: 'long',
                year: 'numeric',
              })}
            </time>
            {photo.weight_kg && (
              <div className="font-medium text-accent tabular">
                {formatKg(photo.weight_kg, 1)} kg
              </div>
            )}
            {photo.notes && <p className="text-sm text-fg-muted line-clamp-1">{photo.notes}</p>}
          </div>
        </>
      ) : (
        <div className="aspect-square flex flex-col items-center justify-center gap-2 bg-surface-2 text-fg-subtle">
          <Camera className="h-8 w-8" />
          <span className="font-medium">{t('progressPhotos.comparison.select')}</span>
        </div>
      )}
    </div>
  );
}

interface SliderViewProps {
  photoA: ProgressPhoto | null;
  photoB: ProgressPhoto | null;
  sliderPosition: number;
  onSliderChange: (pos: number) => void;
  onSliderDrag: (e: React.MouseEvent | React.TouchEvent) => void;
  sliderRef: React.RefObject<HTMLDivElement | null>;
}

function SliderView({
  photoA,
  photoB,
  sliderPosition,
  onSliderChange,
  onSliderDrag,
  sliderRef,
}: SliderViewProps) {
  const { t } = useTranslation();

  if (!photoA || !photoB) {
    return (
      <div className="aspect-square rounded-card bg-surface-2 flex items-center justify-center text-fg-subtle">
        <p className="text-center px-4">{t('progressPhotos.comparison.select_both')}</p>
      </div>
    );
  }

  // Determinar cuál es "before" y "after" cronológicamente (UTC)
  const dateA = new Date(photoA.photo_date + 'T12:00:00Z');
  const dateB = new Date(photoB.photo_date + 'T12:00:00Z');
  const [before, after] = dateA < dateB ? [photoA, photoB] : [photoB, photoA];

  return (
    <div className="relative rounded-card overflow-hidden bg-surface border border-line">
      <div
        ref={sliderRef}
        className="relative aspect-square touch-none"
        onMouseDown={onSliderDrag}
        onTouchStart={onSliderDrag}
      >
        {/* Imagen "before" (base) */}
        <div className="absolute inset-0">
          {before.signed_url ? (
            <img src={before.signed_url} alt="" className="w-full h-full object-cover" />
          ) : (
            <div className="w-full h-full flex items-center justify-center bg-surface-2 text-fg-subtle">
              Cargando...
            </div>
          )}
        </div>

        {/* Imagen "after" (reveal) con clip-path */}
        <div
          className="absolute inset-0"
          style={{
            clipPath: `polygon(0 0, ${sliderPosition}% 0, ${sliderPosition}% 100%, 0 100%)`,
          }}
        >
          {after.signed_url ? (
            <img src={after.signed_url} alt="" className="w-full h-full object-cover" />
          ) : (
            <div className="w-full h-full flex items-center justify-center bg-surface-2 text-fg-subtle">
              Cargando...
            </div>
          )}
        </div>

        {/* Línea divisoria */}
        <div
          className="absolute top-0 bottom-0 w-1 pointer-events-none"
          style={{ left: `${sliderPosition}%`, transform: 'translateX(-50%)' }}
          aria-hidden="true"
        >
          <div className="h-full bg-white/80 backdrop-blur-sm" />
          <div className="absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2 w-6 h-6 rounded-full bg-white/90 border-2 border-accent flex items-center justify-center">
            <span className="text-accent font-bold text-xs">↔</span>
          </div>
        </div>

        {/* Etiquetas before/after */}
        <div className="absolute bottom-3 left-3 px-2 py-1 text-xs font-medium rounded-full bg-black/60 text-white">
          {t('progressPhotos.comparison.before')} (
          {new Date(before.photo_date).toLocaleDateString('es', { month: 'short' })})
        </div>
        <div className="absolute bottom-3 right-3 px-2 py-1 text-xs font-medium rounded-full bg-black/60 text-white">
          {t('progressPhotos.comparison.after')} (
          {new Date(after.photo_date).toLocaleDateString('es', { month: 'short' })})
        </div>
      </div>

      {/* Control deslizante accesible */}
      <div className="p-4 space-y-2">
        <input
          type="range"
          min="0"
          max="100"
          value={sliderPosition}
          onChange={(e) => onSliderChange(Number(e.target.value))}
          className="w-full h-2 appearance-none bg-surface-2 rounded-full accent-accent"
          aria-label={t('progressPhotos.comparison.slider_aria')}
        />
        <div className="flex justify-between text-2xs text-fg-subtle">
          <span>{t('progressPhotos.comparison.before')}</span>
          <span>{t('progressPhotos.comparison.after')}</span>
        </div>
      </div>
    </div>
  );
}

interface PhotoSelectorModalProps {
  open: boolean;
  onClose: () => void;
  onSelect: (photo: ProgressPhoto) => void;
  photosByMonth: Array<{ monthKey: string; label: string; photos: ProgressPhoto[] }>;
  excludePhoto: ProgressPhoto | null;
  title: string;
}

function PhotoSelectorModal({
  open,
  onClose,
  onSelect,
  photosByMonth,
  excludePhoto,
  title,
}: PhotoSelectorModalProps) {
  const { t } = useTranslation();

  return (
    <Modal open={open} onClose={onClose} title={title} size="lg">
      <div className="max-h-[60vh] overflow-y-auto space-y-4">
        {photosByMonth.map((monthGroup) => (
          <div key={monthGroup.monthKey} className="space-y-2">
            <h4 className="font-display text-sm font-bold text-accent px-1">{monthGroup.label}</h4>
            <div className="grid grid-cols-3 sm:grid-cols-4 gap-2">
              {monthGroup.photos.map(
                (photo) =>
                  photo.id !== excludePhoto?.id && (
                    <button
                      key={photo.id}
                      type="button"
                      onClick={() => onSelect(photo)}
                      className="aspect-square rounded-lg overflow-hidden bg-surface border border-line relative hover:border-accent/50 transition-colors"
                      aria-label={`${monthGroup.label} - ${photo.pose}`}
                    >
                      {photo.signed_url ? (
                        <img src={photo.signed_url} alt="" className="w-full h-full object-cover" />
                      ) : (
                        <div className="w-full h-full flex items-center justify-center bg-surface-2 text-fg-subtle text-xs">
                          Cargando...
                        </div>
                      )}
                      <div className="absolute bottom-0 left-0 right-0 px-2 py-1 bg-black/60 text-white text-xs">
                        {photo.pose}
                      </div>
                    </button>
                  ),
              )}
            </div>
          </div>
        ))}

        {photosByMonth.length === 0 && (
          <div className="text-center py-8 text-fg-subtle">
            {t('progressPhotos.comparison.no_photos')}
          </div>
        )}
      </div>
    </Modal>
  );
}
