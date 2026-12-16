import { useMemo } from 'react';
import { useDateLocale } from '@shared/hooks/useDateLocale';
import type { CardioSession } from '@features/cardio/stores/cardioStore';
import type { HealthSession } from '@features/wearables/types';
import { formatDisplayDate } from '@shared/lib/formatDate';
import { onlyRepSets } from '@shared/lib/setShape';
import type { WorkoutWithSets } from '@shared/lib/types';
import { calculateSessionVolume } from '../../utils/progressionMetrics';
import type { GroupedWorkout, TimelineGroup, TimelineItem } from '../history/types';
import type { Locale } from 'date-fns';

/**
 * Agrupa por fecha local comparando **solo con el último grupo acumulado**.
 *
 * No usa `Map` a propósito: es el comportamiento que tenía `HistoryPage` y
 * mantiene el orden de entrada. Con un `Map` se fusionarían dos tramos del
 * mismo día separados por otra fecha, que no es lo que pinta la pantalla.
 */
export function groupTimelineByDate(
  items: TimelineItem[],
  locale: string | Locale = 'es',
): TimelineGroup[] {
  const localeTag = typeof locale === 'string' ? locale : ((locale as Locale).code ?? 'es');
  const groups: TimelineGroup[] = [];
  items.forEach((item) => {
    const label = item.date.toLocaleDateString(localeTag, {
      weekday: 'long',
      day: 'numeric',
      month: 'long',
    });
    const last = groups[groups.length - 1];
    if (last?.date === label) {
      last.items.push(item);
    } else {
      groups.push({ date: label, items: [item] });
    }
  });
  return groups;
}

/** Timeline unificado: fuerza + cardio + sesiones de salud, mezclados por fecha. */
export function useHistoryTimeline(
  workouts: WorkoutWithSets[],
  cardioSessions: CardioSession[],
  healthSessions: HealthSession[],
) {
  const dateLocale = useDateLocale();
  const timelineItems = useMemo<TimelineItem[]>(
    () =>
      [
        ...workouts.map((wo): TimelineItem => ({
          kind: 'workout',
          data: wo,
          date: new Date(wo.started_at ?? ''),
        })),
        ...cardioSessions.map((s): TimelineItem => ({
          kind: 'cardio',
          data: s,
          date: new Date(s.startedAt),
        })),
        ...healthSessions.map((s): TimelineItem => ({
          kind: 'health',
          data: s,
          date: new Date(s.started_at),
        })),
      ].sort((a, b) => b.date.getTime() - a.date.getTime()),
    [workouts, cardioSessions, healthSessions],
  );

  const timelineByDate = useMemo(
    () => groupTimelineByDate(timelineItems, dateLocale),
    [timelineItems, dateLocale],
  );

  const groupedWorkouts = useMemo<GroupedWorkout[]>(
    () =>
      workouts.reduce((acc: GroupedWorkout[], wo) => {
        const date = formatDisplayDate(wo.started_at ?? '');
        const existing = acc.find((g) => g.date === date);
        const volume = calculateSessionVolume(onlyRepSets(wo.sets));
        if (existing) {
          existing.workouts.push(wo);
          existing.totalSets += wo.sets.length;
          existing.totalVolume += volume;
        } else {
          acc.push({ date, workouts: [wo], totalSets: wo.sets.length, totalVolume: volume });
        }
        return acc;
      }, []),
    [workouts],
  );

  return { timelineItems, timelineByDate, groupedWorkouts };
}
