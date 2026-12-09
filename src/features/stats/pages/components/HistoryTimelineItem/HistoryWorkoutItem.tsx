import { useTranslation } from 'react-i18next';
import { WorkoutMeta, WorkoutSetsSummary } from '@features/stats/components/HistoryRows';
import type { WorkoutWithSets } from '@shared/lib/types';
import { Edit, Repeat, Share } from '@shared/components/icons';
import { BilboBadge } from '@shared/components/BilboBadge';

interface WorkoutActionsProps {
  workout: WorkoutWithSets;
  onEdit: (workout: WorkoutWithSets) => void;
  onRepeat: (workout: WorkoutWithSets) => void;
  onShare: (workout: WorkoutWithSets) => void;
}

function WorkoutActions({ workout, onEdit, onRepeat, onShare }: WorkoutActionsProps) {
  const { t } = useTranslation();

  return (
    <div className="flex gap-3">
      <button
        type="button"
        onClick={() => onEdit(workout)}
        className="flex items-center gap-1 text-xs font-semibold text-fg-muted"
      >
        <Edit className="w-3.5 h-3.5" />
        {t('history.edit')}
      </button>
      <button
        type="button"
        onClick={() => onRepeat(workout)}
        className="flex items-center gap-1 text-xs font-semibold text-fg-muted"
      >
        <Repeat className="w-3.5 h-3.5 text-accent" />
        {t('history.repeat')}
      </button>
      <button
        type="button"
        onClick={() => onShare(workout)}
        className="flex items-center gap-1 text-xs font-semibold text-fg-muted"
      >
        <Share className="w-3.5 h-3.5" />
        {t('history.share')}
      </button>
    </div>
  );
}

interface HistoryWorkoutItemProps extends WorkoutActionsProps {
  variant: 'timeline' | 'grouped';
}

/**
 * Entreno de fuerza en el historial. La variante `timeline` añade la hora y la
 * insignia de fuerza; `grouped` va dentro de un grupo que ya muestra la fecha.
 */
export function HistoryWorkoutItem({ variant, ...props }: HistoryWorkoutItemProps) {
  const { t } = useTranslation();
  const { workout } = props;
  const time = new Date(workout.started_at ?? '').toLocaleTimeString([], {
    hour: '2-digit',
    minute: '2-digit',
  });

  const hasBilboSets = workout.sets.some((s) => s.set_type === 'bilbo' || s.block_type === 'bilbo');

  const content = (
    <>
      <div className="flex justify-between items-center mb-2">
        {variant === 'timeline' ? (
          <div className="flex items-center gap-2">
            <span className="text-sm font-semibold text-fg">{time}</span>
            {/* Neutra: la insignia de fuerza casi nunca cambia y no debe ser
                lo más llamativo de cada fila. */}
            <span className="text-2xs px-1.5 py-0.5 rounded-pill font-bold bg-surface-2 text-fg-muted">
              {t('stats.strength_badge')}
            </span>
            {hasBilboSets && <BilboBadge size="sm" />}
          </div>
        ) : (
          <span className="text-sm text-fg-subtle">{time}</span>
        )}
        <WorkoutActions {...props} />
      </div>
      <WorkoutSetsSummary sets={workout.sets} />
      <WorkoutMeta workout={workout} />
    </>
  );

  if (variant === 'timeline') {
    return (
      <div className="rounded-card overflow-hidden bg-surface border border-line shadow-card">
        <div className="px-3 py-2.5">{content}</div>
      </div>
    );
  }

  return <div className="px-3 py-2.5 border-b border-line">{content}</div>;
}
