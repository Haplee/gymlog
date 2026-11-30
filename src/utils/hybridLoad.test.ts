import { describe, it, expect } from 'vitest';
import {
  calculateDailyHybridLoad,
  type GymLogExport,
  type GymLogWorkout,
  type GymLogSet,
} from './hybridLoad';

function createTestWorkout(sets: GymLogSet[], startedAt: string): GymLogWorkout {
  return {
    started_at: startedAt,
    finished_at: new Date(new Date(startedAt).getTime() + 3600000).toISOString(),
    sets,
  };
}

function createTestExport(workouts: GymLogWorkout[]): GymLogExport {
  return {
    app: 'GymLog',
    version: 1,
    exported_at: new Date().toISOString(),
    workouts,
  };
}

describe('calculateDailyHybridLoad', () => {
  const bodyWeightKg = 100;
  const emptyFitbitLoad: Record<string, number> = {};

  it('ignora series con is_warmup: true', () => {
    const sets: GymLogSet[] = [
      {
        exercise: 'Sentadilla',
        set_num: 1,
        reps: 10,
        weight: 100,
        is_warmup: true,
        rpe: 7,
        notes: null,
      },
      {
        exercise: 'Sentadilla',
        set_num: 2,
        reps: 10,
        weight: 100,
        is_warmup: false,
        rpe: 8,
        notes: null,
      },
    ];
    const exportData = createTestExport([createTestWorkout(sets, '2026-11-20T10:00:00.000Z')]);

    const result = calculateDailyHybridLoad(exportData, emptyFitbitLoad, bodyWeightKg);

    // Solo la segunda serie cuenta (is_warmup: false)
    // effectiveWeight = 100, bodyWeight = 100, reps = 10, rpeFactor(8) = 0.5 + 0.5 * exp(0.35 * 2) ≈ 1.5069, multiplier(compound) = 1.35
    // setLoad = (100/100) * 10 * 1.5069 * 1.35 ≈ 20.34
    const day = result.find((d) => d.date === '2026-11-20');
    expect(day).toBeDefined();
    expect(day!.effectiveSets).toBe(1);
    expect(day!.rawNeuromuscularScore).toBeCloseTo(20.34, 1);
  });

  it('ignora series con reps: 0', () => {
    const sets: GymLogSet[] = [
      {
        exercise: 'Sentadilla',
        set_num: 1,
        reps: 0,
        weight: 100,
        is_warmup: false,
        rpe: 8,
        notes: null,
      },
      {
        exercise: 'Sentadilla',
        set_num: 2,
        reps: 10,
        weight: 100,
        is_warmup: false,
        rpe: 8,
        notes: null,
      },
    ];
    const exportData = createTestExport([createTestWorkout(sets, '2026-11-20T10:00:00.000Z')]);

    const result = calculateDailyHybridLoad(exportData, emptyFitbitLoad, bodyWeightKg);

    const day = result.find((d) => d.date === '2026-11-20');
    expect(day).toBeDefined();
    expect(day!.effectiveSets).toBe(1);
  });

  it('usa peso corporal efectivo para ejercicios con weight: 0 (flexiones)', () => {
    const sets: GymLogSet[] = [
      {
        exercise: 'Flexiones',
        set_num: 1,
        reps: 20,
        weight: 0,
        is_warmup: false,
        rpe: 8,
        notes: null,
      },
    ];
    const exportData = createTestExport([createTestWorkout(sets, '2026-11-20T10:00:00.000Z')]);

    const result = calculateDailyHybridLoad(exportData, emptyFitbitLoad, bodyWeightKg);

    const day = result.find((d) => d.date === '2026-11-20');
    expect(day).toBeDefined();
    // effectiveWeight = bodyWeight * 0.65 = 65
    // "flexiones" no coincide con ISOLATION_KEYWORDS, multiplier = 1.0 (default)
    // setLoad = (65/100) * 20 * rpeFactor(8) * 1.0
    // rpeFactor(8) = 0.5 + 0.5 * exp(0.35 * 2) ≈ 1.5069
    // setLoad = 0.65 * 20 * 1.5069 * 1.0 ≈ 19.59
    expect(day!.rawNeuromuscularScore).toBeCloseTo(19.59, 1);
  });

  it('usa peso corporal efectivo para ejercicios con weight: 0 (salto)', () => {
    const sets: GymLogSet[] = [
      {
        exercise: 'Salto al cajón',
        set_num: 1,
        reps: 5,
        weight: 0,
        is_warmup: false,
        rpe: 8,
        notes: null,
      },
    ];
    const exportData = createTestExport([createTestWorkout(sets, '2026-11-20T10:00:00.000Z')]);

    const result = calculateDailyHybridLoad(exportData, emptyFitbitLoad, bodyWeightKg);

    const day = result.find((d) => d.date === '2026-11-20');
    expect(day).toBeDefined();
    // effectiveWeight = bodyWeight * 1.0 = 100
    // setLoad = (100/100) * 5 * rpeFactor(8) * multiplier(compound: 1.35)
    // rpeFactor(8) = 0.5 + 0.5 * exp(0.35 * 2) ≈ 1.5069
    // setLoad = 5 * 1.5069 * 1.35 ≈ 10.17
    expect(day!.rawNeuromuscularScore).toBeCloseTo(10.17, 1);
  });

  it('aplica factor RPE por defecto (8.0) cuando rpe es null', () => {
    const sets: GymLogSet[] = [
      {
        exercise: 'Sentadilla',
        set_num: 1,
        reps: 10,
        weight: 100,
        is_warmup: false,
        rpe: null,
        notes: null,
      },
    ];
    const exportData = createTestExport([createTestWorkout(sets, '2026-11-20T10:00:00.000Z')]);

    const result = calculateDailyHybridLoad(exportData, emptyFitbitLoad, bodyWeightKg);

    const day = result.find((d) => d.date === '2026-11-20');
    expect(day).toBeDefined();
    // rpeFactor(8) = 0.5 + 0.5 * exp(0.35 * 2) ≈ 1.5069
    // setLoad = (100/100) * 10 * 1.5069 * 1.35 ≈ 20.34
    expect(day!.rawNeuromuscularScore).toBeCloseTo(20.34, 1);
  });

  it('agrupa por fecha respetando zona horaria Europe/Madrid', () => {
    // 23:00 UTC del 20 nov = 00:00 CET del 21 nov (horario invierno)
    // 22:00 UTC del 20 nov = 23:00 CET del 20 nov (horario verano DST)
    // Usamos fechas que caigan claramente en días diferentes en Madrid
    const sets1: GymLogSet[] = [
      {
        exercise: 'Sentadilla',
        set_num: 1,
        reps: 10,
        weight: 100,
        is_warmup: false,
        rpe: 8,
        notes: null,
      },
    ];
    const sets2: GymLogSet[] = [
      {
        exercise: 'Press banca',
        set_num: 1,
        reps: 10,
        weight: 80,
        is_warmup: false,
        rpe: 8,
        notes: null,
      },
    ];
    const exportData = createTestExport([
      createTestWorkout(sets1, '2026-11-20T23:00:00.000Z'), // 21 nov en Madrid (CET)
      createTestWorkout(sets2, '2026-11-21T10:00:00.000Z'), // 21 nov en Madrid
    ]);

    const result = calculateDailyHybridLoad(exportData, emptyFitbitLoad, bodyWeightKg);

    // Ambas deberían agruparse en 2026-11-21 (Madrid time)
    const day21 = result.find((d) => d.date === '2026-11-21');
    const day20 = result.find((d) => d.date === '2026-11-20');

    expect(day21).toBeDefined();
    expect(day21!.effectiveSets).toBe(2);
    expect(day20).toBeUndefined();
  });

  it('calcula hybridAcwr correctamente (agudo 7d / crónico 28d)', () => {
    // Crear 28 días de datos con carga constante = 10
    const workouts: GymLogWorkout[] = [];
    const baseDate = new Date('2026-10-25T10:00:00.000Z'); // 28 días antes del 2026-11-22

    for (let i = 0; i < 28; i++) {
      const date = new Date(baseDate);
      date.setDate(date.getDate() + i);
      const sets: GymLogSet[] = [
        {
          exercise: 'Sentadilla',
          set_num: 1,
          reps: 10,
          weight: 50,
          is_warmup: false,
          rpe: 8,
          notes: null,
        },
      ];
      workouts.push(createTestWorkout(sets, date.toISOString()));
    }

    const exportData = createTestExport(workouts);
    const result = calculateDailyHybridLoad(exportData, emptyFitbitLoad, bodyWeightKg);

    // El último día (2026-11-21) debería tener ACWR ≈ 1.0 (carga constante)
    const lastDay = result.find((d) => d.date === '2026-11-21');
    expect(lastDay).toBeDefined();
    expect(lastDay!.hybridAcwr).toBeCloseTo(1.0, 1);

    // Verificar que hay 28 días de datos
    expect(result.length).toBe(28);
  });

  it('calcula ACWR > 1 cuando la carga aguda sube', () => {
    // 21 días de carga baja (5) + 7 días de carga alta (20)
    const workouts: GymLogWorkout[] = [];
    const baseDate = new Date('2026-10-25T10:00:00.000Z');

    // 21 días de carga baja
    for (let i = 0; i < 21; i++) {
      const date = new Date(baseDate);
      date.setDate(date.getDate() + i);
      const sets: GymLogSet[] = [
        {
          exercise: 'Sentadilla',
          set_num: 1,
          reps: 5,
          weight: 50,
          is_warmup: false,
          rpe: 8,
          notes: null,
        },
      ];
      workouts.push(createTestWorkout(sets, date.toISOString()));
    }

    // 7 días de carga alta
    for (let i = 21; i < 28; i++) {
      const date = new Date(baseDate);
      date.setDate(date.getDate() + i);
      const sets: GymLogSet[] = [
        {
          exercise: 'Sentadilla',
          set_num: 1,
          reps: 10,
          weight: 100,
          is_warmup: false,
          rpe: 8,
          notes: null,
        },
      ];
      workouts.push(createTestWorkout(sets, date.toISOString()));
    }

    const exportData = createTestExport(workouts);
    const result = calculateDailyHybridLoad(exportData, emptyFitbitLoad, bodyWeightKg);

    // El último día debería tener ACWR > 1
    const lastDay = result.find((d) => d.date === '2026-11-21');
    expect(lastDay).toBeDefined();
    expect(lastDay!.hybridAcwr).toBeGreaterThan(1.0);
  });

  it('calcula ACWR < 1 cuando la carga aguda baja', () => {
    // 21 días de carga alta (20) + 7 días de carga baja (5)
    const workouts: GymLogWorkout[] = [];
    const baseDate = new Date('2026-10-25T10:00:00.000Z');

    // 21 días de carga alta
    for (let i = 0; i < 21; i++) {
      const date = new Date(baseDate);
      date.setDate(date.getDate() + i);
      const sets: GymLogSet[] = [
        {
          exercise: 'Sentadilla',
          set_num: 1,
          reps: 10,
          weight: 100,
          is_warmup: false,
          rpe: 8,
          notes: null,
        },
      ];
      workouts.push(createTestWorkout(sets, date.toISOString()));
    }

    // 7 días de carga baja
    for (let i = 21; i < 28; i++) {
      const date = new Date(baseDate);
      date.setDate(date.getDate() + i);
      const sets: GymLogSet[] = [
        {
          exercise: 'Sentadilla',
          set_num: 1,
          reps: 5,
          weight: 50,
          is_warmup: false,
          rpe: 8,
          notes: null,
        },
      ];
      workouts.push(createTestWorkout(sets, date.toISOString()));
    }

    const exportData = createTestExport(workouts);
    const result = calculateDailyHybridLoad(exportData, emptyFitbitLoad, bodyWeightKg);

    // El último día debería tener ACWR < 1
    const lastDay = result.find((d) => d.date === '2026-11-21');
    expect(lastDay).toBeDefined();
    expect(lastDay!.hybridAcwr).toBeLessThan(1.0);
  });

  it('combina datos de GymLog y Fitbit correctamente', () => {
    const sets: GymLogSet[] = [
      {
        exercise: 'Sentadilla',
        set_num: 1,
        reps: 10,
        weight: 100,
        is_warmup: false,
        rpe: 8,
        notes: null,
      },
    ];
    const exportData = createTestExport([createTestWorkout(sets, '2026-11-20T10:00:00.000Z')]);

    const fitbitLoad: Record<string, number> = {
      '2026-11-20': 15.5,
    };

    const result = calculateDailyHybridLoad(exportData, fitbitLoad, bodyWeightKg);

    const day = result.find((d) => d.date === '2026-11-20');
    expect(day).toBeDefined();
    expect(day!.fitbitCardioLoad).toBe(15.5);
    expect(day!.equivalentCardioLoad).toBeGreaterThan(0);
    // Usar toBeCloseTo con precisión más permisiva para evitar problemas de precisión de punto flotante
    expect(day!.hybridTotalLoad).toBeCloseTo(
      day!.fitbitCardioLoad + 0.85 * day!.equivalentCardioLoad,
      1,
    );
  });

  it('incluye días solo de Fitbit aunque no haya datos de GymLog', () => {
    const exportData = createTestExport([]);

    const fitbitLoad: Record<string, number> = {
      '2026-11-20': 10.0,
      '2026-11-21': 12.5,
    };

    const result = calculateDailyHybridLoad(exportData, fitbitLoad, bodyWeightKg);

    expect(result.length).toBe(2);
    const day20 = result.find((d) => d.date === '2026-11-20');
    const day21 = result.find((d) => d.date === '2026-11-21');
    expect(day20).toBeDefined();
    expect(day21).toBeDefined();
    expect(day20!.rawNeuromuscularScore).toBe(0);
    expect(day20!.equivalentCardioLoad).toBe(0);
    expect(day20!.hybridTotalLoad).toBe(10.0);
  });

  it('devuelve ACWR = 1.0 cuando chronicMean es 0', () => {
    // Solo 1 día de datos
    const sets: GymLogSet[] = [
      {
        exercise: 'Sentadilla',
        set_num: 1,
        reps: 10,
        weight: 100,
        is_warmup: false,
        rpe: 8,
        notes: null,
      },
    ];
    const exportData = createTestExport([createTestWorkout(sets, '2026-11-20T10:00:00.000Z')]);

    const result = calculateDailyHybridLoad(exportData, emptyFitbitLoad, bodyWeightKg);

    const day = result.find((d) => d.date === '2026-11-20');
    expect(day).toBeDefined();
    expect(day!.hybridAcwr).toBe(1.0);
  });
});
