// @vitest-environment jsdom
//
// La píldora del descanso se monta ahora en dos pantallas (entrenamiento libre y
// sesión de rutina). Su contrato con quien la monta es justo el que se prueba
// aquí: **no dibuja nada si no hay descanso**, y cuando lo hay (running o paused)
// enseña la cuenta atrás y sus controles. Si dejara de devolver `null` en reposo,
// la sesión de rutina tendría una píldora fantasma debajo de cada tarjeta.
import '@testing-library/jest-dom/vitest';
import { render, screen, cleanup } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, afterEach, beforeEach, vi } from 'vitest';
import { RestTimerPill } from '../RestTimerPill';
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

// El mock se declara por fichero: el hoisting de `vi.mock` lo sube antes de
// importar el componente.
vi.mock('react-i18next', () => ({
  useTranslation: () => ({
    t: (k: string, p?: Record<string, string | number>) => t(k, p),
    i18n: { language: 'es' },
  }),
}));

vi.mock('@shared/hooks/useVisibilityPausedInterval', () => ({
  useVisibilityPausedInterval: vi.fn(),
}));

vi.mock('@shared/lib/haptics', () => ({
  impact: vi.fn(),
  ImpactStyle: { Heavy: 'heavy', Light: 'light', Medium: 'medium' },
}));

describe('RestTimerPill', () => {
  beforeEach(() => {
    useRestTimerStore.setState({
      endTime: null,
      duration: 90,
      isRunning: false,
      alarmRinging: false,
      pausedRemainingMs: null,
    });
  });

  afterEach(() => cleanup());

  it('no dibuja nada si no hay descanso en marcha ni en pausa', () => {
    const { container } = render(<RestTimerPill />);
    expect(container).toBeEmptyDOMElement();
  });

  it('enseña la cuenta atrás cuando el descanso corre', () => {
    useRestTimerStore.setState({
      endTime: Date.now() + 90_000,
      duration: 90,
      isRunning: true,
      pausedRemainingMs: null,
    });
    render(<RestTimerPill />);
    expect(screen.getByText('01:30')).toBeInTheDocument();
  });

  it('en los últimos segundos marca la cifra como urgente', () => {
    useRestTimerStore.setState({
      endTime: Date.now() + 5_000,
      duration: 90,
      isRunning: true,
      pausedRemainingMs: null,
    });
    render(<RestTimerPill />);
    // `00:05` cae dentro del tramo de aviso (>0 y <=10).
    expect(screen.getByText('00:05')).toHaveClass('text-error');
  });

  it('enseña la cuenta atrás cuando el descanso está en pausa', () => {
    useRestTimerStore.setState({
      endTime: null,
      duration: 90,
      isRunning: false,
      alarmRinging: false,
      pausedRemainingMs: 45_000,
    });
    render(<RestTimerPill />);
    expect(screen.getByText('00:45')).toBeInTheDocument();
  });

  it('en pausa muestra botón de Reanudar en los controles expandidos', async () => {
    const user = userEvent.setup();
    useRestTimerStore.setState({
      endTime: null,
      duration: 90,
      isRunning: false,
      alarmRinging: false,
      pausedRemainingMs: 45_000,
    });
    render(<RestTimerPill />);

    await user.click(screen.getByRole('button', { name: 'Descanso en pausa' }));
    expect(screen.getByRole('button', { name: 'Reanudar descanso' })).toBeInTheDocument();
  });

  it('despliega los controles y cierra el descanso cuando está corriendo', async () => {
    const user = userEvent.setup();
    useRestTimerStore.setState({
      endTime: Date.now() + 90_000,
      duration: 90,
      isRunning: true,
      pausedRemainingMs: null,
    });
    render(<RestTimerPill />);

    await user.click(screen.getByRole('button', { name: 'Descanso restante' }));
    expect(screen.getByRole('button', { name: '+30s' })).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Cerrar' }));
    expect(useRestTimerStore.getState().isRunning).toBe(false);
  });

  it('despliega los controles y cierra el descanso cuando está en pausa', async () => {
    const user = userEvent.setup();
    useRestTimerStore.setState({
      endTime: null,
      duration: 90,
      isRunning: false,
      alarmRinging: false,
      pausedRemainingMs: 45_000,
    });
    render(<RestTimerPill />);

    await user.click(screen.getByRole('button', { name: 'Descanso en pausa' }));
    expect(screen.getByRole('button', { name: 'Cerrar' })).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Cerrar' }));
    expect(useRestTimerStore.getState().isRunning).toBe(false);
    expect(useRestTimerStore.getState().pausedRemainingMs).toBeNull();
  });
});
