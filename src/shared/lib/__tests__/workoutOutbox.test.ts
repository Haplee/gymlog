// @vitest-environment jsdom
import 'fake-indexeddb/auto'; // instala IDBRequest, IDBKeyRange, etc. como globales
import { describe, it, expect, afterEach, beforeEach, vi } from 'vitest';
import { IDBFactory } from 'fake-indexeddb';
import { isNetworkError, type OutboxWorkout } from '../workoutOutbox';

/**
 * Cuenta de pruebas. La cola está acotada a una cuenta: todas las entradas
 * del fixture y todas las llamadas al flush llevan este `userId`.
 */
const TEST_USER_ID = 'test-user-123';

// Mock de supabase controlable por test (hoisted para que vi.mock lo vea).
const { rpcMock, fromMock, resolveExerciseMock } = vi.hoisted(() => ({
  rpcMock: vi.fn(),
  fromMock: vi.fn(),
  resolveExerciseMock:
    vi.fn<(userId: string, name: string, muscleGroup: string) => Promise<string>>(),
}));

vi.mock('../supabase', () => ({
  supabase: { rpc: rpcMock, from: fromMock },
}));

vi.mock('../resolveOrCreateExercise', () => ({
  resolveOrCreateExercise: resolveExerciseMock,
}));

describe('isNetworkError', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('true cuando navigator está offline', () => {
    vi.stubGlobal('navigator', { onLine: false });
    expect(isNetworkError(new Error('cualquier cosa'))).toBe(true);
  });

  it('detecta mensajes típicos de red estando online', () => {
    vi.stubGlobal('navigator', { onLine: true });
    expect(isNetworkError(new Error('Failed to fetch'))).toBe(true);
    expect(isNetworkError(new Error('NetworkError when attempting'))).toBe(true);
    expect(isNetworkError(new Error('request timeout'))).toBe(true);
  });

  it('false para errores no de red estando online', () => {
    vi.stubGlobal('navigator', { onLine: true });
    expect(isNetworkError(new Error('violates check constraint'))).toBe(false);
    expect(isNetworkError(new Error('unauthorized'))).toBe(false);
    expect(isNetworkError(null)).toBe(false);
  });

  it('false para errores con código SQLSTATE/PGRST aunque el mensaje mencione fetch', () => {
    vi.stubGlobal('navigator', { onLine: true });
    // Respuesta real del servidor: la petición llegó, no es un fallo de red.
    expect(isNetworkError({ code: '23505', message: 'failed to fetch unique row' })).toBe(false);
    expect(isNetworkError({ code: 'PGRST116', message: 'network of results' })).toBe(false);
    // Sin código de servidor (códigos de socket Node, etc.), la heurística
    // por mensaje sigue aplicando.
    expect(isNetworkError(Object.assign(new Error('fetch failed'), { code: 'ECONNREFUSED' }))).toBe(
      true,
    );
  });

  it('no trata como offline un navigator que no expone onLine', () => {
    // En Node, `navigator` existe pero no tiene `onLine`. Leerlo como «sin
    // conexión» convertiría cualquier fallo en una entrada de la cola offline.
    vi.stubGlobal('navigator', {});
    expect(isNetworkError(new Error('violates check constraint'))).toBe(false);
    expect(isNetworkError(new Error('Failed to fetch'))).toBe(true);
  });
});

// Helpers de los tests de persistencia: importan el módulo "fresco" para que su
// dbPromise perezoso se reabra contra el IndexedDB en memoria recién creado.
function makeEntry(overrides: Partial<OutboxWorkout> = {}): OutboxWorkout {
  return {
    id: crypto.randomUUID(),
    userId: TEST_USER_ID,
    exerciseId: 'ex-1',
    customExerciseName: '',
    customMuscleGroup: '',
    startedAt: '2026-06-20T10:00:00.000Z',
    finishedAt: '2026-06-20T10:30:00.000Z',
    sets: [
      {
        set_num: 1,
        reps: 5,
        weight: 100,
        is_warmup: false,
        notes: '',
        rpe: '',
        set_type: 'normal',
      },
    ],
    createdAt: '2026-06-20T10:30:00.000Z',
    ...overrides,
  };
}

async function loadOutbox() {
  return import('../workoutOutbox');
}

describe('workoutOutbox — persistencia y flush', () => {
  beforeEach(() => {
    // IndexedDB en memoria nuevo por test => store vacío y aislado.
    vi.stubGlobal('indexedDB', new IDBFactory());
    vi.resetModules();
    rpcMock.mockReset();
    fromMock.mockReset();
    resolveExerciseMock.mockReset();
    resolveExerciseMock.mockResolvedValue('ex-custom');
    vi.stubGlobal('navigator', { onLine: true });
    // Los caminos de error logean via devError/devLog — silenciados para no
    // ensuciar la salida del runner con fallos esperados.
    vi.spyOn(console, 'error').mockImplementation(() => {});
    vi.spyOn(console, 'log').mockImplementation(() => {});
  });

  afterEach(() => {
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  it('enqueue persiste y getPending/count lo reflejan', async () => {
    const { enqueueWorkout, getPendingWorkouts, countPendingWorkouts } = await loadOutbox();
    const entry = makeEntry();

    await enqueueWorkout(entry);

    expect(await countPendingWorkouts(TEST_USER_ID)).toBe(1);
    const pending = await getPendingWorkouts(TEST_USER_ID);
    expect(pending).toHaveLength(1);
    expect(pending[0].id).toBe(entry.id);
  });

  it('flush correcto: envía por RPC, borra de la cola y cuenta los sincronizados', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, countPendingWorkouts } = await loadOutbox();
    rpcMock.mockResolvedValue({ error: null });

    await enqueueWorkout(makeEntry());
    await enqueueWorkout(makeEntry());

    const flushed = await flushWorkoutOutbox(TEST_USER_ID);

    expect(flushed).toBe(2);
    expect(rpcMock).toHaveBeenCalledWith(
      'save_workout_with_sets',
      expect.objectContaining({
        p_user_id: TEST_USER_ID,
        p_exercise_id: 'ex-1',
      }),
    );
    expect(await countPendingWorkouts(TEST_USER_ID)).toBe(0);
  });

  // Regresión: `flushWorkoutOutbox` se dispara al arrancar y en el evento
  // `online`, que el navegador puede emitir dos veces seguidas. Sin coalescer,
  // ambas pasadas leen la misma cola y mandan los mismos entrenos.
  it('dos flush concurrentes envían cada entreno una sola vez', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, countPendingWorkouts } = await loadOutbox();
    // RPC lento: garantiza que la segunda llamada entra con la primera en vuelo.
    rpcMock.mockImplementation(
      () => new Promise((resolve) => setTimeout(() => resolve({ error: null }), 20)),
    );

    await enqueueWorkout(makeEntry({ id: 'a' }));
    await enqueueWorkout(makeEntry({ id: 'b' }));

    const [uno, dos] = await Promise.all([
      flushWorkoutOutbox(TEST_USER_ID),
      flushWorkoutOutbox(TEST_USER_ID),
    ]);

    expect(rpcMock).toHaveBeenCalledTimes(2); // 2 entradas, no 4
    expect(uno).toBe(2);
    expect(dos).toBe(2); // la segunda se engancha al mismo flush
    expect(await countPendingWorkouts(TEST_USER_ID)).toBe(0);
  });

  it('dos flush concurrentes con un ejercicio custom resuelven y envían una sola vez', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, countPendingWorkouts } = await loadOutbox();
    rpcMock.mockImplementation(
      () => new Promise((resolve) => setTimeout(() => resolve({ error: null }), 20)),
    );

    await enqueueWorkout(
      makeEntry({
        id: 'custom-concurrente',
        exerciseId: null,
        customExerciseName: 'Press banca',
        customMuscleGroup: 'Pecho',
      }),
    );

    const [uno, dos] = await Promise.all([
      flushWorkoutOutbox(TEST_USER_ID),
      flushWorkoutOutbox(TEST_USER_ID),
    ]);

    expect(resolveExerciseMock).toHaveBeenCalledTimes(1);
    expect(rpcMock).toHaveBeenCalledTimes(1);
    expect(rpcMock.mock.calls[0][1].p_client_id).toBe('custom-concurrente');
    expect(uno).toBe(1);
    expect(dos).toBe(1);
    expect(await countPendingWorkouts(TEST_USER_ID)).toBe(0);
  });

  it('respuesta perdida: el reintento reutiliza la clave y deja un solo entreno en BD', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, getPendingWorkouts, countPendingWorkouts } =
      await loadOutbox();

    // Servidor simulado: upsert por `p_client_id`. El primer envío se escribe
    // pero la respuesta se pierde; el reintento debe reconocer la misma clave.
    const server = new Map<string, unknown>();
    rpcMock.mockImplementation((_fn: string, params: { p_client_id: string }) => {
      server.set(params.p_client_id, params);
      if (rpcMock.mock.calls.length === 1) {
        return Promise.reject(new Error('Failed to fetch'));
      }
      return Promise.resolve({ error: null });
    });

    await enqueueWorkout(
      makeEntry({
        id: 'respuesta-perdida-custom',
        exerciseId: null,
        customExerciseName: 'Remo gironda',
        customMuscleGroup: 'Espalda',
      }),
    );
    expect(await flushWorkoutOutbox(TEST_USER_ID)).toBe(0);
    const [pendiente] = await getPendingWorkouts(TEST_USER_ID);
    await enqueueWorkout({ ...pendiente, nextAttemptAt: undefined });
    expect(await flushWorkoutOutbox(TEST_USER_ID)).toBe(1);

    expect(rpcMock.mock.calls.map((c) => c[1].p_client_id)).toEqual([
      'respuesta-perdida-custom',
      'respuesta-perdida-custom',
    ]);
    expect(server.size).toBe(1);
    expect(await countPendingWorkouts(TEST_USER_ID)).toBe(0);
  });

  it('recoge lo encolado mientras el flush estaba en vuelo', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, countPendingWorkouts } = await loadOutbox();
    rpcMock.mockImplementation(
      () => new Promise((resolve) => setTimeout(() => resolve({ error: null }), 20)),
    );

    await enqueueWorkout(makeEntry({ id: 'primera' }));
    const enVuelo = flushWorkoutOutbox(TEST_USER_ID);

    // Entra un entreno nuevo y alguien pide otro flush: la pasada extra lo coge.
    await enqueueWorkout(makeEntry({ id: 'tardia' }));
    const segunda = flushWorkoutOutbox(TEST_USER_ID);

    await Promise.all([enVuelo, segunda]);

    expect(rpcMock).toHaveBeenCalledTimes(2);
    expect(await countPendingWorkouts(TEST_USER_ID)).toBe(0);
  });

  // Regresión: el servidor solo puede deduplicar si el reenvío trae la misma
  // clave. Sin esto, un RPC que se escribió pero cuya respuesta se perdió acaba
  // grabando el entreno dos veces (sesiones duplicadas en el historial).
  it('envía el id de la entrada como clave de idempotencia, estable entre reintentos', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, getPendingWorkouts } = await loadOutbox();

    // Primer intento: falla por red. La entrada se conserva con su id intacto.
    rpcMock.mockRejectedValueOnce(new Error('Failed to fetch'));
    await enqueueWorkout(makeEntry({ id: 'entrada-estable' }));
    await flushWorkoutOutbox(TEST_USER_ID);

    const pending = await getPendingWorkouts(TEST_USER_ID);
    expect(pending).toHaveLength(1);
    expect(pending[0].id).toBe('entrada-estable');

    // Segundo intento: la misma clave viaja de nuevo, que es lo que permite al
    // servidor reconocer el reenvío en vez de crear un entreno nuevo.
    rpcMock.mockResolvedValue({ error: null });
    pending[0].nextAttemptAt = undefined;
    await enqueueWorkout(pending[0]);
    await flushWorkoutOutbox(TEST_USER_ID);

    expect(rpcMock.mock.calls).toHaveLength(2);
    expect(rpcMock.mock.calls.every((c) => c[1].p_client_id === 'entrada-estable')).toBe(true);
  });

  // La cola vive en IndexedDB, pero el `dbPromise` y el estado del flush viven en
  // el módulo. Al reabrir la app se recarga el módulo: lo pendiente tiene que
  // releerse con su `id` original, que es justo la clave de idempotencia que el
  // servidor necesita para reconocer el reenvío.
  it('tras reiniciar la app, la cola pendiente se reenvía con su clave original', async () => {
    const antes = await loadOutbox();
    await antes.enqueueWorkout(makeEntry({ id: 'cola-tras-reinicio' }));

    // Mismo IndexedDB, módulo nuevo: es lo que pasa al recargar la app.
    vi.resetModules();
    const despues = await loadOutbox();
    rpcMock.mockResolvedValue({ error: null });

    expect(await despues.countPendingWorkouts(TEST_USER_ID)).toBe(1);
    expect(await despues.flushWorkoutOutbox(TEST_USER_ID)).toBe(1);
    expect(rpcMock.mock.calls[0][1].p_client_id).toBe('cola-tras-reinicio');
    expect(await despues.countPendingWorkouts(TEST_USER_ID)).toBe(0);
  });

  // Respuesta perdida: el servidor escribió el entreno y el cliente solo vio un
  // fallo de red. La entrada se queda en la cola con su id; el reintento —aquí
  // tras reiniciar— tiene que mandar la MISMA clave, o el servidor no puede
  // deduplicar. Lo que cambia entre intentos es el backoff, nunca la clave.
  it('respuesta perdida: el reintento tras reiniciar manda la misma clave y deja una sola entrada', async () => {
    const antes = await loadOutbox();
    rpcMock.mockRejectedValueOnce(new Error('Failed to fetch'));
    await antes.enqueueWorkout(makeEntry({ id: 'respuesta-perdida' }));
    expect(await antes.flushWorkoutOutbox(TEST_USER_ID)).toBe(0);

    vi.resetModules();
    const despues = await loadOutbox();
    const [pendiente] = await despues.getPendingWorkouts(TEST_USER_ID);
    expect(pendiente.id).toBe('respuesta-perdida');
    expect(pendiente.retryCount).toBe(1);

    // El paso del tiempo es lo único que habilita el reintento.
    await despues.enqueueWorkout({ ...pendiente, nextAttemptAt: undefined });
    rpcMock.mockResolvedValue({ error: null });
    expect(await despues.flushWorkoutOutbox(TEST_USER_ID)).toBe(1);

    expect(rpcMock.mock.calls.map((c) => c[1].p_client_id)).toEqual([
      'respuesta-perdida',
      'respuesta-perdida',
    ]);
    // Una entrada, no dos: el fallo no reencoló ni duplicó nada.
    expect(await despues.countPendingWorkouts(TEST_USER_ID)).toBe(0);
  });

  // E. Replay repetido: lo ya sincronizado sale de la cola y no se reenvía.
  it('un replay posterior no reenvía lo que ya se sincronizó', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, countPendingWorkouts } = await loadOutbox();
    rpcMock.mockResolvedValue({ error: null });

    await enqueueWorkout(makeEntry({ id: 'una-sola-vez' }));
    expect(await flushWorkoutOutbox(TEST_USER_ID)).toBe(1);
    expect(await flushWorkoutOutbox(TEST_USER_ID)).toBe(0);

    expect(rpcMock).toHaveBeenCalledTimes(1);
    expect(await countPendingWorkouts(TEST_USER_ID)).toBe(0);
  });

  it('error de red: conserva la entrada para reintentar y para el flush', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, countPendingWorkouts } = await loadOutbox();
    rpcMock.mockResolvedValue({ error: new Error('Failed to fetch') });

    await enqueueWorkout(makeEntry());
    const flushed = await flushWorkoutOutbox(TEST_USER_ID);

    expect(flushed).toBe(0);
    expect(await countPendingWorkouts(TEST_USER_ID)).toBe(1); // se conserva
  });

  it('error de validación (no de red): conserva la entrada, no la borra en silencio', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, countPendingWorkouts, getPendingWorkouts } =
      await loadOutbox();
    rpcMock.mockResolvedValue({ error: new Error('violates check constraint') });

    await enqueueWorkout(makeEntry());
    const flushed = await flushWorkoutOutbox(TEST_USER_ID);

    expect(flushed).toBe(0);
    // No se pierde el entreno: se conserva y se reintentará con backoff.
    expect(await countPendingWorkouts(TEST_USER_ID)).toBe(1);
    expect((await getPendingWorkouts(TEST_USER_ID))[0].retryCount).toBe(1);
  });

  it('entrada inválida sin ejercicio se conserva como fallida sin llamar al RPC', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, countPendingWorkouts, getPendingWorkouts } =
      await loadOutbox();

    await enqueueWorkout(makeEntry({ exerciseId: null, customExerciseName: '' }));
    const flushed = await flushWorkoutOutbox(TEST_USER_ID);

    expect(flushed).toBe(0);
    expect(rpcMock).not.toHaveBeenCalled();
    // Irrecuperable, pero no se borra: se marca como fallida.
    expect(await countPendingWorkouts(TEST_USER_ID)).toBe(1);
    expect((await getPendingWorkouts(TEST_USER_ID))[0].failed).toBe(true);
  });

  it('un conflicto de idempotencia se marca fallido sin gastar reintentos', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, countPendingWorkouts, getPendingWorkouts } =
      await loadOutbox();
    // La misma clave con otro contenido es un rechazo definitivo: reintentarla
    // solo repetiría el error y retrasaría el aviso.
    rpcMock.mockResolvedValue({ error: new Error('idempotency_conflict') });

    await enqueueWorkout(makeEntry({ id: 'clave-reutilizada' }));
    const flushed = await flushWorkoutOutbox(TEST_USER_ID);

    expect(flushed).toBe(0);
    expect(await countPendingWorkouts(TEST_USER_ID)).toBe(1);
    const [pendiente] = await getPendingWorkouts(TEST_USER_ID);
    expect(pendiente.failed).toBe(true);
    expect(pendiente.retryCount ?? 0).toBe(0);
    expect(rpcMock).toHaveBeenCalledTimes(1);
  });

  it('error de red incrementa retryCount y conserva la entrada', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, getPendingWorkouts } = await loadOutbox();
    rpcMock.mockResolvedValue({ error: new Error('Failed to fetch') });

    await enqueueWorkout(makeEntry({ id: 'retry-1' }));
    await flushWorkoutOutbox(TEST_USER_ID);

    const pending = await getPendingWorkouts(TEST_USER_ID);
    expect(pending).toHaveLength(1);
    expect(pending[0].retryCount).toBe(1);
  });

  it('tras MAX_RETRIES la entrada se marca como fallida pero se conserva', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, countPendingWorkouts, getPendingWorkouts } =
      await loadOutbox();
    rpcMock.mockResolvedValue({ error: new Error('Failed to fetch') });

    // retryCount 4 => este intento es el 5º (== MAX_RETRIES) y agota los reintentos.
    await enqueueWorkout(makeEntry({ id: 'maxed', retryCount: 4 }));
    const flushed = await flushWorkoutOutbox(TEST_USER_ID);

    expect(flushed).toBe(0);
    // No se borra: se conserva marcada como fallida para no perder el entreno.
    expect(await countPendingWorkouts(TEST_USER_ID)).toBe(1);
    expect((await getPendingWorkouts(TEST_USER_ID))[0].failed).toBe(true);
  });

  it('una entrada fallida no se reintenta y no bloquea a las siguientes', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, countPendingWorkouts } = await loadOutbox();
    // La primera ya está marcada fallida; la segunda debe sincronizar igualmente.
    rpcMock.mockResolvedValue({ error: null });

    await enqueueWorkout(makeEntry({ id: 'ya-fallida', failed: true }));
    await enqueueWorkout(makeEntry({ id: 'ok' }));

    const flushed = await flushWorkoutOutbox(TEST_USER_ID);

    expect(flushed).toBe(1); // solo la buena; la fallida se salta sin llamar al RPC
    expect(await countPendingWorkouts(TEST_USER_ID)).toBe(1); // queda la fallida conservada
  });

  it('un fallo de red en una entrada no impide procesar las demás (sin break)', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, countPendingWorkouts } = await loadOutbox();
    // Primera falla por red, segunda va bien: la segunda debe sincronizarse igual.
    rpcMock
      .mockResolvedValueOnce({ error: new Error('Failed to fetch') })
      .mockResolvedValueOnce({ error: null });

    await enqueueWorkout(makeEntry({ id: 'falla-red' }));
    await enqueueWorkout(makeEntry({ id: 'sync-ok' }));

    const flushed = await flushWorkoutOutbox(TEST_USER_ID);

    expect(flushed).toBe(1); // la segunda sí se sincroniza pese al fallo de la primera
    expect(await countPendingWorkouts(TEST_USER_ID)).toBe(1); // queda la de red, con reintento programado
  });

  it('descarta una entrada solo si pertenece a la cuenta indicada', async () => {
    const { enqueueWorkout, discardPendingWorkout, getPendingWorkouts } = await loadOutbox();
    await enqueueWorkout(makeEntry({ id: 'descartable' }));

    await expect(discardPendingWorkout('descartable', 'otra-cuenta')).resolves.toBe(false);
    await expect(discardPendingWorkout('no-existe', TEST_USER_ID)).resolves.toBe(false);
    await expect(discardPendingWorkout('descartable', TEST_USER_ID)).resolves.toBe(true);

    expect(await getPendingWorkouts(TEST_USER_ID)).toEqual([]);
  });

  it('reintenta una entrada fallida y limpia su backoff', async () => {
    const { enqueueWorkout, retryPendingWorkout, getPendingWorkouts } = await loadOutbox();
    await enqueueWorkout(
      makeEntry({
        id: 'reintento-manual',
        failed: true,
        retryCount: 4,
        nextAttemptAt: Date.now() + 60_000,
      }),
    );

    await expect(retryPendingWorkout('reintento-manual', 'otra-cuenta')).resolves.toBe(false);
    await expect(retryPendingWorkout('reintento-manual', TEST_USER_ID)).resolves.toBe(true);

    const [pending] = await getPendingWorkouts(TEST_USER_ID);
    expect(pending?.failed).toBe(false);
    expect(pending?.retryCount).toBe(0);
    expect(pending?.nextAttemptAt).toBeUndefined();
  });

  it('borra únicamente la cola de la cuenta solicitada', async () => {
    const { enqueueWorkout, clearOutboxForUser, getPendingWorkouts } = await loadOutbox();
    await enqueueWorkout(makeEntry({ id: 'mía-1', userId: TEST_USER_ID }));
    await enqueueWorkout(makeEntry({ id: 'mía-2', userId: TEST_USER_ID }));
    await enqueueWorkout(makeEntry({ id: 'otra', userId: 'user-2' }));

    await expect(clearOutboxForUser(TEST_USER_ID)).resolves.toBe(2);

    expect(await getPendingWorkouts(TEST_USER_ID)).toEqual([]);
    expect((await getPendingWorkouts('user-2')).map((entry) => entry.id)).toEqual(['otra']);
  });

  it('resuelve un ejercicio personalizado antes de enviar el entrenamiento', async () => {
    const { enqueueWorkout, flushWorkoutOutbox } = await loadOutbox();
    rpcMock.mockResolvedValue({ error: null });
    await enqueueWorkout(
      makeEntry({
        id: 'custom',
        exerciseId: null,
        customExerciseName: '  Press bespoke  ',
        customMuscleGroup: 'Pecho',
      }),
    );

    await expect(flushWorkoutOutbox(TEST_USER_ID)).resolves.toBe(1);

    expect(resolveExerciseMock).toHaveBeenCalledWith(TEST_USER_ID, '  Press bespoke  ', 'Pecho');
    expect(rpcMock).toHaveBeenCalledWith(
      'save_workout_with_sets',
      expect.objectContaining({ p_exercise_id: 'ex-custom' }),
    );
  });

  it('no intenta enviar una entrada mientras espera su backoff', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, getPendingWorkouts } = await loadOutbox();
    await enqueueWorkout(makeEntry({ id: 'en-backoff', nextAttemptAt: Date.now() + 60_000 }));

    await expect(flushWorkoutOutbox(TEST_USER_ID)).resolves.toBe(0);

    expect(rpcMock).not.toHaveBeenCalled();
    expect((await getPendingWorkouts(TEST_USER_ID))[0]?.id).toBe('en-backoff');
  });

  it('no expone entradas sin una cuenta explícita', async () => {
    const { enqueueWorkout, getPendingWorkouts, countPendingWorkouts, flushWorkoutOutbox } =
      await loadOutbox();
    await enqueueWorkout(makeEntry({ id: 'acotada' }));

    await expect(getPendingWorkouts()).resolves.toEqual([]);
    await expect(countPendingWorkouts()).resolves.toBe(0);
    await expect(flushWorkoutOutbox()).resolves.toBe(0);
    expect(rpcMock).not.toHaveBeenCalled();
  });

  it('flush híbrido: canoniza alias y descarta campos sucios antes del RPC', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, countPendingWorkouts } = await loadOutbox();
    const UUID = '123e4567-e89b-42d3-a456-426614174000';
    rpcMock.mockResolvedValue({ error: null });

    await enqueueWorkout(
      makeEntry({
        id: 'hibrido',
        sets: [
          {
            set_num: 1,
            reps: null,
            weight: 0,
            is_warmup: false,
            notes: '',
            rpe: '',
            set_type: 'normal',
            block_type: 'circuit',
            block_index: 0,
            round_number: 2,
            station_index: 0,
            target_duration_seconds: 0,
            target_distance_meters: 400,
            rest_after_seconds: 0,
            rpe_smallint: 7,
            measured_duration_seconds: 47,
            exercise_id: UUID,
          },
        ],
      }),
    );

    expect(await flushWorkoutOutbox(TEST_USER_ID)).toBe(1);

    const { p_sets } = rpcMock.mock.calls[0][1] as { p_sets: Record<string, unknown>[] };
    expect(p_sets[0]).toEqual({
      set_num: 1,
      reps: null,
      weight: 0,
      is_warmup: false,
      notes: '',
      rpe: '7',
      set_type: 'normal',
      block_type: 'circuit',
      block_index: 0,
      round_index: 2,
      station_order: 0,
      target_distance_meters: 400,
      rest_after_seconds: 0,
      rpe_smallint: 7,
      duration_seconds: 47,
      exercise_id: UUID,
    });
    expect(await countPendingWorkouts(TEST_USER_ID)).toBe(0);
  });

  it('un fallo de red no muta el payload crudo guardado en la cola', async () => {
    const { enqueueWorkout, flushWorkoutOutbox, getPendingWorkouts } = await loadOutbox();
    rpcMock.mockResolvedValue({ error: new Error('Failed to fetch') });

    const rawSet = {
      set_num: 1,
      reps: 5,
      weight: 100,
      is_warmup: false,
      notes: '',
      rpe: '',
      set_type: 'normal',
      round_number: 2,
      measured_duration_seconds: 47,
    };
    const entry = makeEntry({ id: 'crudo', sets: [rawSet] });

    await enqueueWorkout(entry);
    expect(await flushWorkoutOutbox(TEST_USER_ID)).toBe(0);

    // El objeto del llamador sigue intacto: la transformación corre sobre la
    // lectura del flush, no sobre la entrada en memoria.
    expect(entry.sets[0]).toBe(rawSet);
    expect(rawSet).toEqual({
      set_num: 1,
      reps: 5,
      weight: 100,
      is_warmup: false,
      notes: '',
      rpe: '',
      set_type: 'normal',
      round_number: 2,
      measured_duration_seconds: 47,
    });

    // En IndexedDB también sigue el payload crudo, sin canónicos añadidos.
    const [pendiente] = await getPendingWorkouts(TEST_USER_ID);
    expect(pendiente.sets[0]).toEqual(rawSet);
    expect('round_index' in pendiente.sets[0]).toBe(false);
    expect('duration_seconds' in pendiente.sets[0]).toBe(false);
  });

  it('una entrada antigua sin híbridos produce el mismo p_sets que antes', async () => {
    const { enqueueWorkout, flushWorkoutOutbox } = await loadOutbox();
    rpcMock.mockResolvedValue({ error: null });

    await enqueueWorkout(makeEntry({ id: 'tradicional' }));
    expect(await flushWorkoutOutbox(TEST_USER_ID)).toBe(1);

    const { p_sets } = rpcMock.mock.calls[0][1] as { p_sets: Record<string, unknown>[] };
    expect(p_sets[0]).toEqual({
      set_num: 1,
      reps: 5,
      weight: 100,
      is_warmup: false,
      notes: '',
      set_type: 'normal',
    });
  });
});
