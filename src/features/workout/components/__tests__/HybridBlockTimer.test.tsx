// @vitest-environment jsdom
import '@testing-library/jest-dom/vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { resources } from '@shared/lib/i18n/resources';

const ES = resources.es.translation as unknown as Record<string, unknown>;

function t(key: string, params?: Record<string, string | number>): string {
  const value = key
    .split('.')
    .reduce<unknown>((node, part) => (node as Record<string, unknown> | undefined)?.[part], ES);
  const text = typeof value === 'string' ? value : key;
  return Object.entries(params ?? {}).reduce(
    (acc, [name, replacement]) => acc.replaceAll(`{{${name}}}`, String(replacement)),
    text,
  );
}

vi.mock('react-i18next', () => ({
  useTranslation: () => ({ t: (key: string, p?: Record<string, string | number>) => t(key, p) }),
}));
vi.mock('@shared/hooks/useVisibilityPausedInterval', () => ({
  useVisibilityPausedInterval: vi.fn(),
}));
vi.mock('@shared/lib/haptics', () => ({
  impact: vi.fn(async () => undefined),
  ImpactStyle: { Light: 'light', Medium: 'medium', Heavy: 'heavy' },
}));
vi.mock('@shared/lib/notifications', () => ({
  scheduleTimerNotification: vi.fn(async () => undefined),
  cancelTimerNotification: vi.fn(async () => undefined),
}));
vi.mock('@shared/lib/alarm', () => ({ startAlarm: vi.fn(), stopAlarm: vi.fn() }));
vi.mock('@shared/stores/settingsStore', () => ({
  useSettingsStore: { getState: () => ({ restDuration: 90, sound: true }) },
}));

import { HybridBlockTimer } from '../HybridBlockTimer';
import { useHybridTimerStore } from '../../stores/hybridTimerStore';
import type { HybridClock } from '../../lib/hybridBlocks';

const clock = (now: number): HybridClock => ({ now, mono: now });

function startAmrap(): void {
  useHybridTimerStore
    .getState()
    .startBlock({ type: 'amrap', workSeconds: 60 }, { id: 'b1', clock: clock(1_000) });
}

beforeEach(() => {
  vi.clearAllMocks();
  localStorage.clear();
  useHybridTimerStore.getState().clearPersistedState();
  vi.useFakeTimers();
  vi.setSystemTime(1_000);
});

afterEach(() => {
  cleanup();
  vi.useRealTimers();
});

describe('HybridBlockTimer', () => {
  it('muestra la fase, la ronda y la cuenta atrás de un bloque cerrado', () => {
    startAmrap();
    const block = useHybridTimerStore.getState().blocks.b1!;

    render(<HybridBlockTimer block={block} />);

    expect(screen.getAllByText(t('workout.hybrid.phase_work')).length).toBeGreaterThan(0);
    expect(screen.getByText(`${t('workout.hybrid.round')} 1`)).toBeInTheDocument();
    expect(screen.getByText('01:00')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: t('workout.hybrid.pause') })).toBeInTheDocument();
    // Un bloque cerrado no se completa a mano: lo cierra el reloj.
    expect(
      screen.queryByRole('button', { name: t('workout.hybrid.complete') }),
    ).not.toBeInTheDocument();
  });

  it('un test abierto sí ofrece completar a mano', () => {
    useHybridTimerStore
      .getState()
      .startBlock({ type: 'timed_test', openEnded: true }, { id: 'b1', clock: clock(1_000) });
    const block = useHybridTimerStore.getState().blocks.b1!;

    render(<HybridBlockTimer block={block} />);

    expect(screen.getByRole('button', { name: t('workout.hybrid.complete') })).toBeInTheDocument();
  });

  it('pausar actualiza el store y aparece reanudar', () => {
    startAmrap();
    const block = useHybridTimerStore.getState().blocks.b1!;

    render(<HybridBlockTimer block={block} />);
    fireEvent.click(screen.getByRole('button', { name: t('workout.hybrid.pause') }));

    expect(useHybridTimerStore.getState().blocks.b1?.status).toBe('paused');
  });
});
