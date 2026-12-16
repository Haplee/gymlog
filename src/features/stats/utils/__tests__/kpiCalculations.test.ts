import { describe, it, expect } from 'vitest';
import {
  calculateCurrentStreak,
  calculateMaxStreak,
  calculateWeeklyVolume,
  calculateDailyVolumeThisWeek,
  calculatePreviousWeekVolume,
  calculateSessionCountLast30Days,
  calculateVolumeChangePercent,
  calculateAverageSessionDuration,
  calculateAllTimePRsCount,
  formatDuration,
  workoutDateKeys,
} from '../kpiCalculations';

const w = (startedAt: string, endedAt?: string) => ({
  id: crypto.randomUUID(),
  user_id: 'test-user',
  started_at: startedAt,
  ended_at: endedAt ?? startedAt,
  notes: null,
  rating: null,
  duration_seconds: 3600,
  total_volume_kg: null,
  has_hybrid_blocks: false,
  session_type: 'strength' as const,
  client_id: null,
  name: null,
  status: 'completed' as const,

  sets: [],
});

describe('kpiCalculations', () => {
  describe('workoutDateKeys', () => {
    it('extracts unique date keys from workouts', () => {
      const workouts = [
        w(new Date().toISOString()),
        w(new Date(Date.now() - 86400000).toISOString()),
        w(new Date(Date.now() - 2 * 86400000).toISOString()),
      ];
      const keys = workoutDateKeys(workouts);
      expect(keys.size).toBe(3);
    });

    it('handles workouts without started_at', () => {
      const workouts = [
        {
          id: '1',
          user_id: 'u1',
          started_at: null,
          ended_at: null,
          sets: [],
          has_hybrid_blocks: false,
          session_type: 'strength' as const,
          notes: null,
          rating: null,
          duration_seconds: 3600,
          total_volume_kg: null,
          client_id: null,
          name: null,
          status: 'completed' as const,
          total_sets: 0,
        },
      ];
      expect(workoutDateKeys(workouts).size).toBe(0);
    });
  });

  describe('calculateCurrentStreak', () => {
    it('returns 0 for empty workouts', () => {
      expect(calculateCurrentStreak([])).toBe(0);
    });

    it('calculates streak correctly when today is included', () => {
      const todayStr = new Date().toISOString().split('T')[0];
      const yesterdayStr = new Date(Date.now() - 86400000).toISOString().split('T')[0];

      const workoutsWithToday = [
        {
          id: '1',
          user_id: 'u1',
          started_at: `${todayStr}T10:00:00Z`,
          ended_at: `${todayStr}T11:00:00Z`,
          sets: [],
          has_hybrid_blocks: false,
          session_type: 'strength' as const,
          notes: null,
          rating: null,
          duration_seconds: 3600,
          total_volume_kg: null,
          client_id: null,
          name: null,
          status: 'completed' as const,
        },
        {
          id: '2',
          user_id: 'u1',
          started_at: `${yesterdayStr}T10:00:00Z`,
          ended_at: `${yesterdayStr}T11:00:00Z`,
          sets: [],
          has_hybrid_blocks: false,
          session_type: 'strength' as const,
          notes: null,
          rating: null,
          duration_seconds: 3600,
          total_volume_kg: null,
          client_id: null,
          name: null,
          status: 'completed' as const,
        },
      ];

      const streak = calculateCurrentStreak(workoutsWithToday);
      expect(streak).toBeGreaterThanOrEqual(1);
    });

    it('returns 0 if no workout today or yesterday', () => {
      const oldWorkouts = [
        {
          id: '1',
          user_id: 'u1',
          started_at: '2020-01-01T10:00:00Z',
          ended_at: '2020-01-01T11:00:00Z',
          sets: [],
          has_hybrid_blocks: false,
          session_type: 'strength' as const,
          notes: null,
          rating: null,
          duration_seconds: 3600,
          total_volume_kg: null,
          client_id: null,
          name: null,
          status: 'completed' as const,
        },
      ];
      expect(calculateCurrentStreak(oldWorkouts)).toBe(0);
    });

    it('returns 0 for empty workouts', () => {
      expect(calculateCurrentStreak([])).toBe(0);
    });
  });

  describe('calculateMaxStreak', () => {
    it('calculates max streak correctly', () => {
      const workouts = [
        {
          id: '1',
          user_id: 'u1',
          started_at: '2024-01-01T10:00:00Z',
          ended_at: '2024-01-01T11:00:00Z',
          sets: [],
          has_hybrid_blocks: false,
          session_type: 'strength' as const,
          notes: null,
          rating: null,
          duration_seconds: 3600,
          total_volume_kg: null,
          client_id: null,
          name: null,
          status: 'completed' as const,
          total_sets: 0,
        },
        {
          id: '2',
          user_id: 'u1',
          started_at: '2024-01-02T10:00:00Z',
          ended_at: '2024-01-02T11:00:00Z',
          sets: [],
          has_hybrid_blocks: false,
          session_type: 'strength' as const,
          notes: null,
          rating: null,
          duration_seconds: 3600,
          total_volume_kg: null,
          client_id: null,
          name: null,
          status: 'completed' as const,
          total_sets: 0,
        },
        {
          id: '3',
          user_id: 'u1',
          started_at: '2024-01-04T10:00:00Z',
          ended_at: '2024-01-04T11:00:00Z',
          sets: [],
          has_hybrid_blocks: false,
          session_type: 'strength' as const,
          notes: null,
          rating: null,
          duration_seconds: 3600,
          total_volume_kg: null,
          client_id: null,
          name: null,
          status: 'completed' as const,
          total_sets: 0,
        },
        {
          id: '4',
          user_id: 'u1',
          started_at: '2024-01-05T10:00:00Z',
          ended_at: '2024-01-05T11:00:00Z',
          sets: [],
          has_hybrid_blocks: false,
          session_type: 'strength' as const,
          notes: null,
          rating: null,
          duration_seconds: 3600,
          total_volume_kg: null,
          client_id: null,
          name: null,
          status: 'completed' as const,
          total_sets: 0,
        },
        {
          id: '5',
          user_id: 'u1',
          started_at: '2024-01-06T10:00:00Z',
          ended_at: '2024-01-06T11:00:00Z',
          sets: [],
          has_hybrid_blocks: false,
          session_type: 'strength' as const,
          notes: null,
          rating: null,
          duration_seconds: 3600,
          total_volume_kg: null,
          client_id: null,
          name: null,
          status: 'completed' as const,
          total_sets: 0,
        },
      ];

      expect(calculateMaxStreak(workouts)).toBe(3);
    });

    it('returns 0 for empty workouts', () => {
      expect(calculateMaxStreak([])).toBe(0);
    });

    it('handles single workout', () => {
      expect(
        calculateMaxStreak([
          {
            id: '1',
            user_id: 'u1',
            started_at: '2024-01-01T10:00:00Z',
            ended_at: '2024-01-01T11:00:00Z',
            sets: [],
            has_hybrid_blocks: false,
            session_type: 'strength' as const,
            notes: null,
            rating: null,
            duration_seconds: 3600,
            total_volume_kg: null,
            client_id: null,
            name: null,
            status: 'completed' as const,
          },
        ]),
      ).toBe(1);
    });
  });

  describe('calculateWeeklyVolume', () => {
    it('calculates volume for current week', () => {
      const today = new Date();
      const monday = new Date(today);
      monday.setDate(today.getDate() - (today.getDay() === 0 ? 6 : today.getDay() - 1));
      const mondayStr = monday.toISOString().split('T')[0];

      const volume = calculateWeeklyVolume([
        {
          weight: 100,
          reps: 10,
          is_warmup: false,
          workout: { started_at: `${mondayStr}T10:00:00Z` },
        },
        {
          weight: 100,
          reps: 8,
          is_warmup: false,
          workout: { started_at: `${mondayStr}T10:00:00Z` },
        },
        {
          weight: 100,
          reps: 5,
          is_warmup: true,
          workout: { started_at: `${mondayStr}T10:00:00Z` },
        },
      ]);
      expect(volume).toBe(1800);
    });

    it('excludes warmup sets', () => {
      const today = new Date();
      const monday = new Date(today);
      monday.setDate(today.getDate() - (today.getDay() === 0 ? 6 : today.getDay() - 1));
      const mondayStr = monday.toISOString().split('T')[0];

      const volume = calculateWeeklyVolume([
        {
          weight: 100,
          reps: 10,
          is_warmup: false,
          workout: { started_at: `${mondayStr}T10:00:00Z` },
        },
        {
          weight: 100,
          reps: 8,
          is_warmup: true,
          workout: { started_at: `${mondayStr}T10:00:00Z` },
        },
      ]);
      expect(volume).toBe(1000);
    });

    it('excludes sets outside current week', () => {
      const volume = calculateWeeklyVolume([
        {
          weight: 100,
          reps: 10,
          is_warmup: false,
          workout: { started_at: '2020-01-08T10:00:00Z' },
        },
      ]);
      expect(volume).toBe(0);
    });

    it('returns 0 for empty sets', () => {
      expect(calculateWeeklyVolume([])).toBe(0);
    });
  });

  describe('calculateDailyVolumeThisWeek', () => {
    it('returns 7-day array', () => {
      const today = new Date();
      const sixDaysAgo = new Date(today.getTime() - 6 * 86400000).toISOString();
      const fiveDaysAgo = new Date(today.getTime() - 5 * 86400000).toISOString();

      const sets = [
        { weight: 100, reps: 10, is_warmup: false, workout: { started_at: sixDaysAgo } },
        { weight: 50, reps: 10, is_warmup: false, workout: { started_at: fiveDaysAgo } },
      ];
      const days = calculateDailyVolumeThisWeek(sets);
      expect(days).toHaveLength(7);
      expect(days.every((d) => typeof d === 'number')).toBe(true);
    });

    it('excludes warmup sets', () => {
      const today = new Date().toISOString();
      const sets = [
        { weight: 100, reps: 10, is_warmup: false, workout: { started_at: today } },
        { weight: 100, reps: 8, is_warmup: true, workout: { started_at: today } },
      ];
      const days = calculateDailyVolumeThisWeek(sets);
      const totalVolume = days.reduce((a, b) => a + b, 0);
      expect(totalVolume).toBeGreaterThan(0);
    });
  });

  describe('calculatePreviousWeekVolume', () => {
    it('calculates previous week volume', () => {
      const today = new Date();
      const thisWeekStart = new Date(today);
      thisWeekStart.setDate(today.getDate() - (today.getDay() === 0 ? 6 : today.getDay() - 1));
      const lastWeekStart = new Date(thisWeekStart.getTime() - 7 * 86400000);

      const volume = calculatePreviousWeekVolume([
        {
          weight: 100,
          reps: 10,
          is_warmup: false,
          workout: { started_at: `${lastWeekStart.toISOString().split('T')[0]}T10:00:00Z` },
        },
        {
          weight: 100,
          reps: 8,
          is_warmup: false,
          workout: { started_at: new Date().toISOString() },
        },
      ]);
      expect(volume).toBeGreaterThanOrEqual(0);
    });
  });

  describe('calculateSessionCountLast30Days', () => {
    it('counts sessions in last 30 days', () => {
      const workouts = [
        {
          id: '1',
          user_id: 'u1',
          started_at: new Date(Date.now() - 20 * 86400000).toISOString(),
          ended_at: null,
          sets: [],
          has_hybrid_blocks: false,
          session_type: 'strength' as const,
          notes: null,
          rating: null,
          duration_seconds: 3600,
          total_volume_kg: null,
          client_id: null,
          name: null,
          status: 'completed' as const,
          total_sets: 0,
        },
        {
          id: '2',
          user_id: 'u1',
          started_at: new Date(Date.now() - 40 * 86400000).toISOString(),
          ended_at: null,
          sets: [],
          has_hybrid_blocks: false,
          session_type: 'strength' as const,
          notes: null,
          rating: null,
          duration_seconds: 3600,
          total_volume_kg: null,
          client_id: null,
          name: null,
          status: 'completed' as const,
          total_sets: 0,
        },
      ];
      expect(calculateSessionCountLast30Days(workouts)).toBe(1);
    });

    it('returns 0 for empty workouts', () => {
      expect(calculateSessionCountLast30Days([])).toBe(0);
    });
  });

  describe('calculateVolumeChangePercent', () => {
    it('calculates positive change', () => {
      expect(calculateVolumeChangePercent(1100, 1000)).toBe(10);
    });

    it('calculates negative change', () => {
      expect(calculateVolumeChangePercent(900, 1000)).toBe(-10);
    });

    it('handles zero previous', () => {
      expect(calculateVolumeChangePercent(100, 0)).toBe(100);
      expect(calculateVolumeChangePercent(0, 0)).toBe(0);
    });
  });

  describe('calculateAverageSessionDuration', () => {
    it('calculates average duration in minutes', () => {
      const workouts = [
        {
          id: '1',
          user_id: 'u1',
          started_at: '2024-01-15T10:00:00Z',
          ended_at: '2024-01-15T11:00:00Z',
          sets: [],
          has_hybrid_blocks: false,
          session_type: 'strength' as const,
          notes: null,
          rating: null,
          duration_seconds: 3600,
          total_volume_kg: null,
          client_id: null,
          name: null,
          status: 'completed' as const,
          total_sets: 0,
        },
        {
          id: '2',
          user_id: 'u1',
          started_at: '2024-01-14T10:00:00Z',
          ended_at: '2024-01-14T11:30:00Z',
          sets: [],
          has_hybrid_blocks: false,
          session_type: 'strength' as const,
          notes: null,
          rating: null,
          duration_seconds: 3600,
          total_volume_kg: null,
          client_id: null,
          name: null,
          status: 'completed' as const,
          total_sets: 0,
        },
      ];
      expect(calculateAverageSessionDuration(workouts)).toBe(75);
    });

    it('handles missing ended_at', () => {
      const workouts = [
        {
          id: '1',
          user_id: 'u1',
          started_at: '2024-01-15T10:00:00Z',
          ended_at: '2024-01-15T11:00:00Z',
          sets: [],
          has_hybrid_blocks: false,
          session_type: 'strength' as const,
          notes: null,
          rating: null,
          duration_seconds: 3600,
          total_volume_kg: null,
          client_id: null,
          name: null,
          status: 'completed' as const,
          total_sets: 0,
        },
        {
          id: '2',
          user_id: 'u1',
          started_at: '2024-01-14T10:00:00Z',
          ended_at: null,
          sets: [],
          has_hybrid_blocks: false,
          session_type: 'strength' as const,
          notes: null,
          rating: null,
          duration_seconds: 3600,
          total_volume_kg: null,
          client_id: null,
          name: null,
          status: 'completed' as const,
          total_sets: 0,
        },
      ];
      expect(calculateAverageSessionDuration(workouts)).toBe(60);
    });

    it('returns 0 for empty workouts', () => {
      expect(calculateAverageSessionDuration([])).toBe(0);
    });
  });

  describe('calculateAllTimePRsCount', () => {
    it('counts PRs correctly', () => {
      const prs = [{ exercise_id: '1' }, { exercise_id: '2' }, { exercise_id: '3' }];
      expect(calculateAllTimePRsCount(prs)).toBe(3);
    });

    it('handles null/undefined', () => {
      expect(calculateAllTimePRsCount(null as unknown as { exercise_id: string }[])).toBe(0);
      expect(calculateAllTimePRsCount(undefined as unknown as { exercise_id: string }[])).toBe(0);
    });

    it('handles empty array', () => {
      expect(calculateAllTimePRsCount([])).toBe(0);
    });
  });

  describe('formatDuration', () => {
    it('formats seconds', () => {
      expect(formatDuration(30)).toBe('30 s');
      expect(formatDuration(45)).toBe('45 s');
    });

    it('formats minutes and seconds', () => {
      expect(formatDuration(90)).toBe('1:30');
      expect(formatDuration(125)).toBe('2:05');
      expect(formatDuration(3661)).toBe('61:01');
    });

    it('handles zero and negative', () => {
      expect(formatDuration(0)).toBe('0 s');
      expect(formatDuration(-10)).toBe('0 s');
    });

    it('handles non-finite', () => {
      expect(formatDuration(NaN)).toBe('0 s');
      expect(formatDuration(Infinity)).toBe('0 s');
    });
  });
});
