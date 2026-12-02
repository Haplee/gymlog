import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { act } from 'react';

// Mock dependencies
vi.mock('@shared/lib/notifications', () => ({
  scheduleTimerNotification: vi.fn(),
  cancelTimerNotification: vi.fn(),
}));

vi.mock('@shared/lib/alarm', () => ({
  startAlarm: vi.fn(),
  stopAlarm: vi.fn(),
}));

// Mutable state for settingsStore mock
let settingsState = {
  restDuration: 90,
  restByExercise: true,
  restDurations: {},
  restBySet: {},
  sound: true,
};

vi.mock('@shared/stores/settingsStore', () => ({
  useSettingsStore: {
    getState: vi.fn(() => settingsState),
    setState: vi.fn((partial: Partial<typeof settingsState>) => {
      settingsState = { ...settingsState, ...partial };
    }),
  },
}));

// Import after mocks
import { useRestTimerStore } from '../restTimerStore';
import { scheduleTimerNotification, cancelTimerNotification } from '@shared/lib/notifications';
import { startAlarm } from '@shared/lib/alarm';

describe('restTimerStore - startForExercise', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    // Reset settings state
    settingsState = {
      restDuration: 90,
      restByExercise: true,
      restDurations: {},
      restBySet: {},
      sound: true,
    };
    useRestTimerStore.setState({
      endTime: null,
      duration: 90,
      isRunning: false,
      alarmRinging: false,
      currentExerciseId: null,
      currentSetIndex: null,
    });
  });

  it('usa descanso por serie cuando existe restBySet para el ejercicio y serie', () => {
    const { startForExercise } = useRestTimerStore.getState();

    // Configurar descanso por serie: ejercicio 'ex-1', serie 0 = 45s, serie 1 = 60s
    settingsState = {
      ...settingsState,
      restBySet: { 'ex-1': [45, 60] },
      restDurations: {},
      restDuration: 90,
      restByExercise: true,
    };

    act(() => {
      startForExercise('ex-1', 1); // Serie 1 (índice 1) = 60s
    });

    const state = useRestTimerStore.getState();
    expect(state.duration).toBe(60);
    expect(state.currentExerciseId).toBe('ex-1');
    expect(state.currentSetIndex).toBe(1);
    expect(state.isRunning).toBe(true);
  });

  it('usa descanso por ejercicio cuando no hay por serie pero sí por ejercicio', () => {
    const { startForExercise } = useRestTimerStore.getState();

    settingsState = {
      ...settingsState,
      restBySet: {},
      restDurations: { 'ex-2': 120 },
      restDuration: 90,
      restByExercise: true,
    };

    act(() => {
      startForExercise('ex-2', 0);
    });

    const state = useRestTimerStore.getState();
    expect(state.duration).toBe(120);
    expect(state.currentExerciseId).toBe('ex-2');
  });

  it('usa descanso global como fallback cuando no hay configuración específica', () => {
    const { startForExercise } = useRestTimerStore.getState();

    settingsState = {
      ...settingsState,
      restBySet: {},
      restDurations: {},
      restDuration: 180,
      restByExercise: false,
    };

    act(() => {
      startForExercise('ex-3', 0);
    });

    const state = useRestTimerStore.getState();
    expect(state.duration).toBe(180);
    expect(state.currentExerciseId).toBe('ex-3');
  });

  it('respeta restByExercise=false y usa descanso global si no hay restBySet', () => {
    const { startForExercise } = useRestTimerStore.getState();

    // Sin restBySet, con restByExercise=false, debe usar el global
    settingsState = {
      ...settingsState,
      restBySet: {},
      restDurations: { 'ex-4': 60 },
      restDuration: 90,
      restByExercise: false, // Desactivado
    };

    act(() => {
      startForExercise('ex-4', 0);
    });

    const state = useRestTimerStore.getState();
    // restByExercise=false ignora restDurations, usa restDuration global
    expect(state.duration).toBe(90);
  });
});

describe('restTimerStore - pausa, reanudación y salto', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-01-01T00:00:00.000Z'));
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

  afterEach(() => {
    vi.useRealTimers();
  });

  it('pausa conserva el tiempo restante y cancela la notificación', () => {
    useRestTimerStore.setState({
      endTime: Date.now() + 60_000,
      duration: 90,
      isRunning: true,
    });

    act(() => {
      useRestTimerStore.getState().pause();
    });

    const state = useRestTimerStore.getState();
    expect(state.isRunning).toBe(false);
    expect(state.endTime).toBeNull();
    expect(state.pausedRemainingMs).toBe(60_000);
    expect(state.remaining()).toBe(60);
    expect(cancelTimerNotification).toHaveBeenCalledTimes(1);
  });

  it('reanuda desde el remanente pausado y reprograma la notificación', () => {
    useRestTimerStore.setState({
      endTime: null,
      duration: 90,
      isRunning: false,
      pausedRemainingMs: 45_000,
    });

    act(() => {
      useRestTimerStore.getState().resume();
    });

    const state = useRestTimerStore.getState();
    expect(state.isRunning).toBe(true);
    expect(state.pausedRemainingMs).toBeNull();
    expect(state.endTime).toBe(Date.now() + 45_000);
    expect(state.remaining()).toBe(45);
    expect(scheduleTimerNotification).toHaveBeenCalledWith(Date.now() + 45_000);
  });

  it('saltar detiene el descanso sin disparar la alarma', () => {
    useRestTimerStore.setState({
      endTime: Date.now() + 45_000,
      duration: 90,
      isRunning: true,
    });

    act(() => {
      useRestTimerStore.getState().skip();
    });

    const state = useRestTimerStore.getState();
    expect(state.isRunning).toBe(false);
    expect(state.endTime).toBeNull();
    expect(state.alarmRinging).toBe(false);
    expect(cancelTimerNotification).toHaveBeenCalled();
    expect(startAlarm).not.toHaveBeenCalled();
  });

  it('ajustar mientras corre mantiene coherentes duración y fin', () => {
    useRestTimerStore.setState({
      endTime: Date.now() + 60_000,
      duration: 90,
      isRunning: true,
    });

    act(() => {
      useRestTimerStore.getState().extend(30);
    });

    let state = useRestTimerStore.getState();
    expect(state.endTime).toBe(Date.now() + 90_000);
    expect(state.duration).toBe(120);
    expect(scheduleTimerNotification).toHaveBeenLastCalledWith(Date.now() + 90_000);

    act(() => {
      useRestTimerStore.getState().extend(-30);
    });

    state = useRestTimerStore.getState();
    expect(state.endTime).toBe(Date.now() + 60_000);
    expect(state.duration).toBe(90);
    expect(state.remaining()).toBe(60);
  });

  it('ajustar en pausa mueve el remanente sin reprogramar nada', () => {
    useRestTimerStore.setState({
      endTime: null,
      duration: 90,
      isRunning: false,
      pausedRemainingMs: 45_000,
    });

    act(() => {
      useRestTimerStore.getState().extend(30);
    });

    const state = useRestTimerStore.getState();
    expect(state.pausedRemainingMs).toBe(75_000);
    expect(state.duration).toBe(120);
    expect(state.remaining()).toBe(75);
    expect(scheduleTimerNotification).not.toHaveBeenCalled();
  });
});
