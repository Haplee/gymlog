/**
 * Galería cronológica de fotos de progreso agrupada por mes.
 * Incluye filtros por pose y navegación entre meses.
 */

import { useState, useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import { m, AnimatePresence } from 'framer-motion';
import { Sliders, Layout } from '@shared/components/icons';
import { Button } from '@shared/components/ui/Button';
import { SegmentedControl } from '@shared/components/ui/SegmentedControl';
import { SectionHeader } from '@shared/components/ui/SectionHeader';
import { ProgressPhotoCard } from './ProgressPhotoCard';
import type { ProgressPhoto } from '../utils/progressPhotosApi';
import { formatMonthKey } from '../utils/imageCompression';

type PoseFilter = 'all' | 'front' | 'side' | 'back' | 'other';

interface ProgressPhotosGalleryProps {
  photos: ProgressPhoto[];
  onEdit?: (photo: ProgressPhoto) => void;
  onDelete?: (photoId: string) => void;
  onViewFullscreen?: (photo: ProgressPhoto) => void;
  emptyMessage?: string;
}

const POSE_FILTERS: { value: PoseFilter; label: string; icon?: React.ReactNode }[] = [
  { value: 'all', label: 'Todas' },
  { value: 'front', label: 'Frontal' },
  { value: 'side', label: 'Perfil' },
  { value: 'back', label: 'Espalda' },
  { value: 'other', label: 'Otra' },
];

export function ProgressPhotosGallery({
  photos,
  onEdit,
  onDelete,
  onViewFullscreen,
  emptyMessage,
}: ProgressPhotosGalleryProps) {
  const { t } = useTranslation();
  const [poseFilter, setPoseFilter] = useState<PoseFilter>('all');

  // Filtrar fotos por pose
  const filteredPhotos = useMemo(() => {
    if (poseFilter === 'all') return photos;
    return photos.filter((p) => p.pose === poseFilter);
  }, [photos, poseFilter]);

  // Agrupar por mes
  const photosByMonth = useMemo(() => {
    const groups = new Map<string, ProgressPhoto[]>();
    for (const photo of filteredPhotos) {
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
  }, [filteredPhotos]);

  if (photos.length === 0) {
    return (
      <div className="text-center py-12">
        <div className="mx-auto w-16 h-16 rounded-full bg-surface-2 flex items-center justify-center mb-4">
          <Layout className="h-8 w-8 text-fg-subtle" />
        </div>
        <h3 className="font-display text-lg font-bold text-fg mb-1">
          {t('progressPhotos.gallery.empty_title')}
        </h3>
        <p className="text-fg-subtle max-w-xs mx-auto">
          {emptyMessage || t('progressPhotos.gallery.empty_desc')}
        </p>
      </div>
    );
  }

  return (
    <section className="space-y-6">
      {/* Header con filtro */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <SectionHeader title={t('progressPhotos.gallery.title')} />

        <div className="flex items-center gap-2">
          <Button variant="ghost" size="sm" className="gap-1" onClick={() => setPoseFilter('all')}>
            <Sliders className="h-4 w-4" />
            <span className="hidden sm:inline">{t('progressPhotos.filter.pose')}</span>
          </Button>

          <SegmentedControl
            value={poseFilter}
            onChange={setPoseFilter}
            options={POSE_FILTERS.map((f) => ({ value: f.value, label: f.label }))}
            className="max-w-[300px]"
          />
        </div>
      </div>

      {/* Lista de meses */}
      <AnimatePresence mode="wait">
        {photosByMonth.map((monthGroup, index) => (
          <m.section
            key={monthGroup.monthKey}
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -20 }}
            transition={{ delay: index * 0.05, duration: 0.3 }}
            className="space-y-4"
          >
            {/* Header del mes */}
            <div className="flex items-center justify-between">
              <h3 className="font-display text-base font-bold text-accent">{monthGroup.label}</h3>
              <span className="text-2xs text-fg-subtle bg-surface-2 px-2 py-0.5 rounded-pill">
                {monthGroup.photos.length}{' '}
                {t('progressPhotos.gallery.photos_count', { count: monthGroup.photos.length })}
              </span>
            </div>

            {/* Grid de fotos del mes */}
            <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-3">
              {monthGroup.photos.map((photo) => (
                <ProgressPhotoCard
                  key={photo.id}
                  photo={photo}
                  onEdit={onEdit}
                  onDelete={onDelete}
                  onViewFullscreen={onViewFullscreen}
                  compact={false}
                />
              ))}
            </div>
          </m.section>
        ))}
      </AnimatePresence>

      {/* Mensaje si no hay resultados con filtro activo */}
      {filteredPhotos.length === 0 && photos.length > 0 && poseFilter !== 'all' && (
        <div className="text-center py-8">
          <p className="text-fg-subtle">
            {t('progressPhotos.gallery.no_results', {
              pose: POSE_FILTERS.find((f) => f.value === poseFilter)?.label,
            })}
          </p>
          <Button variant="ghost" size="sm" onClick={() => setPoseFilter('all')} className="mt-2">
            {t('progressPhotos.filter.clear')}
          </Button>
        </div>
      )}
    </section>
  );
}
