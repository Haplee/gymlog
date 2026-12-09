// @vitest-environment jsdom
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import type * as WorkoutOutbox from '../workoutOutbox';

type WorkoutOutboxModule = typeof WorkoutOutbox;

const { rpcMock, enqueueMock, resolveMock } = vi.hoisted(() => ({
  rpcMock: vi.fn(),
  enqueueMock: vi.fn().mockResolvedValue(undefined),
  resolveMock: vi.fn(),
}));

vi.mock('../supabase', () => ({ supabase: { rpc: rpcMock } }));
vi.mock('../resolveOrCreateExercise', () => ({ resolveOrCreateExercise: resolveMock }));
vi.mock('../workoutOutbox', async () => {
  // `isNetworkError` es la heurística real: mockearla escondería justo lo que
  // decide si un fallo se encola o se reporta.
  const real = await vi.importActual<WorkoutOutboxModule>('../workoutOutbox');
  return { ...real, enqueueWorkout: enqueueMock };
});
vi.mock('@shared/lib/rpcSets', async () => {
  const actual = await vi.importActual('@shared/lib/rpcSets');
  const isUuidMock = vi.fn((value: unknown) => {
    const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
    return typeof value === 'string' && UUID.test(value.trim());
  });
  return { ...actual, isUuid: isUuidMock };
});

import { saveWorkoutOrQueue } from '../saveWorkout';

const INPUT = {
  clientId: 'cli-1',
  userId: 'u1',
  exerciseId: 'ex-1',
  customExerciseName: '',
  customMuscleGroup: 'Pierna',
  startedAt: '2026-08-14T10:00:00.000Z',
  finishedAt: '2026-08-14T11:00:00.000Z',
  sets: [
    { set_num: 1, reps: 5, weight: 120, is_warmup: false, notes: '', rpe: '', set_type: 'normal' },
  ],
};

describe('saveWorkoutOrQueue', () => {
  beforeEach(() => {
    rpcMock.mockReset();
    enqueueMock.mockClear();
    resolveMock.mockReset();
    vi.stubGlobal('navigator', { onLine: true });
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('guarda y manda la clave de idempotencia', async () => {
    rpcMock.mockResolvedValue({ error: null });

    await expect(saveWorkoutOrQueue(INPUT)).resolves.toEqual({ status: 'saved' });
    expect(rpcMock).toHaveBeenCalledWith(
      'save_workout_with_sets',
      expect.objectContaining({ p_client_id: 'cli-1', p_exercise_id: 'ex-1' }),
    );
    expect(enqueueMock).not.toHaveBeenCalled();
  });

  // Avería real: el servidor castea `rpe` a numeric al calcular la huella de
  // idempotencia y `''::numeric` aborta el guardado entero. El RPC no puede
  // recibir el campo vacío.
  it('no manda campos numéricos vacíos al RPC', async () => {
    rpcMock.mockResolvedValue({ error: null });

    await saveWorkoutOrQueue(INPUT);

    const { p_sets } = rpcMock.mock.calls[0][1] as { p_sets: Record<string, unknown>[] };
    expect(p_sets[0]).toEqual({
      set_num: 1,
      reps: 5,
      weight: 120,
      is_warmup: false,
      notes: '',
      set_type: 'normal',
    });
    expect('rpe' in p_sets[0]).toBe(false);
  });

  // Antes se sustituía por «Error guardando» y el motivo real se perdía: la
  // pantalla no podía contar nada útil ni quedaba rastro del código.
  it('conserva el mensaje y el código del rechazo del servidor', async () => {
    rpcMock.mockResolvedValue({
      error: { code: '22P02', message: 'invalid input syntax for type numeric' },
    });

    const outcome = await saveWorkoutOrQueue(INPUT);

    expect(outcome.status).toBe('error');
    if (outcome.status !== 'error') throw new Error('se esperaba un fallo');
    expect(outcome.error.message).toBe('invalid input syntax for type numeric');
    expect((outcome.error as Error & { code?: string }).code).toBe('22P02');
    expect(enqueueMock).not.toHaveBeenCalled();
  });

  it('sin conexión encola sin gastar el intento', async () => {
    vi.stubGlobal('navigator', { onLine: false });

    await expect(saveWorkoutOrQueue(INPUT)).resolves.toEqual({ status: 'queued' });
    expect(rpcMock).not.toHaveBeenCalled();
    expect(enqueueMock).toHaveBeenCalledWith(expect.objectContaining({ id: 'cli-1' }));
  });

  it('un fallo de red encola en vez de perder el entreno', async () => {
    rpcMock.mockRejectedValue(new Error('Failed to fetch'));

    await expect(saveWorkoutOrQueue(INPUT)).resolves.toEqual({ status: 'queued' });
    // Misma clave que el intento fallido: el reenvío no puede duplicar.
    expect(enqueueMock).toHaveBeenCalledWith(expect.objectContaining({ id: 'cli-1' }));
  });

  it('un error del servidor se reporta y NO se encola', async () => {
    // Con código SQLSTATE la petición llegó: reintentar no arreglaría nada y
    // encolar dejaría una entrada que va a fallar para siempre.
    rpcMock.mockResolvedValue({ error: { code: '23514', message: 'violates check constraint' } });

    const outcome = await saveWorkoutOrQueue(INPUT);

    expect(outcome.status).toBe('error');
    expect(enqueueMock).not.toHaveBeenCalled();
  });

  it('un conflicto de idempotencia no se reintenta ni se encola', async () => {
    rpcMock.mockResolvedValue({ error: new Error('idempotency_conflict') });

    const outcome = await saveWorkoutOrQueue(INPUT);

    expect(outcome).toEqual({
      status: 'error',
      error: new Error('workout.errors.idempotency_conflict'),
    });
    // Es un rechazo definitivo: reintentarlo daría el mismo resultado.
    expect(rpcMock).toHaveBeenCalledTimes(1);
    expect(enqueueMock).not.toHaveBeenCalled();
  });

  it('un fallo de red transitorio se reintenta con la misma clave', async () => {
    rpcMock
      .mockRejectedValueOnce(new TypeError('Failed to fetch'))
      .mockRejectedValueOnce(new TypeError('Failed to fetch'))
      .mockResolvedValue({ error: null });

    await expect(saveWorkoutOrQueue(INPUT)).resolves.toEqual({ status: 'saved' });

    expect(rpcMock).toHaveBeenCalledTimes(3);
    const claves = rpcMock.mock.calls.map((c) => c[1].p_client_id);
    expect(new Set(claves)).toEqual(new Set(['cli-1']));
    expect(enqueueMock).not.toHaveBeenCalled();
  });

  it('resuelve el ejercicio por nombre cuando no viene id', async () => {
    resolveMock.mockResolvedValue('ex-creado');
    rpcMock.mockResolvedValue({ error: null });

    await saveWorkoutOrQueue({ ...INPUT, exerciseId: null, customExerciseName: 'Curl nórdico' });

    expect(resolveMock).toHaveBeenCalledWith('u1', 'Curl nórdico', 'Pierna');
    expect(rpcMock).toHaveBeenCalledWith(
      'save_workout_with_sets',
      expect.objectContaining({ p_exercise_id: 'ex-creado' }),
    );
  });

  // Si la cola local no se puede escribir (IndexedDB bloqueado, cuota llena),
  // `saveWorkoutOrQueue` no puede lanzar: su contrato es devolver qué pasó, y
  // los stores dan por hecho que nunca rechaza. Cuando rechazaba, el guardado
  // quedaba con `saving: true` y un error sin dueño.
  it('si encolar falla sin conexión, devuelve error en vez de lanzar', async () => {
    vi.stubGlobal('navigator', { onLine: false });
    enqueueMock.mockRejectedValueOnce(new Error('QuotaExceededError'));

    const outcome = await saveWorkoutOrQueue(INPUT);

    expect(outcome).toEqual({
      status: 'error',
      error: new Error('workout.errors.queue_failed'),
    });
  });

  it('si encolar falla tras un fallo de red, devuelve error en vez de lanzar', async () => {
    rpcMock.mockRejectedValue(new Error('Failed to fetch'));
    enqueueMock.mockRejectedValueOnce(new Error('QuotaExceededError'));

    const outcome = await saveWorkoutOrQueue(INPUT);

    // No se guardó y tampoco quedó en la cola: es un fallo real que la pantalla
    // tiene que poder contar.
    expect(outcome).toEqual({
      status: 'error',
      error: new Error('workout.errors.queue_failed'),
    });
  });

  it('sin ejercicio ni nombre resoluble devuelve error', async () => {
    const outcome = await saveWorkoutOrQueue({
      ...INPUT,
      exerciseId: null,
      customExerciseName: '   ',
    });

    expect(outcome).toEqual({ status: 'error', error: new Error('Selecciona un ejercicio') });
    expect(rpcMock).not.toHaveBeenCalled();
  });

  it('ejercicio nulo con sets que tienen exercise_id UUID distintos -> p_exercise_id: null aceptado', async () => {
    const UUID_A: string = '123e4567-e89b-42d3-a456-426614174000';
    const UUID_B: string = '123e4567-e89b-42d3-a456-426614174001';
    rpcMock.mockResolvedValue({ error: null });

    const sets: WorkoutOutbox.OutboxSet[] = [
      {
        set_num: 1,
        reps: 5,
        weight: 100,
        is_warmup: false,
        notes: '',
        rpe: '',
        set_type: 'normal',
        exercise_id: UUID_A,
      },
      {
        set_num: 2,
        reps: 8,
        weight: 60,
        is_warmup: false,
        notes: '',
        rpe: '',
        set_type: 'normal',
        exercise_id: UUID_B,
      },
    ];

    await expect(saveWorkoutOrQueue({ ...INPUT, exerciseId: null, sets })).resolves.toEqual({
      status: 'saved',
    });

    const { p_exercise_id, p_sets } = rpcMock.mock.calls[0][1] as {
      p_exercise_id: unknown;
      p_sets: Record<string, unknown>[];
    };
    // p_exercise_id debe ser null al ser multi-ejercicio con UUIDs en todas las series
    expect(p_exercise_id).toBeNull();
    // La RPC transforma el ejercicio_id UUID al canónico
    expect(p_sets[0]).toEqual(expect.objectContaining({ exercise_id: UUID_A }));
    expect(p_sets[1]).toEqual(expect.objectContaining({ exercise_id: UUID_B }));
  });
});
