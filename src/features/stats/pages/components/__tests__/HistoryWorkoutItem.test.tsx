// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { ExerciseRow } from '@features/stats/components/HistoryRows';
import type { WorkoutSetWithDetails, WorkoutWithSets } from '@shared/lib/types';
import { HistoryWorkoutItem } from '../HistoryTimelineItem/HistoryWorkoutItem';

vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (k: string) => k }) }));

afterEach(cleanup);

const makeSet = (id: string, setNum: number, reps: number, weight: number): WorkoutSetWithDetails =>
  ({
    id,
    set_num: setNum,
    reps,
    weight,
    duration_seconds: null,
    rpe: null,
    is_warmup: false,
    set_type: 'normal',
    notes: null,
    exercise: { name: 'Press banca', load_type: 'external' },
    workout: { started_at: '2026-01-05T18:30:00' },
  }) as unknown as WorkoutSetWithDetails;

const workout = {
  id: 'w1',
  started_at: '2026-01-05T18:30:00',
  sets: [makeSet('s1', 1, 10, 40), makeSet('s2', 2, 8, 50)],
  rating: null,
  notes: null,
} as unknown as WorkoutWithSets;

const handlers = () => ({
  onEdit: vi.fn(),
  onRepeat: vi.fn(),
  onShare: vi.fn(),
});

describe('HistoryWorkoutItem', () => {
  it('en timeline pinta hora, insignia de fuerza, resumen y acciones sin <video>', () => {
    const props = handlers();
    const { container } = render(
      <HistoryWorkoutItem workout={workout} variant="timeline" {...props} />,
    );

    const time = new Date(workout.started_at ?? '').toLocaleTimeString([], {
      hour: '2-digit',
      minute: '2-digit',
    });
    expect(screen.getByText(time)).toBeTruthy();
    expect(screen.getByText('stats.strength_badge')).toBeTruthy();
    expect(screen.getByText('history.edit')).toBeTruthy();
    expect(screen.getByText('history.repeat')).toBeTruthy();
    expect(screen.getByText('history.share')).toBeTruthy();
    expect(container.querySelector('video')).toBeNull();

    fireEvent.click(screen.getByText('history.repeat'));
    fireEvent.click(screen.getByText('history.edit'));
    fireEvent.click(screen.getByText('history.share'));
    expect(props.onRepeat).toHaveBeenCalledWith(workout);
    expect(props.onEdit).toHaveBeenCalledWith(workout);
    expect(props.onShare).toHaveBeenCalledWith(workout);
  });

  it('en agrupado no repite la insignia de fuerza ni la tarjeta exterior', () => {
    const props = handlers();
    const { container } = render(
      <HistoryWorkoutItem workout={workout} variant="grouped" {...props} />,
    );

    expect(screen.queryByText('stats.strength_badge')).toBeNull();
    const root = container.firstElementChild as HTMLElement;
    expect(root.className).toContain('border-b');
    expect(root.className).not.toContain('shadow-card');
  });
});

describe('ExerciseRow', () => {
  it('la papelera de la cabecera del grupo borra solo la primera serie', () => {
    const onDelete = vi.fn();
    // Desordenadas a propósito: el contrato es la primera por `set_num`.
    const sets = [makeSet('s2', 2, 8, 50), makeSet('s1', 1, 10, 40)];
    const { container } = render(
      <ExerciseRow exercise="Press banca" sets={sets} onDelete={onDelete} />,
    );

    const firstButton = container.querySelector('button');
    expect(firstButton).not.toBeNull();
    fireEvent.click(firstButton as HTMLButtonElement);

    expect(onDelete).toHaveBeenCalledTimes(1);
    expect(onDelete).toHaveBeenCalledWith('s1');
    expect(onDelete).not.toHaveBeenCalledWith('s2');
  });
});
