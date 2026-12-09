// @vitest-environment jsdom
import { describe, it, expect, vi, beforeEach } from 'vitest';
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
vi.mock('@shared/lib/notifications', () => ({
  scheduleTimerNotification: vi.fn(async () => undefined),
  cancelTimerNotification: vi.fn(async () => undefined),
}));
vi.mock('@shared/lib/alarm', () => ({
  startAlarm: vi.fn(),
  stopAlarm: vi.fn(),
  resumeIfRinging: vi.fn(),
}));
vi.mock('@shared/lib/haptics', () => ({
  impact: vi.fn(async () => undefined),
  ImpactStyle: { Light: 'light', Medium: 'medium', Heavy: 'heavy' },
}));
const add = vi.hoisted(() => vi.fn());
vi.mock('@shared/stores/settingsStore', () => ({
  useSettingsStore: { getState: () => ({ add, sound: true }) },
}));

import { useRestAlarm } from '../useRestAlarm';
import { useRestTimerStore } from '../../stores/restTimerStore';
import { useHybridTimerStore } from '../../stores/hybridTimerStore';
import { startAlarm } from '@shared/lib/alarm';

function fakeHybridRunning(): void {
  useHybridTimerStore.setState({
    blocks: {
      b1: {
        id: 'b1',
        config: { type: 'amrap', workSeconds: 60 },
        timeline: [],
        status: 'running',
        stepIndex: 0,
        stepStartedAt: Date.now(),
        stepEndsAt: Date.now() + 60_000,
        monoAt: 0,
        wallAt: Date.now(),
        elapsedMs: 0,
        pausedRemainingMs: null,
        needsAttention: false,
        attentionReason: null,
        notificationIds: [],
        results: [],
        lastActiveAt: Date.now(),
        resultsSavedAt: null,
      },
    },
    activeBlockId: 'b1',
  });
}

beforeEach(() => {
  vi.clearAllMocks();
  interval.callback = null;
  useHybridTimerStore.getState().clearPersistedState();
  useRestTimerStore.setState({
    endTime: Date.now() - 1_000,
    duration: 90,
    isRunning: true,
    alarmRinging: false,
    pausedRemainingMs: null,
  });
});

describe('useRestAlarm + bloques híbridos', () => {
  it('no dispara el aviso del descanso legacy si hay un bloque híbrido corriendo', () => {
    fakeHybridRunning();
    const complete = vi.spyOn(useRestTimerStore.getState(), 'complete');

    renderHook(() => useRestAlarm());
    act(() => interval.callback?.());

    expect(complete).not.toHaveBeenCalled();
    expect(startAlarm).not.toHaveBeenCalled();
    // Se detiene el descanso legacy para que no quede una píldora fantasma.
    expect(useRestTimerStore.getState().isRunning).toBe(false);
  });

  it('sin bloque híbrido sí avisa el fin del descanso', () => {
    renderHook(() => useRestAlarm());
    act(() => interval.callback?.());

    expect(startAlarm).toHaveBeenCalledTimes(1);
    expect(add).toHaveBeenCalled();
  });
});
