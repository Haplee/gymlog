/**
 * Tarjeta individual de foto de progreso.
 * Muestra imagen con signed URL, fecha, peso y notas.
 * Incluye acciones: ver a pantalla completa, editar notas/peso, eliminar.
 */

import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { m, AnimatePresence } from 'framer-motion';
import { Edit, Trash2, Expand, Loader } from '@shared/components/icons';
import { Button } from '@shared/components/ui/Button';
import { Modal } from '@shared/components/ui/Modal';
import { ConfirmDialog } from '@shared/components/ui/ConfirmDialog';
import { Input } from '@shared/components/ui/Input';
import { useWeight } from '@shared/hooks/useWeight';
import type { ProgressPhoto } from '../utils/progressPhotosApi';

interface ProgressPhotoCardProps {
  photo: ProgressPhoto;
  onEdit?: (
    photoId: string,
    updates: { notes?: string | null; weight_kg?: number | null },
  ) => Promise<ProgressPhoto>;
  onDelete?: (photoId: string) => Promise<void>;
  onViewFullscreen?: (photo: ProgressPhoto) => void;
  compact?: boolean;
}

export function ProgressPhotoCard({
  photo,
  onEdit,
  onDelete,
  onViewFullscreen,
  compact = false,
}: ProgressPhotoCardProps) {
  const { t } = useTranslation();
  const { format: formatKg } = useWeight();
  const [loading, setLoading] = useState(false);
  const [showDeleteConfirm, setShowDeleteConfirm] = useState(false);
  const [editData, setEditData] = useState({
    notes: photo.notes ?? '',
    weight_kg: photo.weight_kg?.toString() ?? '',
  });
  const [showEdit, setShowEdit] = useState(false);

  const poseLabels = {
    front: t('progressPhotos.pose.front'),
    side: t('progressPhotos.pose.side'),
    back: t('progressPhotos.pose.back'),
    other: t('progressPhotos.pose.other'),
  };

  const handleDelete = async () => {
    if (!onDelete) return;
    setLoading(true);
    try {
      await onDelete(photo.id);
    } finally {
      setLoading(false);
      setShowDeleteConfirm(false);
    }
  };

  const handleSaveEdit = async () => {
    if (!onEdit) return;
    setLoading(true);
    try {
      await onEdit(photo.id, {
        notes: editData.notes.trim() || null,
        weight_kg: editData.weight_kg ? parseFloat(editData.weight_kg.replace(',', '.')) : null,
      });
      setShowEdit(false);
    } finally {
      setLoading(false);
    }
  };

  if (!photo.signed_url) {
    return (
      <div className="aspect-square rounded-card bg-surface-2 animate-pulse flex items-center justify-center">
        <Loader className="h-8 w-8 text-fg-subtle animate-spin" />
      </div>
    );
  }

  return (
    <m.article
      className="group relative rounded-card overflow-hidden bg-surface"
      initial={{ opacity: 0, y: 10 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.3 }}
    >
      {/* Imagen - táctil para fullscreen, sin depender de hover */}
      <div className="relative aspect-square overflow-hidden">
        <img
          src={photo.signed_url}
          alt={t('progressPhotos.photo_alt', {
            pose: poseLabels[photo.pose],
            date: photo.photo_date,
          })}
          className="w-full h-full object-cover transition-transform duration-300 group-hover:scale-105"
          loading="lazy"
        />

        {/* Overlay con acciones - siempre visible en táctil, hover en desktop */}
        <div className="absolute inset-0 bg-black/50 flex items-center justify-center gap-3 opacity-0 group-hover:opacity-100 transition-opacity duration-200">
          {onViewFullscreen && (
            <Button
              variant="icon"
              size="sm"
              className="bg-white/20 text-white hover:bg-white/30 backdrop-blur-sm min-h-9 min-w-9"
              onClick={() => onViewFullscreen?.(photo)}
              aria-label={t('progressPhotos.view_fullscreen')}
            >
              <Expand className="h-5 w-5" />
            </Button>
          )}
          {onEdit && (
            <Button
              variant="icon"
              size="sm"
              className="bg-white/20 text-white hover:bg-white/30 backdrop-blur-sm min-h-9 min-w-9"
              onClick={() => setShowEdit(true)}
              aria-label={t('common.edit')}
            >
              <Edit className="h-5 w-5" />
            </Button>
          )}
          {onDelete && (
            <Button
              variant="icon"
              size="sm"
              className="bg-white/20 text-white hover:bg-white/30 backdrop-blur-sm min-h-9 min-w-9"
              onClick={() => setShowDeleteConfirm(true)}
              aria-label={t('common.delete')}
            >
              <Trash2 className="h-5 w-5" />
            </Button>
          )}
        </div>

        {/* Acciones siempre visibles en la parte inferior de la tarjeta (táctil-friendly) */}
        <div className="absolute bottom-0 left-0 right-0 p-2 flex items-center justify-center gap-2 bg-gradient-to-t from-black/60 to-transparent">
          {onViewFullscreen && (
            <Button
              variant="icon"
              size="sm"
              className="bg-white/20 text-white hover:bg-white/30 backdrop-blur-sm min-h-9 min-w-9"
              onClick={() => onViewFullscreen?.(photo)}
              aria-label={t('progressPhotos.view_fullscreen')}
            >
              <Expand className="h-5 w-5" />
            </Button>
          )}
          {onEdit && (
            <Button
              variant="icon"
              size="sm"
              className="bg-white/20 text-white hover:bg-white/30 backdrop-blur-sm min-h-9 min-w-9"
              onClick={() => setShowEdit(true)}
              aria-label={t('common.edit')}
            >
              <Edit className="h-5 w-5" />
            </Button>
          )}
          {onDelete && (
            <Button
              variant="icon"
              size="sm"
              className="bg-white/20 text-white hover:bg-white/30 backdrop-blur-sm min-h-9 min-w-9"
              onClick={() => setShowDeleteConfirm(true)}
              aria-label={t('common.delete')}
            >
              <Trash2 className="h-5 w-5" />
            </Button>
          )}
        </div>

        {/* Badge de pose */}
        <div className="absolute top-2 left-2">
          <span className="px-2 py-1 text-xs font-medium rounded-full bg-canvas/90 backdrop-blur text-fg">
            {poseLabels[photo.pose]}
          </span>
        </div>
      </div>

      {/* Info inferior */}
      {!compact && (
        <div className="p-3 space-y-2">
          <div className="flex items-center justify-between text-sm">
            <time className="text-fg-subtle" dateTime={photo.photo_date}>
              {new Date(photo.photo_date + 'T00:00:00').toLocaleDateString('es', {
                day: 'numeric',
                month: 'short',
                year: 'numeric',
              })}
            </time>
            {photo.weight_kg && (
              <span className="font-medium text-accent tabular">
                {formatKg(photo.weight_kg, 1)} kg
              </span>
            )}
          </div>

          {photo.notes && <p className="text-sm text-fg-muted line-clamp-2">{photo.notes}</p>}
        </div>
      )}

      {/* Modal de confirmación eliminar */}
      <AnimatePresence>
        {showDeleteConfirm && (
          <ConfirmDialog
            open
            onCancel={() => setShowDeleteConfirm(false)}
            onConfirm={handleDelete}
            title={t('progressPhotos.delete_confirm_title')}
            description={t('progressPhotos.delete_confirm_body')}
            confirmLabel={t('common.delete')}
            cancelLabel={t('common.cancel')}
            variant="danger"
          />
        )}
      </AnimatePresence>

      {/* Modal de editar notas/peso */}
      <AnimatePresence>
        {showEdit && (
          <Modal
            open
            onClose={() => {
              setShowEdit(false);
              setEditData({
                notes: photo.notes ?? '',
                weight_kg: photo.weight_kg?.toString() ?? '',
              });
            }}
            title={t('progressPhotos.edit_title')}
          >
            <div className="space-y-4">
              <div>
                <label className="label-caps text-fg-subtle mb-1 block">
                  {t('progressPhotos.notes_label')}
                </label>
                <textarea
                  value={editData.notes}
                  onChange={(e) => setEditData((prev) => ({ ...prev, notes: e.target.value }))}
                  placeholder={t('progressPhotos.notes_placeholder')}
                  maxLength={500}
                  rows={3}
                  className="w-full bg-surface-2 border border-line-interactive rounded-pill px-5 py-3.5 text-base text-fg placeholder:text-fg-subtle focus:outline-none focus:border-accent transition-all duration-150 resize-none"
                />
                <p className="text-2xs text-fg-subtle mt-1 text-right">
                  {editData.notes.length}/500
                </p>
              </div>

              <div>
                <label className="label-caps text-fg-subtle mb-1 block">
                  {t('progressPhotos.weight_label')}
                </label>
                <Input
                  type="number"
                  step="0.1"
                  min="0"
                  max="300"
                  value={editData.weight_kg}
                  onChange={(e) => setEditData((prev) => ({ ...prev, weight_kg: e.target.value }))}
                  placeholder={t('progressPhotos.weight_placeholder')}
                  inputMode="decimal"
                />
              </div>

              <div className="flex justify-end gap-2 pt-2">
                <Button variant="secondary" onClick={() => setShowEdit(false)}>
                  {t('common.cancel')}
                </Button>
                <Button onClick={handleSaveEdit} loading={loading}>
                  {t('common.save')}
                </Button>
              </div>
            </div>
          </Modal>
        )}
      </AnimatePresence>
    </m.article>
  );
}
