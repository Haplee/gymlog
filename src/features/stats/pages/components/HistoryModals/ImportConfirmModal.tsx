import { useTranslation } from 'react-i18next';
import { ConfirmDialog } from '@shared/components/ui';
import { Upload } from '@shared/components/icons';
import type { ImportSummary, PendingImport } from '../../../hooks/useHistoryTransfer';

/**
 * Confirmación de importación: enseña qué se va a meter (entrenos/series/
 * cardio/rutinas), de qué app viene y cuántas series se saltarían por duplicado.
 */
export function ImportConfirmModal({
  pendingImport,
  summary,
  source,
  onConfirm,
  onCancel,
}: {
  pendingImport: PendingImport;
  summary: ImportSummary;
  source: { name: string; skippedRows: number } | null;
  onConfirm: () => void;
  onCancel: () => void;
}) {
  const { t } = useTranslation();

  return (
    <ConfirmDialog
      open
      title={t('history.import_confirm_title')}
      variant="default"
      icon={<Upload className="w-5 h-5 text-accent" />}
      confirmLabel={t('history.import_confirm')}
      cancelLabel={t('common.cancel')}
      onConfirm={onConfirm}
      onCancel={onCancel}
      description={
        <div className="space-y-2">
          {source && (
            <p className="text-fg-muted">
              {t('history.import_detected_source', { app: source.name })}
            </p>
          )}
          <p>
            {pendingImport.kind === 'json'
              ? t('history.import_confirm_workouts', {
                  workouts: summary.workouts,
                  sets: summary.sets,
                })
              : pendingImport.kind === 'health'
                ? t('history.health_confirm', { count: summary.weights ?? 0 })
                : t('history.import_confirm_excel', {
                    sets: summary.sets,
                    cardio: summary.cardio,
                    routines: summary.routines,
                  })}
          </p>
          {pendingImport.kind === 'health' && (
            <p className="text-fg-muted">{t('history.health_only_gaps')}</p>
          )}
          {summary.skips > 0 && (
            <p className="text-warning">
              {t('history.import_confirm_duplicates', { count: summary.skips })}
            </p>
          )}
          {source && source.skippedRows > 0 && (
            <p className="text-fg-muted">
              {t('history.import_skipped_rows', { count: source.skippedRows })}
            </p>
          )}
        </div>
      }
    />
  );
}
