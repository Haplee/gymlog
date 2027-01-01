// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

vi.mock('@capacitor/core', () => ({
  Capacitor: { isNativePlatform: () => false },
}));

import { startAlarm, stopAlarm, ALARM_AUTO_STOP_MS } from '../alarm';

describe('startAlarm', () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });

  afterEach(() => {
    stopAlarm();
    vi.useRealTimers();
  });

  it('se apaga sola y avisa a quien la armó', () => {
    const onAutoStop = vi.fn();
    startAlarm({ sound: false, haptics: false, onAutoStop });

    expect(onAutoStop).not.toHaveBeenCalled();
    vi.advanceTimersByTime(ALARM_AUTO_STOP_MS);

    // Un aviso que no para solo se termina convirtiendo en ruido: a los 15 s
    // se apaga y le dice al store que retire la pantalla de alerta.
    expect(onAutoStop).toHaveBeenCalledTimes(1);
  });

  it('no la apaga sola antes de tiempo', () => {
    const onAutoStop = vi.fn();
    startAlarm({ sound: false, haptics: false, onAutoStop });

    vi.advanceTimersByTime(ALARM_AUTO_STOP_MS - 1000);
    expect(onAutoStop).not.toHaveBeenCalled();
  });

  it('pararla a mano cancela el corte automático', () => {
    const onAutoStop = vi.fn();
    startAlarm({ sound: false, haptics: false, onAutoStop });
    stopAlarm();

    vi.advanceTimersByTime(ALARM_AUTO_STOP_MS * 2);
    expect(onAutoStop).not.toHaveBeenCalled();
  });

  it('llamarla dos veces no duplica la alarma', () => {
    const onAutoStop = vi.fn();
    startAlarm({ sound: false, haptics: false, onAutoStop });
    startAlarm({ sound: false, haptics: false, onAutoStop });

    vi.advanceTimersByTime(ALARM_AUTO_STOP_MS);
    expect(onAutoStop).toHaveBeenCalledTimes(1);
  });
});
