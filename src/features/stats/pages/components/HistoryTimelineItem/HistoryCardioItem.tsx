import { useTranslation } from 'react-i18next';
import { CARDIO_LABELS, type CardioSession } from '@features/cardio/stores/cardioStore';
import { formatDuration } from '@shared/lib/duration';
import { CardioTypeIcon } from '@shared/components/CardioIcons';
import { Trash2 } from '@shared/components/icons';

/** Fila de cardio dentro del timeline del historial. */
export function HistoryCardioItem({
  session,
  onDelete,
}: {
  session: CardioSession;
  onDelete: () => void;
}) {
  const { t } = useTranslation();

  return (
    <div className="rounded-card p-3.5 flex items-center justify-between bg-surface border border-line shadow-card transition-transform active:scale-[0.99]">
      <div className="flex items-center gap-3">
        <div className="w-9 h-9 rounded-md flex items-center justify-center flex-shrink-0 bg-error/10 text-error">
          <CardioTypeIcon type={session.type} className="w-4.5 h-4.5" />
        </div>
        <div>
          <div className="flex items-center gap-2">
            <span className="text-sm font-semibold text-fg">{CARDIO_LABELS[session.type]}</span>
            <span className="text-2xs px-1.5 py-0.5 rounded-sm font-bold bg-error/10 text-error">
              {t('stats.cardio_badge')}
            </span>
          </div>
          <div className="text-xs flex items-center gap-2 mt-0.5 text-fg-muted">
            <span className="font-mono tabular-nums font-semibold">
              {formatDuration(session.duration)}
            </span>
            {session.distance && <span>· {t('stats.km_suffix', { value: session.distance })}</span>}
            {session.calories && (
              <span>· {t('stats.kcal_suffix', { value: session.calories })}</span>
            )}
          </div>
        </div>
      </div>
      <button
        type="button"
        onClick={onDelete}
        className="p-2 rounded-card ml-2 flex-shrink-0 text-fg-subtle"
      >
        <Trash2 className="w-3.5 h-3.5" />
      </button>
    </div>
  );
}
