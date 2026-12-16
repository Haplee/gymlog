import { describe, it, expect } from 'vitest';
import {
  calculateEstimated1RM,
  calculateSessionVolume,
  buildProgressionData,
} from '../progressionMetrics';

describe('progressionMetrics', () => {
  describe('calculateEstimated1RM', () => {
    it('calculates 1RM correctly using Epley formula', () => {
      // Formula Epley: weight * (1 + reps / 30)
      expect(calculateEstimated1RM(100, 10)).toBeCloseTo(133.3, 1);
      expect(calculateEstimated1RM(60, 5)).toBeCloseTo(70.0, 1);
      expect(calculateEstimated1RM(140, 1)).toBe(140);
    });

    it('handles edge cases', () => {
      expect(calculateEstimated1RM(0, 10)).toBe(0);
      expect(calculateEstimated1RM(100, 0)).toBe(0);
    });
  });

  describe('calculateSessionVolume', () => {
    it('calculates volume correctly', () => {
      expect(
        calculateSessionVolume([
          { weight: 100, reps: 10 },
          { weight: 60, reps: 15 },
        ]),
      ).toBe(1900);
      expect(calculateSessionVolume([])).toBe(0);
    });

    it('handles single set', () => {
      expect(calculateSessionVolume([{ weight: 80, reps: 8 }])).toBe(640);
    });
  });

  describe('buildProgressionData', () => {
    const mockSets = [
      {
        weight: 100,
        reps: 10,
        exercise: { name: 'Press Banca' },
        workout: { started_at: '2024-01-01T10:00:00Z' },
      },
      {
        weight: 100,
        reps: 8,
        exercise: { name: 'Press Banca' },
        workout: { started_at: '2024-01-01T10:00:00Z' },
      },
      {
        weight: 102.5,
        reps: 10,
        exercise: { name: 'Press Banca' },
        workout: { started_at: '2024-01-08T10:00:00Z' },
      },
      {
        weight: 102.5,
        reps: 8,
        exercise: { name: 'Press Banca' },
        workout: { started_at: '2024-01-08T10:00:00Z' },
      },
      {
        weight: 105,
        reps: 10,
        exercise: { name: 'Press Banca' },
        workout: { started_at: '2024-01-15T10:00:00Z' },
      },
      {
        weight: 105,
        reps: 8,
        exercise: { name: 'Press Banca' },
        workout: { started_at: '2024-01-15T10:00:00Z' },
      },
      {
        weight: 100,
        reps: 10,
        exercise: { name: 'Sentadilla' },
        workout: { started_at: '2024-01-01T10:00:00Z' },
      },
    ];

    it('builds 1RM progression correctly', () => {
      const result = buildProgressionData(mockSets, 'Press Banca', '1rm');
      expect(result.length).toBe(3); // 3 weeks of data
      expect(result[0].date).toBe('2024-01-01');
      expect(result[1].date).toBe('2024-01-08');
      expect(result[2].date).toBe('2024-01-15');

      // 1RM for 100kg x 10 = 133.3 (Epley), for 102.5 x 10 = 136.7, for 105 x 10 = 140.0
      expect(result[0].value).toBeCloseTo(133.3, 1);
      expect(result[1].value).toBeCloseTo(136.7, 1);
      expect(result[2].value).toBeCloseTo(140.0, 1);
    });

    it('marks PRs correctly', () => {
      const result = buildProgressionData(mockSets, 'Press Banca', '1rm');
      expect(result[0].isPR).toBe(true);
      expect(result[1].isPR).toBe(true);
      expect(result[2].isPR).toBe(true);
    });

    it('builds maxWeight progression correctly', () => {
      const result = buildProgressionData(mockSets, 'Press Banca', 'maxWeight');
      expect(result.length).toBe(3);
      expect(result[0].value).toBe(100);
      expect(result[1].value).toBe(102.5);
      expect(result[2].value).toBe(105);
    });

    it('builds volume progression correctly', () => {
      const result = buildProgressionData(mockSets, 'Press Banca', 'volume');
      expect(result.length).toBe(3);
      // Week 1: 100*10 + 100*8 = 1800
      expect(result[0].value).toBe(1800);
      // Week 2: 102.5*10 + 102.5*8 = 1845
      expect(result[1].value).toBe(1845);
      // Week 3: 105*10 + 105*8 = 1890
      expect(result[2].value).toBe(1890);
    });

    it('filters by exercise name', () => {
      const result = buildProgressionData(mockSets, 'Sentadilla', '1rm');
      expect(result.length).toBe(1);
      expect(result[0].date).toBe('2024-01-01');
    });

    it('handles empty sets', () => {
      const result = buildProgressionData([], 'Press Banca', '1rm');
      expect(result).toEqual([]);
    });

    it('handles sets without workout date', () => {
      const setsWithoutDate = [
        { weight: 100, reps: 10, exercise: { name: 'Press Banca' }, workout: { started_at: null } },
      ];
      const result = buildProgressionData(setsWithoutDate, 'Press Banca', '1rm');
      expect(result).toEqual([]);
    });

    it('rounds values to 1 decimal', () => {
      const sets = [
        {
          weight: 100,
          reps: 10,
          exercise: { name: 'Test' },
          workout: { started_at: '2024-01-01T10:00:00Z' },
        },
      ];
      const result = buildProgressionData(sets, 'Test', '1rm');
      expect(result[0].value).toBeCloseTo(133.3, 1); // rounded to 1 decimal (Epley)
    });
  });
});
