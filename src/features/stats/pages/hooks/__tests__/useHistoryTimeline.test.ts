// @vitest-environment jsdom
import { renderHook } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import type { CardioSession } from '@features/cardio/stores/cardioStore';
import type { WorkoutSetWithDetails, WorkoutWithSets } from '@shared/lib/types';
import { formatDisplayDate } from '@shared/lib/formatDate';
import { groupTimelineByDate, useHistoryTimeline } from '../useHistoryTimeline';
import type { TimelineItem } from '../../history/types';

function cardio(id: string, startedAt: string): TimelineItem {
  const session: CardioSession = { id, type: 'running', startedAt, duration: 60 };
  return { kind: 'cardio', data: session, date: new Date(startedAt) };
}

function workout(
  id: string,
  startedAt: string,
  sets: Partial<WorkoutSetWithDetails>[],
): WorkoutWithSets {
  return { id, started_at: startedAt, sets } as unknown as WorkoutWithSets;
}

const repSet = (id: string, setNum: number, reps: number, weight: number) => ({
  id,
  set_num: setNum,
  reps,
  weight,
});

const timedSet = (id: string, setNum: number, duration: number) => ({
  id,
  set_num: setNum,
  reps: null,
  duration_seconds: duration,
  weight: 0,
});

const label = (date: Date) =>
  date.toLocaleDateString('es', { weekday: 'long', day: 'numeric', month: 'long' });

describe('groupTimelineByDate', () => {
  it('agrupa solo contra el último grupo acumulado, sin fusionar tramos no contiguos', () => {
    const a1 = cardio('a1', '2026-01-05T10:00:00');
    const b = cardio('b', '2026-01-03T10:00:00');
    const a2 = cardio('a2', '2026-01-05T08:00:00');

    const groups = groupTimelineByDate([a1, b, a2]);

    // A, B, A: con un Map serían 2 grupos; comparando con el último son 3.
    expect(groups).toHaveLength(3);
    expect(groups.map((g) => g.date)).toEqual([label(a1.date), label(b.date), label(a2.date)]);
    expect(groups[0].date).toBe(groups[2].date);
  });
});

describe('useHistoryTimeline', () => {
  it('ordena el timeline de más reciente a más antiguo y agrupa por día', () => {
    const morning = workout('w-morning', '2026-01-05T09:00:00', [repSet('s1', 1, 10, 40)]);
    const evening = workout('w-evening', '2026-01-05T19:00:00', [repSet('s2', 1, 8, 50)]);
    const previous = workout('w-previous', '2026-01-04T19:00:00', [repSet('s3', 1, 8, 20)]);

    const { result } = renderHook(() => useHistoryTimeline([morning, evening, previous], [], []));

    expect(result.current.timelineItems.map((it) => it.data.id)).toEqual([
      'w-evening',
      'w-morning',
      'w-previous',
    ]);
    expect(result.current.timelineByDate).toHaveLength(2);
    expect(result.current.timelineByDate[0].items).toHaveLength(2);
    expect(result.current.timelineByDate[0].date).toBe(label(new Date('2026-01-05T09:00:00')));
  });

  it('agrupa entrenos del mismo día y suma series y volumen de las de repeticiones', () => {
    const first = workout('w1', '2026-01-05T09:00:00', [
      repSet('s1', 1, 10, 40),
      timedSet('s2', 2, 30),
    ]);
    const second = workout('w2', '2026-01-05T19:00:00', [repSet('s3', 1, 5, 100)]);
    const otherDay = workout('w3', '2026-01-04T19:00:00', [repSet('s4', 1, 8, 20)]);

    const { result } = renderHook(() => useHistoryTimeline([first, second, otherDay], [], []));

    expect(result.current.groupedWorkouts).toHaveLength(2);
    expect(result.current.groupedWorkouts[0]).toMatchObject({
      date: formatDisplayDate('2026-01-05T09:00:00'),
      totalSets: 3,
      totalVolume: 900,
    });
    expect(result.current.groupedWorkouts[0].workouts.map((w) => w.id)).toEqual(['w1', 'w2']);
    expect(result.current.groupedWorkouts[1]).toMatchObject({ totalSets: 1, totalVolume: 160 });
  });
});
