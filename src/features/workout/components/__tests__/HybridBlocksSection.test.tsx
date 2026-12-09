// @vitest-environment jsdom
import '@testing-library/jest-dom/vitest';
import { cleanup, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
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

const appendSets = vi.hoisted(() => vi.fn());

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
vi.mock('../../stores/workoutStore', () => ({
  useWorkoutStore: { getState: () => ({ appendSets }) },
}));

import { HybridBlocksSection } from '../HybridBlocksSection';
import { useHybridTimerStore } from '../../stores/hybridTimerStore';

const clock = (now: number) => ({ now, mono: now });

beforeEach(() => {
  vi.clearAllMocks();
  localStorage.clear();
  useHybridTimerStore.getState().clearPersistedState();
});

afterEach(() => {
  cleanup();
});

describe('HybridBlocksSection', () => {
  it('un bloque terminado con resultados ofrece guardarlos como series', async () => {
    useHybridTimerStore
      .getState()
      .startBlock({ type: 'timed_test', workSeconds: 10 }, { id: 'b1', clock: clock(1_000) });
    useHybridTimerStore.getState().tick(clock(12_000));

    const user = userEvent.setup();
    render(<HybridBlocksSection />);

    expect(screen.getByText(t('workout.hybrid.type_timed_test'))).toBeInTheDocument();
    expect(screen.getByText(t('workout.hybrid.finished'))).toBeInTheDocument();

    const save = screen.getByRole('button', { name: t('workout.hybrid.save_sets', { count: 1 }) });
    await user.click(save);

    expect(appendSets).toHaveBeenCalledTimes(1);
    const rows = appendSets.mock.calls[0]?.[0] as Array<Record<string, unknown>>;
    expect(rows).toHaveLength(1);
    expect(rows[0]).toMatchObject({
      blockType: 'timed_test',
      blockIndex: 0,
      roundIndex: 1,
      completed: true,
      autofilled: false,
    });
    expect(rows[0]?.durationSeconds).toBe('10');
    expect(screen.getByText(t('workout.hybrid.saved'))).toBeInTheDocument();
    // Un segundo toque no vuelve a duplicar las series.
    expect(screen.queryByRole('button', { name: /Guardar/ })).not.toBeInTheDocument();
  });

  it('un bloque terminado sin trabajo no ofrece guardar nada', () => {
    useHybridTimerStore.getState().startBlock(
      {
        type: 'circuit',
        rounds: 3,
        stations: [{ name: 'Remo', durationSeconds: 10 }],
      },
      { id: 'b1', clock: clock(1_000) },
    );
    // Salto grande: cruza varios pasos y termina sin inventar resultados.
    useHybridTimerStore.getState().tick(clock(100_000));

    render(<HybridBlocksSection />);

    expect(screen.getByText(t('workout.hybrid.no_results'))).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Guardar/ })).not.toBeInTheDocument();
  });
});
