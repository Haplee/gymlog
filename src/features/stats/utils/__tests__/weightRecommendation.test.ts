import { describe, it, expect } from 'vitest';
import {
  getUnifiedExerciseRecommendation,
  autoDetectWarmup,
  type AutoRegSession,
  type AutoRegSet,
} from '../weightRecommendation';

/** Crea una sesión con las series dadas. */
const session = (date: string, sets: AutoRegSet[]): AutoRegSession => ({
  date,
  sets,
});

/** Crea una serie simple. */
const set = (weight: number, reps: number, overrides: Partial<AutoRegSet> = {}): AutoRegSet => ({
  weight,
  reps,
  is_warmup: false,
  rpe: null,
  rir: null,
  ...overrides,
});

/** Helper para evitar non-null assertions. */
const expectResult = <T>(result: T | null, expectations: (value: T) => void): void => {
  expect(result).not.toBeNull();
  if (result) expectations(result);
};

describe('weightRecommendation', () => {
  describe('lastRpe calculation', () => {
    it('usa rpe explícito cuando rir es null', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [set(100, 8, { rpe: 9, rir: null })]),
        session('2026-11-27T10:00:00Z', [set(100, 8, { rpe: 9, rir: null })]),
      ];

      // En overload con RPE 9 (> 8.5) debe mantener peso y sumar +1 rep
      const result = getUnifiedExerciseRecommendation(sessions, 'overload', 2.5);
      expectResult(result, (r) => {
        expect(r.recommendedWeight).toBe(100);
        expect(r.targetReps).toBe(9);
        expect(r.reasonKey).toBe('coach.reason.overload_consolidate');
      });
    });

    it('deriva RPE de rir cuando rpe es null', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [set(100, 8, { rpe: null, rir: 2 })]),
        session('2026-11-27T10:00:00Z', [set(100, 8, { rpe: null, rir: 2 })]),
      ];

      // RIR 2 -> RPE 8 (10 - 2), que es <= 8.5, así que sube carga
      const result = getUnifiedExerciseRecommendation(sessions, 'overload', 2.5);
      expectResult(result, (r) => {
        expect(r.recommendedWeight).toBe(102.5);
        expect(r.targetReps).toBe(8);
        expect(r.reasonKey).toBe('coach.reason.overload_increase');
      });
    });

    it('usa fallback 8.5 cuando no hay rpe ni rir', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [set(100, 8, { rpe: null, rir: null })]),
        session('2026-11-27T10:00:00Z', [set(100, 8, { rpe: null, rir: null })]),
      ];

      // Sin esfuerzo registrado, fallback 8.5 -> sube carga
      const result = getUnifiedExerciseRecommendation(sessions, 'overload', 2.5);
      expectResult(result, (r) => {
        expect(r.recommendedWeight).toBe(102.5);
        expect(r.targetReps).toBe(8);
      });
    });
  });

  describe('autoDetectWarmup', () => {
    it('marca series < 75% de la Top Set como calentamiento', () => {
      const sets: AutoRegSet[] = [
        set(60, 6), // 60/130 = 46% < 75% -> warmup
        set(100, 6), // 100/130 = 77% >= 75% -> efectiva
        set(120, 4), // 120/130 = 92% >= 75% -> efectiva
        set(130, 5), // Top Set
      ];

      const result = autoDetectWarmup(sets);
      expect(result[0].is_warmup).toBe(true);
      expect(result[1].is_warmup).toBe(false);
      expect(result[2].is_warmup).toBe(false);
      expect(result[3].is_warmup).toBe(false);
    });

    it('no marca como warmup si ya lo está explícitamente', () => {
      const sets: AutoRegSet[] = [set(60, 6, { is_warmup: true }), set(100, 6), set(130, 5)];

      const result = autoDetectWarmup(sets);
      expect(result[0].is_warmup).toBe(true);
      expect(result[1].is_warmup).toBe(false);
      expect(result[2].is_warmup).toBe(false);
    });

    it('no modifica series si no hay series válidas', () => {
      const sets: AutoRegSet[] = [set(0, 0), set(-10, 5)];

      const result = autoDetectWarmup(sets);
      expect(result).toEqual(sets);
    });
  });

  describe('filterValidSets (internal via getUnifiedExerciseRecommendation)', () => {
    it('excluye series con is_warmup: true', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [set(100, 8, { is_warmup: true })]),
        session('2026-11-27T10:00:00Z', [set(100, 8)]),
      ];

      const result = getUnifiedExerciseRecommendation(sessions, 'maintenance', 2.5);
      expectResult(result, (r) => {
        expect(r.referenceWeight).toBe(100);
      });
    });

    it('excluye series con weight <= 0', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [set(0, 8)]),
        session('2026-11-27T10:00:00Z', [set(100, 8)]),
      ];

      const result = getUnifiedExerciseRecommendation(sessions, 'maintenance', 2.5);
      expectResult(result, (r) => {
        expect(r.referenceWeight).toBe(100);
      });
    });

    it('excluye series con reps <= 0', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [set(100, 0)]),
        session('2026-11-27T10:00:00Z', [set(100, 8)]),
      ];

      const result = getUnifiedExerciseRecommendation(sessions, 'maintenance', 2.5);
      expectResult(result, (r) => {
        expect(r.referenceWeight).toBe(100);
      });
    });

    it('devuelve null si no hay series válidas', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [set(0, 0, { is_warmup: true })]),
        session('2026-11-27T10:00:00Z', [set(0, 0)]),
      ];

      const result = getUnifiedExerciseRecommendation(sessions, 'maintenance', 2.5);
      expect(result).toBeNull();
    });
  });

  describe('getUnifiedExerciseRecommendation - deload phase', () => {
    it('calcula 70% del peso base redondeado al escalón', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [set(130, 5)]),
        session('2026-11-27T10:00:00Z', [set(130, 5)]),
      ];

      const result = getUnifiedExerciseRecommendation(sessions, 'deload', 2.5);
      expectResult(result, (r) => {
        expect(r.phase).toBe('deload');
        // 130 * 0.7 = 91 -> redondeado a 90 (múltiplo de 2.5)
        expect(r.recommendedWeight).toBe(90);
        expect(r.targetReps).toBe(5);
        expect(r.referenceWeight).toBe(130);
        expect(r.reasonKey).toBe('coach.reason.deload_unified');
      });
    });

    it('redondea correctamente con escalón 1kg', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [set(130, 5)]),
        session('2026-11-27T10:00:00Z', [set(130, 5)]),
      ];

      const result = getUnifiedExerciseRecommendation(sessions, 'deload', 1);
      expectResult(result, (r) => {
        // 130 * 0.7 = 91 -> redondeado a 91 (múltiplo de 1)
        expect(r.recommendedWeight).toBe(91);
      });
    });
  });

  describe('getUnifiedExerciseRecommendation - maintenance phase', () => {
    it('mantiene exactamente baseWeight y baseReps', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [set(130, 5)]),
        session('2026-11-27T10:00:00Z', [set(130, 5)]),
      ];

      const result = getUnifiedExerciseRecommendation(sessions, 'maintenance', 2.5);
      expectResult(result, (r) => {
        expect(r.phase).toBe('maintenance');
        expect(r.recommendedWeight).toBe(130);
        expect(r.targetReps).toBe(5);
        expect(r.referenceWeight).toBe(130);
        expect(r.reasonKey).toBe('coach.reason.maintenance_unified');
      });
    });
  });

  describe('getUnifiedExerciseRecommendation - overload phase', () => {
    it('sube carga (+stepKg) si RPE <= 8.5', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [set(130, 5, { rpe: 8 })]),
        session('2026-11-27T10:00:00Z', [set(130, 5, { rpe: 8 })]),
      ];

      const result = getUnifiedExerciseRecommendation(sessions, 'overload', 2.5);
      expectResult(result, (r) => {
        expect(r.phase).toBe('overload');
        expect(r.recommendedWeight).toBe(132.5); // 130 + 2.5
        expect(r.targetReps).toBe(5);
        expect(r.reasonKey).toBe('coach.reason.overload_increase');
      });
    });

    it('mantiene peso y suma +1 rep si RPE >= 9', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [set(130, 5, { rpe: 9 })]),
        session('2026-11-27T10:00:00Z', [set(130, 5, { rpe: 9 })]),
      ];

      const result = getUnifiedExerciseRecommendation(sessions, 'overload', 2.5);
      expectResult(result, (r) => {
        expect(r.phase).toBe('overload');
        expect(r.recommendedWeight).toBe(130);
        expect(r.targetReps).toBe(6); // +1 rep
        expect(r.reasonKey).toBe('coach.reason.overload_consolidate');
      });
    });

    it('usa RPE derivado de RIR cuando RPE es null', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [set(130, 5, { rpe: null, rir: 2 })]), // RPE 8
        session('2026-11-27T10:00:00Z', [set(130, 5, { rpe: null, rir: 2 })]),
      ];

      const result = getUnifiedExerciseRecommendation(sessions, 'overload', 2.5);
      expectResult(result, (r) => {
        expect(r.recommendedWeight).toBe(132.5); // RPE 8 <= 8.5 -> sube
      });
    });

    it('usa RPE derivado de RIR alto cuando RPE es null', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [set(130, 5, { rpe: null, rir: 0 })]), // RPE 10
        session('2026-11-27T10:00:00Z', [set(130, 5, { rpe: null, rir: 0 })]),
      ];

      const result = getUnifiedExerciseRecommendation(sessions, 'overload', 2.5);
      expectResult(result, (r) => {
        expect(r.recommendedWeight).toBe(130); // RPE 10 >= 9 -> mantiene
        expect(r.targetReps).toBe(6);
      });
    });

    it('usa fallback 8.5 cuando no hay esfuerzo registrado', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [set(130, 5, { rpe: null, rir: null })]),
        session('2026-11-27T10:00:00Z', [set(130, 5, { rpe: null, rir: null })]),
      ];

      const result = getUnifiedExerciseRecommendation(sessions, 'overload', 2.5);
      expectResult(result, (r) => {
        expect(r.recommendedWeight).toBe(132.5); // fallback 8.5 <= 8.5 -> sube
      });
    });
  });

  describe('autoDetectWarmup integration with getUnifiedExerciseRecommendation', () => {
    it('filtra rampas de aproximación no marcadas y toma Top Set correcto', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [
          set(60, 6), // warmup auto-detectado (46%)
          set(100, 6), // efectiva (77%)
          set(120, 4), // efectiva (92%)
          set(130, 5), // Top Set
        ]),
        session('2026-11-27T10:00:00Z', [set(60, 6), set(100, 6), set(120, 4), set(130, 5)]),
      ];

      const result = getUnifiedExerciseRecommendation(sessions, 'maintenance', 2.5);
      expectResult(result, (r) => {
        expect(r.referenceWeight).toBe(130);
        expect(r.recommendedWeight).toBe(130);
      });
    });

    it('ignora series marcadas explícitamente como warmup', () => {
      const sessions = [
        session('2026-11-20T10:00:00Z', [
          set(60, 6, { is_warmup: true }),
          set(100, 6, { is_warmup: true }),
          set(130, 5),
        ]),
        session('2026-11-27T10:00:00Z', [
          set(60, 6, { is_warmup: true }),
          set(100, 6, { is_warmup: true }),
          set(130, 5),
        ]),
      ];

      const result = getUnifiedExerciseRecommendation(sessions, 'maintenance', 2.5);
      expectResult(result, (r) => {
        expect(r.referenceWeight).toBe(130);
      });
    });
  });
});
