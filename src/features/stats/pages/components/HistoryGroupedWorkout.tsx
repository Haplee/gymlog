import { useTranslation } from 'react-i18next';
import { BookmarkAdd } from '@shared/components/icons';
import type { WorkoutWithSets } from '@shared/lib/types';
import type { GroupedWorkout } from '../history/types';
import { HistoryWorkoutItem } from './HistoryTimelineItem/HistoryWorkoutItem';

/** Día completo de la vista «Entrenos»: totales del día y cada entreno debajo. */
export function HistoryGroupedWorkout({
  group,
  formatVol,
  onSaveTemplate,
  onEdit,
  onRepeat,
  onShare,
}: {
  group: GroupedWorkout;
  formatVol: (volume: number) => string;
  onSaveTemplate: (workouts: WorkoutWithSets[], label: string) => void;
  onEdit: (workout: WorkoutWithSets) => void;
  onRepeat: (workout: WorkoutWithSets) => void;
  onShare: (workout: WorkoutWithSets) => void;
}) {
  const { t } = useTranslation();

  return (
    <div className="rounded-card overflow-hidden bg-surface border border-line-strong shadow-card">
      <div className="px-3 py-2 flex justify-between items-center bg-surface-2 border-b border-line">
        <span className="text-2xs font-bold uppercase tracking-[0.12em] text-fg-subtle">
          {group.date}
        </span>
        <div className="flex items-center gap-3">
          <span className="text-xs font-mono text-fg-subtle">
            {t('stats.series_count', { count: group.totalSets })} · {formatVol(group.totalVolume)}
          </span>
          <button
            type="button"
            onClick={() => onSaveTemplate(group.workouts, group.date)}
            className="flex items-center gap-1 text-xs font-semibold text-fg-muted"
            aria-label={t('history.save_as_template')}
          >
            <BookmarkAdd className="w-3.5 h-3.5 text-accent" />
          </button>
        </div>
      </div>
      {group.workouts.map((wo) => (
        <HistoryWorkoutItem
          key={wo.id}
          workout={wo}
          variant="grouped"
          onEdit={onEdit}
          onRepeat={onRepeat}
          onShare={onShare}
        />
      ))}
    </div>
  );
}
