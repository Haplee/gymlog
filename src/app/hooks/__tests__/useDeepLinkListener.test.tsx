// @vitest-environment jsdom
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { renderHook } from '@testing-library/react';

const { addListenerMock, removeAllListenersMock, isNativeMock, setSessionMock } = vi.hoisted(
  () => ({
    addListenerMock: vi.fn(),
    removeAllListenersMock: vi.fn(),
    isNativeMock: vi.fn(() => true),
    setSessionMock: vi.fn(() => Promise.resolve({ error: null })),
  }),
);

vi.mock('@capacitor/app', () => ({
  App: { addListener: addListenerMock, removeAllListeners: removeAllListenersMock },
}));
vi.mock('@capacitor/core', () => ({ Capacitor: { isNativePlatform: isNativeMock } }));
vi.mock('@shared/lib/supabase', () => ({
  supabase: { auth: { setSession: setSessionMock } },
}));

import { useDeepLinkListener } from '../useDeepLinkListener';

function deferredListener() {
  const remove = vi.fn();
  let resolve!: (h: { remove: () => void }) => void;
  const promise = new Promise<{ remove: () => void }>((r) => {
    resolve = r;
  });
  addListenerMock.mockReturnValue(promise);
  return { remove, settle: () => resolve({ remove }) };
}

describe('useDeepLinkListener', () => {
  beforeEach(() => {
    addListenerMock.mockReset();
    removeAllListenersMock.mockReset();
    setSessionMock.mockClear();
    isNativeMock.mockReturnValue(true);
  });

  it('retira SOLO su listener con el handle, sin removeAllListeners', async () => {
    const { remove, settle } = deferredListener();
    const navigate = vi.fn();

    const { unmount } = renderHook(() => useDeepLinkListener(navigate));
    settle();
    await Promise.resolve();
    unmount();

    expect(remove).toHaveBeenCalledTimes(1);
    expect(removeAllListenersMock).not.toHaveBeenCalled();
  });

  it('si el handle resuelve después del desmontaje, se retira igualmente', async () => {
    const { remove, settle } = deferredListener();

    const { unmount } = renderHook(() => useDeepLinkListener(vi.fn()));
    unmount();
    settle();
    await Promise.resolve();

    expect(remove).toHaveBeenCalledTimes(1);
    expect(removeAllListenersMock).not.toHaveBeenCalled();
  });

  it('mantiene los shortcuts del deep link', async () => {
    const { settle } = deferredListener();
    const navigate = vi.fn();

    renderHook(() => useDeepLinkListener(navigate));
    settle();
    await Promise.resolve();

    addListenerMock.mock.calls[0][1]({ url: 'com.franvi.gymlog://history' });

    expect(navigate).toHaveBeenCalledWith('/history', { replace: true });
  });

  it('procesa el callback de auth con setSession', async () => {
    const { settle } = deferredListener();

    renderHook(() => useDeepLinkListener(vi.fn()));
    settle();
    await Promise.resolve();

    addListenerMock.mock.calls[0][1]({
      url: 'com.franvi.gymlog://auth/#access_token=abc&refresh_token=def',
    });

    expect(setSessionMock).toHaveBeenCalledWith({
      access_token: 'abc',
      refresh_token: 'def',
    });
  });

  it('no se suscribe en web', () => {
    isNativeMock.mockReturnValue(false);

    renderHook(() => useDeepLinkListener(vi.fn()));

    expect(addListenerMock).not.toHaveBeenCalled();
  });
});
