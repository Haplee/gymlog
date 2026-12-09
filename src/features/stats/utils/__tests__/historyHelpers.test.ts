import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { groupSetsByExercise, repsRange, buildTemplateFromWorkouts } from '../historyHelpers';
import type { WorkoutSetWithDetails, WorkoutWithSets } from '@shared/lib/types';

describe('repsRange', () => {
  it('devuelve string vacío si array vacío', () => {
    expect(repsRange([])).toBe('');
  });

  it('devuelve un solo número si todos iguales', () => {
    expect(repsRange([10, 10, 10])).toBe('10');
  });

  it('devuelve rango min-max si hay variación', () => {
    expect(repsRange([8, 10, 12])).toBe('8-12');
    expect(repsRange([5, 5, 8])).toBe('5-8');
  });
});

/** Serie mínima: solo lo que mira el agrupador. */
function serie(name: string, reps: number, weight: number): WorkoutSetWithDetails {
  return {
    exercise: { name },
    reps,
    weight,
  } as unknown as WorkoutSetWithDetails;
}

describe('groupSetsByExercise', () => {
  it('devuelve una entrada por ejercicio, no una por serie', () => {
    const out = groupSetsByExercise([
      serie('Hip thrust', 8, 115),
      serie('Hip thrust', 9, 115),
      serie('Hip thrust', 10, 115),
    ]);
    expect(out).toEqual([
      {
        name: 'Hip thrust',
        setCount: 3,
        reps: '8-10',
        weight: '115',
        timedSetCount: 0,
        duration: '',
      },
    ]);
  });

  it('conserva el orden de aparición y separa ejercicios distintos', () => {
    const out = groupSetsByExercise([
      serie('Prensa', 8, 165),
      serie('Extensiones', 10, 67.5),
      serie('Prensa', 8, 165),
    ]);
    expect(out.map((e) => e.name)).toEqual(['Prensa', 'Extensiones']);
    expect(out[0].setCount).toBe(2);
  });

  it('da rango también en el peso cuando la carga sube entre series', () => {
    const out = groupSetsByExercise([
      serie('Sentadilla', 5, 100),
      serie('Sentadilla', 5, 110),
      serie('Sentadilla', 3, 120),
    ]);
    expect(out[0]).toEqual({
      name: 'Sentadilla',
      setCount: 3,
      reps: '3-5',
      weight: '100-120',
      timedSetCount: 0,
      duration: '',
    });
  });

  it('ignora series sin nombre de ejercicio en vez de inventar una fila', () => {
    const huerfana = { reps: 8, weight: 50 } as unknown as WorkoutSetWithDetails;
    expect(groupSetsByExercise([huerfana])).toEqual([]);
  });

  it('sin series devuelve lista vacía', () => {
    expect(groupSetsByExercise([])).toEqual([]);
  });
});

describe('groupSetsByExercise — series por tiempo', () => {
  /** Una plancha tal y como sale de la BD: sin repeticiones y con duración. */
  function plancha(name: string, segundos: number, weight = 0) {
    return {
      id: crypto.randomUUID(),
      exercise: { name },
      reps: null,
      duration_seconds: segundos,
      weight,
    } as unknown as WorkoutSetWithDetails;
  }

  it('resume una plancha en segundos, no en repeticiones', () => {
    const out = groupSetsByExercise([plancha('Plancha', 45), plancha('Plancha', 60)]);

    expect(out).toHaveLength(1);
    expect(out[0].timedSetCount).toBe(2);
    expect(out[0].duration).toBe('45-60 s');
    // Lo importante: no se cuela en el recuento de series de repeticiones.
    expect(out[0].setCount).toBe(0);
    expect(out[0].reps).toBe('');
  });

  it('todas iguales se resumen sin rango', () => {
    const out = groupSetsByExercise([plancha('Plancha', 45), plancha('Plancha', 45)]);
    expect(out[0].duration).toBe('45 s');
  });

  it('un ejercicio con las dos formas las mantiene separadas', () => {
    // «8-45» sería el resultado de meterlas en el mismo rango, y no significa
    // nada: ni 8 segundos ni 45 repeticiones.
    const out = groupSetsByExercise([serie('Flexiones', 8, 0), plancha('Flexiones', 45)]);

    expect(out[0].reps).toBe('8');
    expect(out[0].setCount).toBe(1);
    expect(out[0].duration).toBe('45 s');
    expect(out[0].timedSetCount).toBe(1);
  });

  it('el lastre de una plancha cuenta como peso; el cero de una sin lastre no', () => {
    const out = groupSetsByExercise([plancha('Plancha', 45, 20), plancha('Plancha', 45, 0)]);
    expect(out[0].weight).toBe('20');
  });

  it('una serie que no mide nada se descarta en vez de salir como «0 reps»', () => {
    const rota = {
      id: 'x',
      exercise: { name: 'Rara' },
      reps: null,
      duration_seconds: null,
      weight: 50,
    } as unknown as WorkoutSetWithDetails;

    expect(groupSetsByExercise([rota])).toEqual([]);
  });
});

describe('buildTemplateFromWorkouts', () => {
  const NOW = new Date(2026, 5, 10, 12, 0, 0); // miércoles

  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(NOW);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  const workout = (
    startedAt: string,
    sets: { name: string; reps: number; is_warmup?: boolean }[],
  ): WorkoutWithSets =>
    ({
      started_at: startedAt,
      sets: sets.map((s) => ({
        exercise: { name: s.name },
        reps: s.reps,
        is_warmup: s.is_warmup ?? false,
      })),
    }) as WorkoutWithSets;

  it('crea rutina custom con ejercicios del día actual', () => {
    const dayWorkouts = [
      workout(new Date(2026, 5, 10, 9, 0).toISOString(), [
        { name: 'Press banca', reps: 8 },
        { name: 'Press banca', reps: 8 },
        { name: 'Sentadilla', reps: 5 },
      ]),
    ];

    const routine = buildTemplateFromWorkouts(dayWorkouts, 'Mi rutina del día');

    expect(routine.name).toBe('Mi rutina del día');
    expect(routine.isCustom).toBe(true);
    expect(routine.days.wednesday.exercises).toHaveLength(2);
    expect(routine.days.wednesday.exercises.map((e) => e.name)).toEqual([
      'Press banca',
      'Sentadilla',
    ]);
    expect(routine.days.wednesday.exercises.find((e) => e.name === 'Press banca')?.sets).toBe(2);
    expect(routine.days.wednesday.exercises.find((e) => e.name === 'Press banca')?.reps).toBe('8');
    expect(routine.days.wednesday.exercises.find((e) => e.name === 'Sentadilla')?.reps).toBe('5');
  });

  it('el caller debe filtrar por día: la función agrupa TODO lo que recibe', () => {
    // La función NO filtra por día; el caller pasa solo los workouts del día deseado.
    // Aquí probamos que agrupa correctamente lo que le pasamos.
    const dayWorkouts = [
      workout(new Date(2026, 5, 10, 9, 0).toISOString(), [{ name: 'Press banca', reps: 8 }]),
      workout(new Date(2026, 5, 9, 9, 0).toISOString(), [{ name: 'Sentadilla', reps: 5 }]),
    ];

    const routine = buildTemplateFromWorkouts(dayWorkouts, 'Test');

    // Agrupa ambos porque se lo pasamos; el caller debe filtrar.
    expect(routine.days.wednesday.exercises).toHaveLength(2);
  });

  it('isRepSet solo filtra por reps > 0; los calentamientos se filtran en la UI, no aquí', () => {
    const dayWorkouts = [
      workout(new Date(2026, 5, 10, 9, 0).toISOString(), [
        { name: 'Press banca', reps: 8, is_warmup: false },
        { name: 'Press banca', reps: 10, is_warmup: true }, // isRepSet ve reps=10 > 0 → true
      ]),
    ];

    const routine = buildTemplateFromWorkouts(dayWorkouts, 'Test');

    // isRepSet solo mira reps > 0, no is_warmup. El filtrado de warmup es responsabilidad del caller.
    expect(routine.days.wednesday.exercises[0].sets).toBe(2);
  });

  it('lista vacía devuelve rutina con día actual vacío', () => {
    const routine = buildTemplateFromWorkouts([], 'Vacía');
    expect(routine.days.wednesday.exercises).toEqual([]);
  });

  it('id único basado en timestamp', async () => {
    // Usamos timestamps reales para que Date.now() sea distinto
    vi.useRealTimers();
    const routine1 = buildTemplateFromWorkouts([], 'A');
    // Pequeña pausa para que Date.now() cambie
    await new Promise((r) => setTimeout(r, 5));
    const routine2 = buildTemplateFromWorkouts([], 'B');
    vi.useFakeTimers();
    vi.setSystemTime(NOW);
    expect(routine1.id).not.toBe(routine2.id);
  });
});
