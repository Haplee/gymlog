import { useTranslation } from 'react-i18next';
import { ExerciseRow } from '@features/stats/components/HistoryRows';
import { EmptyHistory } from '@shared/components/EmptyStates';
import { formatDisplayDate } from '@shared/lib/formatDate';
import type { WorkoutSetWithDetails } from '@shared/lib/types';

interface HistorySetsViewProps {
  filteredSets: WorkoutSetWithDetails[];
  loadingSets: boolean;
  onDeleteSet: (id: string) => void;
  onStart: () => void;
  sentinelRef: (node: HTMLDivElement | null) => void;
}

/** Vista «Series»: series filtradas, agrupadas por fecha y ejercicio. */
export function HistorySetsView({
  filteredSets,
  loadingSets,
  onDeleteSet,
  onStart,
  sentinelRef,
}: HistorySetsViewProps) {
  const { t } = useTranslation();

  const grouped: Record<string, Record<string, WorkoutSetWithDetails[]>> = {};
  filteredSets.forEach((s) => {
    const date = s.workout?.started_at ? formatDisplayDate(s.workout.started_at) : 'Sin fecha';
    const exercise = s.exercise?.name || t('history.unknown_exercise');
    if (!grouped[date]) grouped[date] = {};
    if (!grouped[date][exercise]) grouped[date][exercise] = [];
    grouped[date][exercise].push(s);
  });

  const sortedDates = Object.keys(grouped).sort(
    (a, b) => new Date(b).getTime() - new Date(a).getTime(),
  );

  return (
    <>
      <div className="rounded-card overflow-hidden bg-surface border border-line-strong shadow-card">
        {loadingSets ? (
          <div className="p-3 space-y-2">
            {[1, 2, 3, 4, 5].map((i) => (
              <div key={i} className="skeleton h-10 rounded-card" />
            ))}
          </div>
        ) : filteredSets.length === 0 ? (
          <EmptyHistory action={{ label: t('workout.start_cta'), onClick: onStart }} />
        ) : (
          <div className="divide-y divide-line">
            {sortedDates.map((date) => (
              <div key={date}>
                {/* Cabecera de fecha — mismo estilo que group headers del ExerciseSelector */}
                <div className="px-3 py-2 flex items-center gap-1.5 sticky top-0 z-10 bg-surface-2 border-b border-line">
                  <span className="text-2xs font-bold uppercase tracking-[0.12em] text-fg-subtle">
                    {date}
                  </span>
                </div>
                {Object.entries(grouped[date]).map(([exercise, exerciseSets]) => (
                  <ExerciseRow
                    key={exercise}
                    exercise={exercise}
                    sets={exerciseSets}
                    onDelete={onDeleteSet}
                  />
                ))}
              </div>
            ))}
          </div>
        )}
      </div>
      <div ref={sentinelRef} data-history-sentinel="true" className="h-1" aria-hidden="true" />
    </>
  );
}
