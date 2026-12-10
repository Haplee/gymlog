import { describe, it, expect, vi, beforeEach } from 'vitest';
import { parseRemoteWorkouts } from '../schemas';

// El validador avisa por consola de lo que descarta; se silencia para no
// ensuciar la salida del runner con avisos esperados.
beforeEach(() => {
  vi.spyOn(console, 'warn').mockImplementation(() => {});
});

/** Fila tal y como la sirve `get_workouts_with_sets` (to_jsonb + sets anidados). */
function remoteWorkout(overrides: Record<string, unknown> = {}) {
  return {
    id: 'w1',
    user_id: 'u1',
    started_at: '2026-08-14T10:00:00.000Z',
    finished_at: '2026-08-14T11:00:00.000Z',
    client_id: null,
    name: null,
    notes: null,
    status: null,
    rating: null,
    duration_seconds: 3600,
    total_volume_kg: null,
    sets: [remoteSet()],
    ...overrides,
  };
}

function remoteSet(overrides: Record<string, unknown> = {}) {
  return {
    id: 's1',
    reps: 5,
    weight: 120,
    set_num: 1,
    exercise_id: 'e1',
    workout_id: 'w1',
    created_at: '2026-08-14T10:05:00.000Z',
    notes: null,
    is_warmup: false,
    rpe: null,
    rir: null,
    exercise: { name: 'Sentadilla', muscle_group: 'Pierna' },
    workout: { started_at: '2026-08-14T10:00:00.000Z' },
    ...overrides,
  };
}

/**
 * Fila plana tal y como la sirve `get_workouts_with_sets` desde
 * 20261210120000_bilbo_method: una fila por serie, con los datos del entreno
 * repetidos y nombres distintos a los de `workout_sets`.
 */
function flatRow(overrides: Record<string, unknown> = {}) {
  return {
    workout_id: 'w1',
    exercise_id: 'e1',
    exercise_name: 'Sentadilla',
    muscle_group: 'Pierna',
    started_at: '2026-08-14T10:00:00.000Z',
    finished_at: '2026-08-14T11:00:00.000Z',
    notes: null,
    rating: null,
    set_id: 's1',
    set_num: 1,
    reps: 5,
    weight: 120,
    is_warmup: false,
    set_notes: null,
    rpe: null,
    rir: null,
    set_type: 'normal',
    block_type: 'strength',
    block_index: 0,
    round_index: 0,
    target_duration_seconds: null,
    target_distance_meters: null,
    rest_after_seconds: null,
    station_order: null,
    rpe_smallint: null,
    duration_seconds: null,
    ...overrides,
  };
}

describe('parseRemoteWorkouts', () => {
  it('mapea finished_at a ended_at, que es como lo llama la app', () => {
    const [w] = parseRemoteWorkouts([remoteWorkout()]);

    expect(w.ended_at).toBe('2026-08-14T11:00:00.000Z');
    expect(w.started_at).toBe('2026-08-14T10:00:00.000Z');
    expect(w.sets).toHaveLength(1);
    expect(w.sets[0].exercise.name).toBe('Sentadilla');
  });

  it('acepta una serie sin ejercicio: el join es LEFT y el borrado deja huecos', () => {
    const [w] = parseRemoteWorkouts([
      remoteWorkout({ sets: [remoteSet({ exercise: { name: null, muscle_group: null } })] }),
    ]);

    // No se pierde la serie: solo se queda sin nombre, que aguas abajo cae en
    // el «Desconocido» de siempre.
    expect(w.sets).toHaveLength(1);
    expect(w.sets[0].exercise.name).toBe('');
    expect(w.sets[0].weight).toBe(120);
  });

  it('descarta la serie corrupta pero conserva el resto del entreno', () => {
    const [w] = parseRemoteWorkouts([
      remoteWorkout({
        sets: [remoteSet({ id: 'ok' }), remoteSet({ id: 'mala', reps: 'muchas' })],
      }),
    ]);

    expect(w.sets).toHaveLength(1);
    expect(w.sets[0].id).toBe('ok');
  });

  it('descarta el entreno sin id y deja pasar los demás', () => {
    const workouts = parseRemoteWorkouts([
      remoteWorkout({ id: undefined }),
      remoteWorkout({ id: 'w2' }),
    ]);

    expect(workouts).toHaveLength(1);
    expect(workouts[0].id).toBe('w2');
  });

  it('deja pasar columnas que el esquema no conoce', () => {
    const [w] = parseRemoteWorkouts([remoteWorkout({ columna_futura: 42 })]);

    // Añadir una columna a `workouts` no puede invalidar la fila entera.
    expect((w as unknown as { columna_futura: number }).columna_futura).toBe(42);
  });

  it('una respuesta con forma inesperada deja la pantalla vacía, no la rompe', () => {
    expect(parseRemoteWorkouts(null)).toEqual([]);
    expect(parseRemoteWorkouts({ inesperado: true })).toEqual([]);
    expect(parseRemoteWorkouts('texto')).toEqual([]);
  });

  it('un entreno sin series es válido: se registra la sesión aunque esté vacía', () => {
    const [w] = parseRemoteWorkouts([remoteWorkout({ sets: null })]);
    expect(w.sets).toEqual([]);
  });
});

describe('series por tiempo', () => {
  it('una serie sin repeticiones sobrevive a la validación', () => {
    // Antes de relajar el esquema, `reps: z.number()` descartaba la serie entera
    // en silencio: la plancha desaparecía del historial sin un solo error.
    const [w] = parseRemoteWorkouts([
      remoteWorkout({
        sets: [remoteSet({ reps: null, duration_seconds: 45, weight: 0 })],
      }),
    ]);
    expect(w.sets).toHaveLength(1);
    expect(w.sets[0].reps).toBeNull();
  });

  it('conserva la duración', () => {
    const [w] = parseRemoteWorkouts([
      remoteWorkout({ sets: [remoteSet({ reps: null, duration_seconds: 90, weight: 20 })] }),
    ]);
    expect((w.sets[0] as { duration_seconds?: number | null }).duration_seconds).toBe(90);
  });

  it('una serie de repeticiones se sigue leyendo igual', () => {
    const [w] = parseRemoteWorkouts([remoteWorkout()]);
    expect(w.sets[0].reps).toBe(5);
    expect(w.sets[0].weight).toBe(120);
  });

  it('un entreno que mezcla los dos tipos conserva las dos series', () => {
    const [w] = parseRemoteWorkouts([
      remoteWorkout({
        sets: [remoteSet(), remoteSet({ id: 's2', reps: null, duration_seconds: 60, weight: 0 })],
      }),
    ]);
    expect(w.sets).toHaveLength(2);
  });
});

describe('respuesta plana de get_workouts_with_sets (Bilbo)', () => {
  it('agrupa las filas por workout_id y reconstruye las series', () => {
    const [w] = parseRemoteWorkouts([
      flatRow(),
      flatRow({ set_id: 's2', set_num: 2, reps: 3, weight: 130 }),
    ]);

    expect(w.id).toBe('w1');
    expect(w.ended_at).toBe('2026-08-14T11:00:00.000Z');
    expect(w.duration_seconds).toBe(3600);
    expect(w.sets).toHaveLength(2);
    expect(w.sets.map((s) => s.id)).toEqual(['s1', 's2']);
    expect(w.sets[0].exercise.name).toBe('Sentadilla');
    expect(w.sets[0].exercise.muscle_group).toBe('Pierna');
  });

  it('mantiene varios entrenos separados y en el orden de la RPC', () => {
    const workouts = parseRemoteWorkouts([
      flatRow({ workout_id: 'w2', set_id: 's3', started_at: '2026-08-15T10:00:00.000Z' }),
      flatRow(),
      flatRow({ set_id: 's2', set_num: 2 }),
    ]);

    expect(workouts.map((w) => w.id)).toEqual(['w2', 'w1']);
    expect(workouts[1].sets).toHaveLength(2);
  });

  it('una serie plana por tiempo sobrevive (reps nulas)', () => {
    const [w] = parseRemoteWorkouts([
      flatRow({ reps: null, duration_seconds: 45, weight: 0, set_type: 'normal' }),
    ]);

    expect(w.sets).toHaveLength(1);
    expect(w.sets[0].reps).toBeNull();
    expect(w.sets[0].duration_seconds).toBe(45);
  });

  it('descarta la fila corrupta sin perder el resto del entreno', () => {
    const [w] = parseRemoteWorkouts([
      flatRow(),
      flatRow({ set_id: 'mala', reps: 'muchas' }),
      flatRow({ set_id: 's3', set_num: 3 }),
    ]);

    expect(w.sets.map((s) => s.id)).toEqual(['s1', 's3']);
  });

  it('marca el entreno como híbrido cuando alguna serie lo es', () => {
    const [w] = parseRemoteWorkouts([
      flatRow({ block_type: 'amrap', set_type: 'amrap' }),
      flatRow({ set_id: 's2', set_num: 2 }),
    ]);

    expect(w.has_hybrid_blocks).toBe(true);
    expect(w.session_type).toBe('hybrid');
  });

  it('sigue aceptando el formato anidado antiguo', () => {
    const [w] = parseRemoteWorkouts([remoteWorkout()]);

    expect(w.sets).toHaveLength(1);
    expect(w.sets[0].id).toBe('s1');
  });
});
