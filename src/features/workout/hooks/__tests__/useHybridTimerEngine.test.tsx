// @vitest-environment jsdom
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { renderHook, act } from '@testing-library/react';

const interval = vi.hoisted(() => ({ callback: null as null | (() => void) }));

vi.mock('@shared/hooks/useVisibilityPausedInterval', () => ({
  useVisibilityPausedInterval: (callback: () => void) => {
    interval.callback = callback;
  },
}));

vi.mock('react-i18next', () => ({
  useTranslation: () => ({ t: (key: string) => key }),
}));

vi.mock('@shared/lib/alarm', () => ({
  startAlarm: vi.fn(),
  stopAlarm: vi.fn(),
  resumeIfRinging: vi.fn(),
  playTimerComplete: vi.fn(),
  playSuccessChime: vi.fn(),
}));
vi.mock('@shared/lib/haptics', () => ({
  impact: vi.fn(async () => undefined),
  ImpactStyle: { Light: 'light', Medium: 'medium', Heavy: 'heavy' },
}));
vi.mock('@shared/stores/settingsStore', () => ({
  useSettingsStore: { getState: () => ({ add: vi.fn() }) },
}));
vi.mock('@features/workout/lib/hybridNotificationSync', () => ({
  syncHybridBlockNotifications: vi.fn(async () => []),
  cancelPersistedHybridNotifications: vi.fn(async () => undefined),
  requestHybridNotificationSync: vi.fn(async () => []),
}));

import { useHybridTimerEngine } from '../useHybridTimerEngine';
import { useHybridTimerStore } from '../../stores/hybridTimerStore';
import { playTimerComplete } from '@shared/lib/alarm';
import {
  cancelPersistedHybridNotifications,
  syncHybridBlockNotifications,
} from '@features/workout/lib/hybridNotificationSync';

const circuit = {
  type: 'circuit' as const,
  rounds: 2,
  stations: [{ name: 'Remo', durationSeconds: 10 }],
};

beforeEach(() => {
  vi.clearAllMocks();
  interval.callback = null;
  vi.useFakeTimers();
  vi.setSystemTime(new Date('2026-01-01T00:00:00.000Z'));
  useHybridTimerStore.getState().clearPersistedState();
});

afterEach(() => {
  vi.useRealTimers();
  vi.restoreAllMocks();
});

describe('useHybridTimerEngine', () => {
  it('al montar cancela los avisos persistidos y rehidrata el estado', async () => {
    useHybridTimerStore.setState({
      blocks: {
        b1: {
          ...useHybridTimerStore.getState().blocks.b1,
          id: 'b1',
          config: circuit,
          timeline: [],
          status: 'paused',
          stepIndex: 0,
          stepStartedAt: null,
          stepEndsAt: null,
          monoAt: null,
          wallAt: null,
          elapsedMs: 0,
          pausedRemainingMs: null,
          needsAttention: false,
          attentionReason: null,
          notificationIds: [993001, 993002],
          results: [],
          lastActiveAt: null,
          resultsSavedAt: null,
        },
      },
      activeBlockId: 'b1',
    });

    renderHook(() => useHybridTimerEngine());

    // Esperar a que el efecto de montaje complete la rehidratación (microtask tras cancelPersistedHybridNotifications)
    await act(async () => {
      await Promise.resolve();
    });

    expect(cancelPersistedHybridNotifications).toHaveBeenCalledWith(
      expect.objectContaining({
        b1: expect.objectContaining({ notificationIds: [993001, 993002] }),
      }),
    );
    // `timeline` vacía ⇒ el bloque se aborta al rehidratar.
    expect(useHybridTimerStore.getState().blocks.b1?.status).toBe('aborted');
    expect(useHybridTimerStore.getState().activeBlockId).toBeNull();
  });

  it('en un cambio de paso suena exactamente un aviso y se re-sincronizan las notificaciones', async () => {
    renderHook(() => useHybridTimerEngine());

    act(() => {
      useHybridTimerStore
        .getState()
        .startBlock(circuit, { id: 'b1', clock: { now: 1_000, mono: 0 } });
    });

    vi.setSystemTime(12_000);
    vi.spyOn(performance, 'now').mockReturnValue(11_000);

    await act(async () => {
      interval.callback?.();
    });

    expect(playTimerComplete).toHaveBeenCalledTimes(1);
    expect(syncHybridBlockNotifications).toHaveBeenCalled();
    expect(useHybridTimerStore.getState().blocks.b1?.stepIndex).toBe(1);
  });

  it('sin transiciones no vuelve a sonar', async () => {
    renderHook(() => useHybridTimerEngine());

    act(() => {
      useHybridTimerStore
        .getState()
        .startBlock(circuit, { id: 'b1', clock: { now: 1_000, mono: 0 } });
    });

    vi.setSystemTime(2_000);
    vi.spyOn(performance, 'now').mockReturnValue(1_000);

    await act(async () => {
      interval.callback?.();
    });

    expect(playTimerComplete).not.toHaveBeenCalled();
  });
});
