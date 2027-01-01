// @vitest-environment jsdom
import '@testing-library/jest-dom/vitest';
import { cleanup, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const start = vi.fn();
let restDuration = 90;

vi.mock('@features/workout/stores/restTimerStore', () => ({
  useRestTimerStore: { getState: () => ({ start }) },
}));

vi.mock('@shared/stores/settingsStore', () => ({
  useSettingsStore: { getState: () => ({ restDuration }) },
}));

vi.mock('react-i18next', () => ({
  useTranslation: () => ({
    t: (k: string, p?: Record<string, unknown>) => {
      const plantillas: Record<string, string> = {
        'routine.superset_round': 'Ronda {{n}} de {{total}}',
        'routine.superset_mark_set': 'Marcar la serie {{n}} de {{exercise}}',
        'routine.superset_set_done': 'Hecha',
        'routine.superset_all_done': 'Rondas completas',
      };
      const texto = plantillas[k] ?? k;
      return Object.entries(p ?? {}).reduce(
        (acc, [clave, valor]) => acc.replaceAll(`{{${clave}}}`, String(valor)),
        texto,
      );
    },
  }),
}));

import { SupersetRoundControl } from '../SupersetRoundControl';

const members = [
  { exerciseIndex: 0, name: 'Tríceps en polea', targetSets: 3 },
  { exerciseIndex: 1, name: 'Tríceps tras nuca', targetSets: 3 },
];

describe('SupersetRoundControl', () => {
  beforeEach(() => {
    start.mockClear();
    restDuration = 90;
  });

  afterEach(cleanup);

  it('no pinta nada con un solo ejercicio', () => {
    const { container } = render(<SupersetRoundControl members={[members[0]]} />);
    expect(container).toBeEmptyDOMElement();
  });

  it('empieza en la ronda 1 y marca en el orden en que se hacen', async () => {
    const user = userEvent.setup();
    render(<SupersetRoundControl members={members} />);

    expect(screen.getByText('Ronda 1 de 3')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Marcar la serie 1 de Tríceps en polea' }));

    // El primero queda hecho (y ya no se vuelve a marcar) y el segundo se
    // señaliza como el que toca dentro de la ronda.
    const primero = screen.getByRole('button', {
      name: 'Marcar la serie 1 de Tríceps en polea',
    });
    expect(primero).toBeDisabled();
    expect(primero).toHaveTextContent('Hecha');
    expect(
      screen.getByRole('button', { name: 'Marcar la serie 1 de Tríceps tras nuca' }),
    ).toBeEnabled();
  });

  it('el descanso empieza al cerrar la ronda, no entre los dos ejercicios', async () => {
    const user = userEvent.setup();
    const onRoundComplete = vi.fn();
    render(<SupersetRoundControl members={members} onRoundComplete={onRoundComplete} />);

    await user.click(screen.getByRole('button', { name: 'Marcar la serie 1 de Tríceps en polea' }));
    expect(start).not.toHaveBeenCalled();

    await user.click(
      screen.getByRole('button', { name: 'Marcar la serie 1 de Tríceps tras nuca' }),
    );
    expect(start).toHaveBeenCalledTimes(1);
    expect(start).toHaveBeenCalledWith(90);
    expect(onRoundComplete).toHaveBeenCalledWith(1);
    // Y la siguiente ronda vuelve a empezar en el primero.
    expect(screen.getByText('Ronda 2 de 3')).toBeInTheDocument();
  });

  it('sin descanso configurado no arranca el temporizador', async () => {
    restDuration = 0;
    const user = userEvent.setup();
    render(<SupersetRoundControl members={members} />);

    await user.click(screen.getByRole('button', { name: 'Marcar la serie 1 de Tríceps en polea' }));
    await user.click(
      screen.getByRole('button', { name: 'Marcar la serie 1 de Tríceps tras nuca' }),
    );

    expect(start).not.toHaveBeenCalled();
  });

  it('avisa cuando se completan todas las rondas previstas', async () => {
    const user = userEvent.setup();
    const cortas = [
      { exerciseIndex: 0, name: 'A', targetSets: 1 },
      { exerciseIndex: 1, name: 'B', targetSets: 1 },
    ];
    render(<SupersetRoundControl members={cortas} />);

    await user.click(screen.getByRole('button', { name: 'Marcar la serie 1 de A' }));
    await user.click(screen.getByRole('button', { name: 'Marcar la serie 1 de B' }));

    expect(screen.getByText('Rondas completas')).toBeInTheDocument();
  });
});
