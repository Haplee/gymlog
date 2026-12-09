import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import {
  calculateCurrentStreak,
  calculateMaxStreak,
  calculateWeeklyVolume,
  calculateDailyVolumeThisWeek,
  calculatePreviousWeekVolume,
  calculateSessionCountLast30Days,
  calculateAverageSessionDuration,
  calculateAllTimePRsCount,
  formatDuration,
  calculateVolumeChangePercent,
  isWorkingSet,
} from '../kpiCalculations';
import type { WorkoutWithSets } from '@shared/lib/types';

const workout = (startedAt: string): WorkoutWithSets =>
  ({ started_at: startedAt }) as WorkoutWithSets;

// Fecha local de referencia: miércoles 10 junio 2026, 12:00 local
const NOW = new Date(2026, 5, 10, 12, 0, 0);

beforeEach(() => {
  vi.useFakeTimers();
  vi.setSystemTime(NOW);
});

afterEach(() => {
  vi.useRealTimers();
});

describe('calculateCurrentStreak', () => {
  it('cuenta racha anclada en hoy', () => {
    const workouts = [
      workout(new Date(2026, 5, 10, 9, 0).toISOString()),
      workout(new Date(2026, 5, 9, 9, 0).toISOString()),
      workout(new Date(2026, 5, 8, 9, 0).toISOString()),
    ];
    expect(calculateCurrentStreak(workouts)).toBe(3);
  });

  it('racha sigue viva si entrenó ayer pero no hoy', () => {
    const workouts = [
      workout(new Date(2026, 5, 9, 9, 0).toISOString()),
      workout(new Date(2026, 5, 8, 9, 0).toISOString()),
    ];
    expect(calculateCurrentStreak(workouts)).toBe(2);
  });

  it('racha rota con hueco de 2 días', () => {
    const workouts = [workout(new Date(2026, 5, 7, 9, 0).toISOString())];
    expect(calculateCurrentStreak(workouts)).toBe(0);
  });

  it('regresión timezone: entreno de anoche 23:30 local cuenta como ayer aunque en UTC sea otro día', () => {
    // Sistema a las 00:30 local del día 10
    vi.setSystemTime(new Date(2026, 5, 10, 0, 30));
    // Entreno ayer (día 9) a las 23:30 local. Con bucketing UTC (toISOString)
    // en zonas UTC+ este entreno saltaba al día 10 o, en UTC-, al día 8.
    const workouts = [workout(new Date(2026, 5, 9, 23, 30).toISOString())];
    expect(calculateCurrentStreak(workouts)).toBe(1);
  });

  it('lista vacía devuelve 0', () => {
    expect(calculateCurrentStreak([])).toBe(0);
  });
});

describe('calculateMaxStreak', () => {
  it('encuentra la racha más larga histórica', () => {
    const workouts = [
      workout(new Date(2026, 4, 1, 9, 0).toISOString()),
      workout(new Date(2026, 4, 2, 9, 0).toISOString()),
      workout(new Date(2026, 4, 3, 9, 0).toISOString()),
      workout(new Date(2026, 4, 10, 9, 0).toISOString()),
      workout(new Date(2026, 4, 11, 9, 0).toISOString()),
    ];
    expect(calculateMaxStreak(workouts)).toBe(3);
  });
});

describe('isWorkingSet', () => {
  it('excluye calentamientos', () => {
    expect(isWorkingSet({ is_warmup: true })).toBe(false);
    expect(isWorkingSet({ is_warmup: false })).toBe(true);
    expect(isWorkingSet({ is_warmup: null })).toBe(true);
    expect(isWorkingSet({})).toBe(true);
  });
});

describe('calculateWeeklyVolume', () => {
  // NOW es miércoles 10 junio 2026 → semana empieza lunes 8 junio 00:00 local
  const set = (startedAt: Date, weight: number, reps: number, isWarmup = false) => ({
    weight,
    reps,
    is_warmup: isWarmup,
    workout: { started_at: startedAt.toISOString() },
  });

  it('suma solo series efectivas de esta semana', () => {
    const sets = [
      set(new Date(2026, 5, 9, 10, 0), 100, 5), // martes: 500
      set(new Date(2026, 5, 8, 10, 0), 50, 10), // lunes: 500
    ];
    expect(calculateWeeklyVolume(sets)).toBe(1000);
  });

  it('excluye calentamientos', () => {
    const sets = [
      set(new Date(2026, 5, 9, 10, 0), 100, 5),
      set(new Date(2026, 5, 9, 10, 0), 200, 10, true), // warmup, fuera
    ];
    expect(calculateWeeklyVolume(sets)).toBe(500);
  });

  it('límite de semana: domingo 23:59 fuera, lunes 00:01 dentro (hora local)', () => {
    const sets = [
      set(new Date(2026, 5, 7, 23, 59), 100, 5), // domingo noche, fuera
      set(new Date(2026, 5, 8, 0, 1), 100, 5), // lunes 00:01, dentro
    ];
    expect(calculateWeeklyVolume(sets)).toBe(500);
  });
});

describe('calculateVolumeChangePercent', () => {
  it('previo 0 y actual >0 → 100%', () => {
    expect(calculateVolumeChangePercent(500, 0)).toBe(100);
  });

  it('previo 0 y actual 0 → 0%', () => {
    expect(calculateVolumeChangePercent(0, 0)).toBe(0);
  });

  it('cálculo normal redondeado', () => {
    expect(calculateVolumeChangePercent(1100, 1000)).toBe(10);
    expect(calculateVolumeChangePercent(900, 1000)).toBe(-10);
  });
});

describe('calculateDailyVolumeThisWeek', () => {
  // NOW = miércoles 10 junio 2026 → semana empieza lunes 8 junio 00:00 local
  const set = (startedAt: Date, weight: number, reps: number, isWarmup = false) => ({
    weight,
    reps,
    is_warmup: isWarmup,
    workout: { started_at: startedAt.toISOString() },
  });

  it('devuelve 7 posiciones (L-D) con volumen por día', () => {
    const sets = [
      set(new Date(2026, 5, 8, 10, 0), 100, 5), // lunes: 500
      set(new Date(2026, 5, 9, 10, 0), 50, 10), // martes: 500
      set(new Date(2026, 5, 10, 10, 0), 80, 8), // miércoles: 640
    ];
    const days = calculateDailyVolumeThisWeek(sets);
    expect(days).toHaveLength(7);
    expect(days[0]).toBe(500); // lunes
    expect(days[1]).toBe(500); // martes
    expect(days[2]).toBe(640); // miércoles
    expect(days[3]).toBe(0); // jueves
    expect(days[4]).toBe(0); // viernes
    expect(days[5]).toBe(0); // sábado
    expect(days[6]).toBe(0); // domingo
  });

  it('excluye calentamientos', () => {
    const sets = [
      set(new Date(2026, 5, 9, 10, 0), 100, 5),
      set(new Date(2026, 5, 9, 10, 0), 200, 10, true),
    ];
    const days = calculateDailyVolumeThisWeek(sets);
    expect(days[1]).toBe(500);
  });

  it('fuera de la semana actual devuelve 0', () => {
    const sets = [
      set(new Date(2026, 5, 1, 10, 0), 100, 5), // semana anterior
    ];
    const days = calculateDailyVolumeThisWeek(sets);
    expect(days.every((d) => d === 0)).toBe(true);
  });
});

describe('calculatePreviousWeekVolume', () => {
  // NOW = miércoles 10 junio 2026 → esta semana lunes 8 - domingo 14
  // semana anterior: lunes 1 - domingo 7
  const set = (startedAt: Date, weight: number, reps: number, isWarmup = false) => ({
    weight,
    reps,
    is_warmup: isWarmup,
    workout: { started_at: startedAt.toISOString() },
  });

  it('suma solo series efectivas de la semana anterior', () => {
    const sets = [
      set(new Date(2026, 5, 2, 10, 0), 100, 5), // martes semana anterior: 500
      set(new Date(2026, 5, 8, 10, 0), 50, 10), // lunes esta semana: fuera
    ];
    expect(calculatePreviousWeekVolume(sets)).toBe(500);
  });

  it('excluye calentamientos', () => {
    const sets = [
      set(new Date(2026, 5, 2, 10, 0), 100, 5),
      set(new Date(2026, 5, 2, 10, 0), 200, 10, true),
    ];
    expect(calculatePreviousWeekVolume(sets)).toBe(500);
  });
});

describe('calculateSessionCountLast30Days', () => {
  const NOW = new Date(2026, 5, 10, 12, 0, 0);

  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(NOW);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  const workout = (startedAt: string): WorkoutWithSets =>
    ({ started_at: startedAt }) as WorkoutWithSets;

  it('cuenta entrenos en los últimos 30 días', () => {
    const workouts = [
      workout(new Date(2026, 5, 9, 9, 0).toISOString()), // ayer
      workout(new Date(2026, 5, 1, 9, 0).toISOString()), // hace 9 días
      workout(new Date(2026, 4, 20, 9, 0).toISOString()), // hace 21 días
    ];
    expect(calculateSessionCountLast30Days(workouts)).toBe(3);
  });

  it('excluye entrenos más antiguos de 30 días', () => {
    const workouts = [
      workout(new Date(2026, 4, 10, 9, 0).toISOString()), // hace 31 días
    ];
    expect(calculateSessionCountLast30Days(workouts)).toBe(0);
  });
});

describe('calculateAverageSessionDuration', () => {
  const workout = (startedAt: string, endedAt: string | null): WorkoutWithSets =>
    ({ started_at: startedAt, ended_at: endedAt }) as WorkoutWithSets;

  it('calcula duración media en minutos redondeada', () => {
    const workouts = [
      workout(
        new Date(2026, 5, 10, 9, 0).toISOString(),
        new Date(2026, 5, 10, 10, 0).toISOString(),
      ), // 60 min
      workout(new Date(2026, 5, 9, 9, 0).toISOString(), new Date(2026, 5, 9, 9, 45).toISOString()), // 45 min
    ];
    expect(calculateAverageSessionDuration(workouts)).toBe(53); // (60+45)/2 = 52.5 → 53
  });

  it('ignora entrenos sin ended_at', () => {
    const workouts = [
      workout(
        new Date(2026, 5, 10, 9, 0).toISOString(),
        new Date(2026, 5, 10, 10, 0).toISOString(),
      ),
      workout(new Date(2026, 5, 9, 9, 0).toISOString(), null),
    ];
    expect(calculateAverageSessionDuration(workouts)).toBe(60);
  });

  it('lista vacía devuelve 0', () => {
    expect(calculateAverageSessionDuration([])).toBe(0);
  });
});

describe('calculateAllTimePRsCount', () => {
  it('cuenta PRs únicos por exercise_id', () => {
    const prs = [
      { exercise_id: 'ex1' },
      { exercise_id: 'ex2' },
      { exercise_id: 'ex1' }, // mismo ejercicio, distinto rep_band
    ];
    expect(calculateAllTimePRsCount(prs)).toBe(3);
  });

  it('array vacío o null devuelve 0', () => {
    expect(calculateAllTimePRsCount([])).toBe(0);
    expect(calculateAllTimePRsCount(null as unknown as { exercise_id: string }[])).toBe(0);
  });
});

describe('formatDuration', () => {
  it('formatea segundos < 60 como "X s"', () => {
    expect(formatDuration(45)).toBe('45 s');
    expect(formatDuration(0)).toBe('0 s');
    expect(formatDuration(-5)).toBe('0 s');
  });

  it('formatea minutos:segundos para >= 60', () => {
    expect(formatDuration(60)).toBe('1:00');
    expect(formatDuration(90)).toBe('1:30');
    expect(formatDuration(3661)).toBe('61:01');
  });

  it('redondea segundos decimales', () => {
    expect(formatDuration(90.7)).toBe('1:31');
  });
});
