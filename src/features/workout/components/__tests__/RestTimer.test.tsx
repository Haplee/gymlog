// @vitest-environment jsdom
import '@testing-library/jest-dom/vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { RestTimer } from '../RestTimer';
import { useRestTimerStore } from '../../stores/restTimerStore';
import { resources } from '@shared/lib/i18n/resources';

const ES = resources.es.translation as unknown as Record<string, unknown>;

function t(k: string, params?: Record<string, string | number>): string {
  const valor = k
    .split('.')
    .reduce<unknown>((nodo, parte) => (nodo as Record<string, unknown> | undefined)?.[parte], ES);
  const texto = typeof valor === 'string' ? valor : k;
  return Object.entries(params ?? {}).reduce(
    (t2, [clave, valor2]) => t2.replaceAll(`{{${clave}}}`, String(valor2)),
    texto,
  );
}

vi.mock('react-i18next', () => ({
  useTranslation: () => ({ t: (k: string, p?: Record<string, string | number>) => t(k, p) }),
}));

vi.mock('@shared/hooks/useVisibilityPausedInterval', () => ({
  useVisibilityPausedInterval: vi.fn(),
}));

vi.mock('@shared/lib/haptics', () => ({
  impact: vi.fn(),
  ImpactStyle: { Heavy: 'heavy', Light: 'light', Medium: 'medium' },
  timerDone: vi.fn(),
  notificationHaptic: vi.fn(),
  NotificationType: { Success: 'success' },
}));

vi.mock('@shared/lib/alarm', () => ({
  playTimerComplete: vi.fn(),
  resumeIfRinging: vi.fn(),
}));

const { setRestDurationForExercise, setRestAutoStart } = vi.hoisted(() => ({
  setRestDurationForExercise: vi.fn(),
  setRestAutoStart: vi.fn(),
}));

vi.mock('@shared/stores/settingsStore', () => {
  const settings = {
    restAutoStart: true,
    sound: true,
    setRestDurationForExercise,
  };
  return {
    useSettingsStore: Object.assign(
      (selector: (s: typeof settings) => unknown) => selector(settings),
      { getState: () => ({ setRestAutoStart }) },
    ),
  };
});

function setRunning(): void {
  useRestTimerStore.setState({
    endTime: Date.now() + 90_000,
    duration: 90,
    isRunning: true,
    alarmRinging: false,
    pausedRemainingMs: null,
  });
}

describe('RestTimer', () => {
  beforeEach(() => {
    setRunning();
  });

  afterEach(() => cleanup());

  it('no anida botones y deja visibles los controles del descanso', () => {
    render(<RestTimer />);

    for (const button of screen.getAllByRole('button')) {
      expect(button.querySelector('button')).toBeNull();
    }

    expect(screen.getByRole('button', { name: 'Pausar descanso' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: '−30s' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: '+30s' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Saltar descanso' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Cerrar' })).toBeInTheDocument();
  });

  it('cambia a reanudar cuando el descanso está pausado', () => {
    useRestTimerStore.setState({
      endTime: null,
      duration: 90,
      isRunning: false,
      pausedRemainingMs: 45_000,
    });

    render(<RestTimer />);

    expect(screen.getByRole('button', { name: 'Reanudar descanso' })).toBeInTheDocument();
    expect(screen.getByText('00:45')).toBeInTheDocument();
  });

  it('el aviso de descanso terminado pinta textos traducidos, no las claves crudas', () => {
    // El overlay de alarma usaba `workout.rest_complete` y `common.dismiss`,
    // que no existen en los recursos: en el móvil salían las claves literales.
    useRestTimerStore.setState({
      endTime: Date.now(),
      duration: 90,
      isRunning: false,
      alarmRinging: true,
      pausedRemainingMs: null,
    });

    render(<RestTimer />);

    expect(screen.getByRole('alert')).toBeInTheDocument();
    expect(screen.getByText('¡Descanso terminado!')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Detener' })).toBeInTheDocument();
    expect(screen.queryByText('workout.rest_complete')).not.toBeInTheDocument();
    expect(screen.queryByText('common.dismiss')).not.toBeInTheDocument();
  });
});
