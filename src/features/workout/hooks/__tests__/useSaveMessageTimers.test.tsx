// @vitest-environment jsdom
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { renderHook } from '@testing-library/react';
import { useSaveMessageTimers } from '../useSaveMessageTimers';

describe('useSaveMessageTimers', () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('limpia mensaje y estado de éxito en sus plazos', () => {
    const clearMessage = vi.fn();
    const clearSuccess = vi.fn();
    const { result } = renderHook(() => useSaveMessageTimers(clearMessage, clearSuccess));

    result.current.schedule();
    vi.advanceTimersByTime(300);
    expect(clearSuccess).toHaveBeenCalledTimes(1);
    expect(clearMessage).not.toHaveBeenCalled();

    vi.advanceTimersByTime(2200);
    expect(clearMessage).toHaveBeenCalledTimes(1);
  });

  it('reprogramar cancela los temporizadores del guardado anterior', () => {
    const clearMessage = vi.fn();
    const clearSuccess = vi.fn();
    const { result } = renderHook(() => useSaveMessageTimers(clearMessage, clearSuccess));

    result.current.schedule();
    vi.advanceTimersByTime(100);
    result.current.schedule();
    vi.advanceTimersByTime(300);

    // Solo dispara la segunda tanda; la primera quedó cancelada.
    expect(clearSuccess).toHaveBeenCalledTimes(1);
  });

  it('al desmontar no dispara callbacks pendientes', () => {
    const clearMessage = vi.fn();
    const clearSuccess = vi.fn();
    const { result, unmount } = renderHook(() => useSaveMessageTimers(clearMessage, clearSuccess));

    result.current.schedule();
    unmount();
    vi.advanceTimersByTime(5000);

    expect(clearMessage).not.toHaveBeenCalled();
    expect(clearSuccess).not.toHaveBeenCalled();
  });
});
