import { useTranslation } from 'react-i18next';
import { EmptyHistory } from '@shared/components/EmptyStates';
import type { WorkoutWithSets } from '@shared/lib/types';
import type { TimelineGroup } from '../history/types';
import { HistoryHeader } from './HistoryHeader';
import { HistoryCardioItem } from './HistoryTimelineItem/HistoryCardioItem';
import { HistoryHealthItem } from './HistoryTimelineItem/HistoryHealthItem';
import { HistoryWorkoutItem } from './HistoryTimelineItem/HistoryWorkoutItem';

interface HistoryAllViewProps {
  groups: TimelineGroup[];
  visibleDays: number;
  onSaveTemplate: (workouts: WorkoutWithSets[], label: string) => void;
  onEdit: (workout: WorkoutWithSets) => void;
  onRepeat: (workout: WorkoutWithSets) => void;
  onShare: (workout: WorkoutWithSets) => void;
  onDeleteCardio: (id: string) => void;
  onStart: () => void;
  sentinelRef: (node: HTMLDivElement | null) => void;
}

/** Vista «Todo»: timeline mixto (fuerza, cardio y salud) agrupado por día. */
export function HistoryAllView({
  groups,
  visibleDays,
  onSaveTemplate,
  onEdit,
  onRepeat,
  onShare,
  onDeleteCardio,
  onStart,
  sentinelRef,
}: HistoryAllViewProps) {
  const { t } = useTranslation();

  return (
    <div className="space-y-4">
      {groups.length === 0 ? (
        <EmptyHistory action={{ label: t('workout.start_cta'), onClick: onStart }} />
      ) : (
        groups.slice(0, visibleDays).map((group) => {
          const dayWorkouts = group.items.flatMap((it) => (it.kind === 'workout' ? [it.data] : []));
          const hasWorkouts = group.items.some((it) => it.kind === 'workout');
          return (
            <div key={group.date}>
              <HistoryHeader
                date={group.date}
                onSaveTemplate={
                  hasWorkouts ? () => onSaveTemplate(dayWorkouts, group.date) : undefined
                }
              />
              <div className="space-y-2">
                {group.items.map((item) => {
                  if (item.kind === 'health') {
                    return <HistoryHealthItem key={item.data.id} session={item.data} />;
                  }
                  if (item.kind === 'cardio') {
                    return (
                      <HistoryCardioItem
                        key={item.data.id}
                        session={item.data}
                        onDelete={() => onDeleteCardio(item.data.id)}
                      />
                    );
                  }
                  return (
                    <HistoryWorkoutItem
                      key={item.data.id}
                      workout={item.data}
                      variant="timeline"
                      onEdit={onEdit}
                      onRepeat={onRepeat}
                      onShare={onShare}
                    />
                  );
                })}
              </div>
            </div>
          );
        })
      )}
      <div ref={sentinelRef} data-history-sentinel="true" className="h-1" aria-hidden="true" />
    </div>
  );
}
