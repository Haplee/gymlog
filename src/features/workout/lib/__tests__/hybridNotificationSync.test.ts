import { describe, it, expect, vi, beforeEach } from 'vitest';
import {
  buildTimeline,
  createBlockRuntime,
  pauseBlockRuntime,
  type HybridBlockConfig,
} from '../hybridBlocks';

vi.mock('@shared/lib/notifications', () => ({
  scheduleHybridNotifications: vi.fn(async (specs: { id: number }[]) => specs.map((s) => s.id)),
  cancelHybridNotifications: vi.fn(async () => undefined),
}));

import {
  syncHybridBlockNotifications,
  requestHybridNotificationSync,
  __testOnly_clearQueues,
} from '../hybridNotificationSync';
import { scheduleHybridNotifications, cancelHybridNotifications } from '@shared/lib/notifications';

const clock = (now: number, mono = now) => ({ now, mono });

function runtime(config: HybridBlockConfig, now = 0) {
  return createBlockRuntime('b1', config, buildTimeline(config), clock(now));
}

const circuit: HybridBlockConfig = {
  type: 'circuit',
  rounds: 2,
  restSeconds: 10,
  stations: [{ name: 'Remo', durationSeconds: 20 }],
};

beforeEach(() => {
  vi.clearAllMocks();
  __testOnly_clearQueues();
});

describe('syncHybridBlockNotifications', () => {
  it('programa los límites de un bloque cerrado en curso', async () => {
    const block = runtime(circuit);
    const ids = await syncHybridBlockNotifications(block, 0);

    expect(cancelHybridNotifications).not.toHaveBeenCalled();
    expect(scheduleHybridNotifications).toHaveBeenCalledTimes(1);
    expect(ids).toHaveLength(block.timeline.length);
    expect(ids.every((id) => typeof id === 'number')).toBe(true);
  });

  it('cancela los avisos anteriores antes de reprogramar', async () => {
    const block = { ...runtime(circuit), notificationIds: [993001, 993002] };
    await syncHybridBlockNotifications(block, 0);

    expect(cancelHybridNotifications).toHaveBeenCalledWith([993001, 993002]);
    expect(scheduleHybridNotifications).toHaveBeenCalledTimes(1);
  });

  it('un bloque pausado cancela lo que tenía y no programa nada', async () => {
    const paused = pauseBlockRuntime(
      { ...runtime(circuit), notificationIds: [993001] },
      clock(1_000),
    );

    const ids = await syncHybridBlockNotifications(paused, 1_000);

    expect(cancelHybridNotifications).toHaveBeenCalledWith([993001]);
    expect(scheduleHybridNotifications).not.toHaveBeenCalled();
    expect(ids).toEqual([]);
  });

  it('una fase abierta no programa avisos: no se sabe cuándo termina', async () => {
    const open = { ...runtime({ type: 'timed_test', openEnded: true }), notificationIds: [993005] };

    const ids = await syncHybridBlockNotifications(open, 0);

    expect(cancelHybridNotifications).toHaveBeenCalledWith([993005]);
    expect(scheduleHybridNotifications).not.toHaveBeenCalled();
    expect(ids).toEqual([]);
  });
});

describe('requestHybridNotificationSync', () => {
  it('serializa las syncs del mismo bloque: la segunda no empieza hasta que acaba la primera', async () => {
    const block = runtime(circuit);
    let firstResolve!: (ids: number[]) => void;
    const firstPromise = new Promise<number[]>((resolve) => {
      firstResolve = resolve;
    });

    vi.mocked(scheduleHybridNotifications).mockImplementationOnce(() => firstPromise);

    const first = requestHybridNotificationSync(block, 0);
    const second = requestHybridNotificationSync(block, 0);

    // Dejamos correr los microtasks para que la primera sync empiece
    await Promise.resolve();
    await Promise.resolve();

    expect(scheduleHybridNotifications).toHaveBeenCalledTimes(1);

    firstResolve!([993001]);
    await first;
    await second;

    expect(scheduleHybridNotifications).toHaveBeenCalledTimes(2);
  });

  it('una sync lenta que resuelve tras pausar cancela lo programado y no devuelve ids', async () => {
    const block = runtime(circuit);
    let current = block;
    let secondResolve!: (ids: number[]) => void;
    const secondPromise = new Promise<number[]>((resolve) => {
      secondResolve = resolve;
    });

    vi.mocked(scheduleHybridNotifications).mockImplementationOnce(() => secondPromise);

    const pending = requestHybridNotificationSync(block, 0, () => current);
    // Dejamos correr los microtasks para que la sync empiece
    await Promise.resolve();
    await Promise.resolve();
    // La sync ya pasó su primera validación y está programando.
    current = pauseBlockRuntime(block, clock(1_000));

    secondResolve!([993001, 993002]);

    await expect(pending).resolves.toEqual([]);
    expect(cancelHybridNotifications).toHaveBeenCalledWith([993001, 993002]);
  });

  it('si el bloque desaparece antes de aplicar, no se devuelven ids', async () => {
    const block = runtime(circuit);
    let current: ReturnType<typeof runtime> | undefined = block;

    const pending = requestHybridNotificationSync(block, 0, () => current);
    // El bloque desaparece ANTES de que la sync corra en el microtask
    current = undefined;
    // Dejamos correr los microtasks para que la sync se ejecute y vea current === undefined
    await Promise.resolve();
    await Promise.resolve();

    await expect(pending).resolves.toEqual([]);
    expect(scheduleHybridNotifications).not.toHaveBeenCalled();
  });
});
