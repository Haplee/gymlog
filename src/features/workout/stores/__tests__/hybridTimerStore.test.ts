// @vitest-environment jsdom
import { describe, it, expect, vi, beforeEach } from 'vitest';
import type { HybridClock } from '../../lib/hybridBlocks';

// `restTimerStore` (del que depende el motor para parar el descanso legacy)
// importa estos módulos al cargarse: se mockean para no tocar Capacitor.
vi.mock('@shared/lib/notifications', () => ({
  scheduleTimerNotification: vi.fn(async () => undefined),
  cancelTimerNotification: vi.fn(async () => undefined),
}));
vi.mock('@shared/lib/alarm', () => ({
  startAlarm: vi.fn(),
  stopAlarm: vi.fn(),
}));
vi.mock('@shared/stores/settingsStore', () => ({
  useSettingsStore: {
    getState: () => ({
      restDuration: 90,
      sound: true,
      restByExercise: false,
      restDurations: {},
      restBySet: {},
    }),
  },
}));

import { useHybridTimerStore } from '../hybridTimerStore';
import { useRestTimerStore } from '../restTimerStore';

const clock = (now: number, mono = now): HybridClock => ({ now, mono });

const amrap = { type: 'amrap' as const, workSeconds: 60 };
const circuit = {
  type: 'circuit' as const,
  rounds: 2,
  stations: [{ name: 'Remo', durationSeconds: 10 }],
};

beforeEach(() => {
  localStorage.clear();
  useHybridTimerStore.getState().clearPersistedState();
  useRestTimerStore.setState({
    endTime: null,
    duration: 90,
    isRunning: false,
    alarmRinging: false,
    pausedRemainingMs: null,
    currentExerciseId: null,
    currentSetIndex: null,
  });
});

describe('startBlock', () => {
  it('crea la timeline y deja el bloque como activo', () => {
    const runtime = useHybridTimerStore
      .getState()
      .startBlock(amrap, { id: 'b1', clock: clock(1_000, 0) });

    expect(runtime.status).toBe('running');
    expect(runtime.timeline).toHaveLength(1);
    expect(runtime.stepEndsAt).toBe(61_000);

    const state = useHybridTimerStore.getState();
    expect(state.activeBlockId).toBe('b1');
    expect(state.blocks.b1?.config).toMatchObject(amrap);
  });

  it('una configuración inválida no persiste ningún bloque', () => {
    expect(() =>
      useHybridTimerStore.getState().startBlock({ type: 'amrap' }, { id: 'bad', clock: clock(0) }),
    ).toThrow();

    expect(useHybridTimerStore.getState().blocks.bad).toBeUndefined();
    expect(useHybridTimerStore.getState().activeBlockId).toBeNull();
  });

  it('iniciar otro bloque pausa el primero: solo hay un dueño del reloj', () => {
    const store = useHybridTimerStore.getState();
    store.startBlock(amrap, { id: 'b1', clock: clock(1_000, 0) });
    store.startBlock(amrap, { id: 'b2', clock: clock(5_000, 4_000) });

    const state = useHybridTimerStore.getState();
    expect(state.blocks.b1?.status).toBe('paused');
    expect(state.blocks.b2?.status).toBe('running');
    expect(state.activeBlockId).toBe('b2');
  });

  it('para el descanso legacy: un bloque híbrido es el dueño único del descanso', () => {
    useRestTimerStore.setState({ isRunning: true, endTime: Date.now() + 30_000 });

    useHybridTimerStore.getState().startBlock(amrap, { id: 'b1', clock: clock(1_000, 0) });

    expect(useRestTimerStore.getState().isRunning).toBe(false);
  });
});

describe('tick', () => {
  it('sin transiciones no cambia el estado', () => {
    useHybridTimerStore.getState().startBlock(amrap, { id: 'b1', clock: clock(1_000, 0) });

    const result = useHybridTimerStore.getState().tick(clock(2_000, 1_000));

    expect(result.changed).toBe(false);
    expect(result.resyncBlockIds).toEqual([]);
  });

  it('completar un único paso cerrado registra su resultado y avisa', () => {
    useHybridTimerStore.getState().startBlock(circuit, { id: 'b1', clock: clock(1_000, 0) });

    const result = useHybridTimerStore.getState().tick(clock(12_000, 11_000));

    expect(result.changed).toBe(true);
    expect(result.chimes).toHaveLength(1);
    expect(result.chimes[0]).toMatchObject({ blockId: 'b1', stepIndex: 0 });
    expect(result.resyncBlockIds).toEqual(['b1']);

    const block = useHybridTimerStore.getState().blocks.b1!;
    expect(block.stepIndex).toBe(1);
    expect(block.results).toHaveLength(1);
    expect(block.results[0]).toMatchObject({ phase: 'work', round: 1, elapsedMs: 10_000 });
  });

  it('un salto que cruza varios pasos no inventa resultados', () => {
    useHybridTimerStore.getState().startBlock(circuit, { id: 'b1', clock: clock(1_000, 0) });

    const result = useHybridTimerStore.getState().tick(clock(26_000, 25_000));

    const block = useHybridTimerStore.getState().blocks.b1!;
    expect(result.chimes).toHaveLength(0);
    expect(block.stepIndex).toBe(2);
    expect(block.results).toEqual([]);
  });

  it('al terminar la timeline el bloque queda finished y sin bloque activo', () => {
    useHybridTimerStore
      .getState()
      .startBlock({ type: 'timed_test', workSeconds: 10 }, { id: 'b1', clock: clock(1_000, 0) });

    const result = useHybridTimerStore.getState().tick(clock(12_000, 11_000));

    expect(result.finishedBlockIds).toEqual(['b1']);
    expect(useHybridTimerStore.getState().blocks.b1?.status).toBe('finished');
    expect(useHybridTimerStore.getState().activeBlockId).toBeNull();
  });
});

describe('pausa, reanudación y cierre manual', () => {
  it('pausar conserva el remanente y reanudar recalcula el fin', () => {
    const store = useHybridTimerStore.getState();
    store.startBlock(amrap, { id: 'b1', clock: clock(1_000, 0) });

    store.pauseBlock('b1', clock(11_000, 10_000));
    const paused = useHybridTimerStore.getState().blocks.b1!;
    expect(paused.status).toBe('paused');
    expect(paused.pausedRemainingMs).toBe(50_000);

    store.resumeBlock('b1', clock(20_000, 19_000));
    const resumed = useHybridTimerStore.getState().blocks.b1!;
    expect(resumed.status).toBe('running');
    expect(resumed.stepEndsAt).toBe(70_000);
  });

  it('cerrar una fase abierta mide el tiempo real y la guarda', () => {
    const store = useHybridTimerStore.getState();
    store.startBlock({ type: 'timed_test', openEnded: true }, { id: 'b1', clock: clock(1_000, 0) });

    store.completePhase('b1', clock(11_000, 10_000));

    const block = useHybridTimerStore.getState().blocks.b1!;
    expect(block.status).toBe('finished');
    expect(block.results).toHaveLength(1);
    expect(block.results[0]?.elapsedMs).toBe(10_000);
  });

  it('abortar deja el bloque abortado sin tocarlo más', () => {
    useHybridTimerStore.getState().startBlock(amrap, { id: 'b1', clock: clock(1_000, 0) });
    useHybridTimerStore.getState().abortBlock('b1');

    expect(useHybridTimerStore.getState().blocks.b1?.status).toBe('aborted');
    expect(useHybridTimerStore.getState().activeBlockId).toBeNull();
  });
});

describe('rehidratación', () => {
  it('una fase abierta que corría se pausa y su tiempo se acota por la última actividad', () => {
    useHybridTimerStore.setState({
      blocks: {
        b1: {
          id: 'b1',
          config: { type: 'timed_test', openEnded: true },
          timeline: [
            {
              index: 0,
              phase: 'work',
              durationMs: null,
              round: 1,
              stationIndex: null,
              targetDistanceMeters: null,
              restAfterSeconds: null,
              label: 'workout.hybrid.phase_work',
              labelIsKey: true,
            },
          ],
          status: 'running',
          stepIndex: 0,
          stepStartedAt: 1_000,
          stepEndsAt: null,
          monoAt: 0,
          wallAt: 1_000,
          elapsedMs: 0,
          pausedRemainingMs: null,
          needsAttention: false,
          attentionReason: null,
          notificationIds: [993001, 993002],
          results: [],
          lastActiveAt: 5_000,
          resultsSavedAt: null,
        },
      },
      activeBlockId: 'b1',
    });

    useHybridTimerStore.getState().rehydrate(clock(100_000, 99_000));

    const block = useHybridTimerStore.getState().blocks.b1!;
    expect(block.status).toBe('paused');
    expect(block.attentionReason).toBe('rehydrated');
    // 4 s desde el inicio hasta la última actividad; las horas cerradas no cuentan.
    expect(block.elapsedMs).toBe(4_000);
    expect(block.notificationIds).toEqual([]);
  });
});

describe('ids de notificación', () => {
  it('guardar los mismos ids no cambia el objeto del bloque', () => {
    useHybridTimerStore.getState().startBlock(amrap, { id: 'b1', clock: clock(1_000, 0) });
    useHybridTimerStore.getState().setNotificationIds('b1', [993001, 993002]);
    const first = useHybridTimerStore.getState().blocks.b1;

    useHybridTimerStore.getState().setNotificationIds('b1', [993001, 993002]);
    expect(useHybridTimerStore.getState().blocks.b1).toBe(first);

    useHybridTimerStore.getState().setNotificationIds('b1', [993003]);
    expect(useHybridTimerStore.getState().blocks.b1?.notificationIds).toEqual([993003]);
  });

  it('descarta ids calculados para un estado que ya no existe', () => {
    const store = useHybridTimerStore.getState();
    store.startBlock(amrap, { id: 'b1', clock: clock(1_000, 0) });
    store.setNotificationIds('b1', [993001]);
    const running = useHybridTimerStore.getState().blocks.b1!;
    const expected = {
      status: running.status,
      stepIndex: running.stepIndex,
      stepEndsAt: running.stepEndsAt,
    };

    store.pauseBlock('b1', clock(2_000, 1_000));
    const paused = useHybridTimerStore.getState().blocks.b1;

    useHybridTimerStore.getState().setNotificationIds('b1', [993009], expected);

    // El snapshot era `running`: al estar pausado no se escribe nada.
    expect(useHybridTimerStore.getState().blocks.b1).toBe(paused);
    expect(useHybridTimerStore.getState().blocks.b1?.notificationIds).toEqual([993001]);
  });
});

describe('índice estable de bloque', () => {
  it('asigna índices incrementales y no reutiliza el de un bloque borrado', () => {
    const store = useHybridTimerStore.getState();
    const first = store.startBlock(amrap, { id: 'a', clock: clock(1_000, 0) });
    const second = store.startBlock(amrap, { id: 'b', clock: clock(2_000, 1_000) });

    expect(first.config.blockIndex).toBe(0);
    expect(second.config.blockIndex).toBe(1);

    store.removeBlock('b');
    const third = useHybridTimerStore
      .getState()
      .startBlock(amrap, { id: 'c', clock: clock(3_000, 2_000) });

    expect(third.config.blockIndex).toBe(2);
  });
});
