import { useTranslation } from 'react-i18next';
import { EmptyHistory } from '@shared/components/EmptyStates';
import type { WorkoutWithSets } from '@shared/lib/types';
import type { GroupedWorkout } from '../history/types';
import { HistoryGroupedWorkout } from './HistoryGroupedWorkout';

interface HistoryWorkoutsViewProps {
  groups: GroupedWorkout[];
  formatVol: (volume: number) => string;
  onSaveTemplate: (workouts: WorkoutWithSets[], label: string) => void;
  onEdit: (workout: WorkoutWithSets) => void;
  onRepeat: (workout: WorkoutWithSets) => void;
  onShare: (workout: WorkoutWithSets) => void;
  onStart: () => void;
  sentinelRef: (node: HTMLDivElement | null) => void;
}

/** Vista «Entrenos»: solo fuerza, agrupada por día con totales. */
export function HistoryWorkoutsView({
  groups,
  formatVol,
  onSaveTemplate,
  onEdit,
  onRepeat,
  onShare,
  onStart,
  sentinelRef,
}: HistoryWorkoutsViewProps) {
  const { t } = useTranslation();

  return (
    <>
      <div className="space-y-2">
        {groups.length === 0 ? (
          <EmptyHistory action={{ label: t('workout.start_cta'), onClick: onStart }} />
        ) : (
          groups.map((group, gi) => (
            <HistoryGroupedWorkout
              key={gi}
              group={group}
              formatVol={formatVol}
              onSaveTemplate={onSaveTemplate}
              onEdit={onEdit}
              onRepeat={onRepeat}
              onShare={onShare}
            />
          ))
        )}
      </div>
      <div ref={sentinelRef} data-history-sentinel="true" className="h-1" aria-hidden="true" />
    </>
  );
}
