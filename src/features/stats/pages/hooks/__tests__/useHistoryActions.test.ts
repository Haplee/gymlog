// @vitest-environment jsdom
import type { ReactNode } from 'react';
import { createElement } from 'react';
import { act, renderHook } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { WorkoutWithSets } from '@shared/lib/types';
import { formatDisplayDate } from '@shared/lib/formatDate';
import { invalidateHistoryQueries, useHistoryActions } from '../useHistoryActions';
const mocks = vi.hoisted(() => ({
  navigate: vi.fn(),
  repeatWorkout: vi.fn(),
  addRoutine: vi.fn(),
  saveToDb: vi.fn(),
  share: vi.fn(),
  toastSuccess: vi.fn(),
  toastError: vi.fn(),
  from: vi.fn(),
  deleteEq: vi.fn(),
}));
vi.mock('react-router', () => ({ useNavigate: () => mocks.navigate }));
vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (k: string) => k }) }));
vi.mock('sonner', () => ({ toast: { success: mocks.toastSuccess, error: mocks.toastError } }));
vi.mock('@features/auth/stores/authStore', () => ({
  useAuthStore: (selector: (s: { user: { id: string } }) => unknown) =>
    selector({ user: { id: 'u1' } }),
}));
vi.mock('@features/workout/stores/workoutStore', () => ({
  useWorkoutStore: (selector: (s: { repeatWorkout: typeof mocks.repeatWorkout }) => unknown) =>
    selector({ repeatWorkout: mocks.repeatWorkout }),
}));
vi.mock('@features/routine/stores/routineStore', () => ({
  useRoutineStore: (
    selector: (s: {
      addRoutine: typeof mocks.addRoutine;
      saveToDb: typeof mocks.saveToDb;
    }) => unknown,
  ) => selector({ addRoutine: mocks.addRoutine, saveToDb: mocks.saveToDb }),
}));
vi.mock('@shared/lib/shareImage', () => ({ shareWorkoutImage: mocks.share }));
vi.mock('@shared/lib/supabase', () => ({ supabase: { from: mocks.from } }));
const workout = {
  id: 'w1',
  started_at: '2026-01-05T10:00:00',
  sets: [
    { id: 's1', exercise: { name: 'Press banca' }, reps: 10, weight: 40 },
    { id: 's2', exercise: { name: 'Press banca' }, reps: 8, weight: 50 },
    { id: 's3', exercise: { name: 'Plancha' }, reps: null, duration_seconds: 30, weight: 0 },
  ],
} as unknown as WorkoutWithSets;
function setup() {
  const refetchSets = vi.fn();
  const refetchWorkouts = vi.fn();
  const onDeleted = vi.fn();
  const client = new QueryClient();
  const invalidate = vi.spyOn(client, 'invalidateQueries').mockResolvedValue(undefined);
  const wrapper = ({ children }: { children: ReactNode }) =>
    createElement(QueryClientProvider, { client }, children);
  const { result } = renderHook(
    () => useHistoryActions({ refetchSets, refetchWorkouts, onDeleted }),
    { wrapper },
  );
  return { result, refetchSets, refetchWorkouts, onDeleted, invalidate };
}
describe('invalidateHistoryQueries', () => {
  it('refresca primero y luego invalida las tres claves en orden, con refetchType all', () => {
    const calls: { step: string; arg?: unknown }[] = [];
    const queryClient = {
      invalidateQueries: (arg: unknown) => {
        calls.push({ step: 'invalidate', arg });
        return Promise.resolve();
      },
    } as unknown as Parameters<typeof invalidateHistoryQueries>[0];
    invalidateHistoryQueries(queryClient, {
      refetchSets: () => void calls.push({ step: 'refetchSets' }),
      refetchWorkouts: () => void calls.push({ step: 'refetchWorkouts' }),
    });
    expect(calls.map((c) => c.step)).toEqual([
      'refetchSets',
      'refetchWorkouts',
      'invalidate',
      'invalidate',
      'invalidate',
    ]);
    expect(calls.filter((c) => c.step === 'invalidate').map((c) => c.arg)).toEqual([
      { queryKey: ['lastExerciseSets'], refetchType: 'all' },
      { queryKey: ['personalRecords'], refetchType: 'all' },
      { queryKey: ['workoutsAndSets'], refetchType: 'all' },
    ]);
  });
});
describe('useHistoryActions', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.deleteEq.mockResolvedValue({ error: null });
    mocks.from.mockReturnValue({ delete: () => ({ eq: mocks.deleteEq }) });
  });
  it('borra una serie y cierra el modal después de invalidar', async () => {
    const { result, refetchSets, refetchWorkouts, onDeleted, invalidate } = setup();
    await act(async () => {
      await result.current.handleDeleteSet('set-1');
    });
    expect(mocks.from).toHaveBeenCalledWith('workout_sets');
    expect(mocks.deleteEq).toHaveBeenCalledWith('id', 'set-1');
    expect(refetchSets).toHaveBeenCalledTimes(1);
    expect(refetchWorkouts).toHaveBeenCalledTimes(1);
    expect(invalidate.mock.calls.map(([arg]) => arg)).toEqual([
      { queryKey: ['lastExerciseSets'], refetchType: 'all' },
      { queryKey: ['personalRecords'], refetchType: 'all' },
      { queryKey: ['workoutsAndSets'], refetchType: 'all' },
    ]);
    expect(onDeleted).toHaveBeenCalledTimes(1);
  });
  it('repetir un entreno lo carga y vuelve a la pantalla de entreno', () => {
    const { result } = setup();
    act(() => result.current.handleRepeat(workout));
    expect(mocks.repeatWorkout).toHaveBeenCalledWith(workout);
    expect(mocks.navigate).toHaveBeenCalledWith('/');
  });
  it('comparte con ejercicios únicos, series totales y volumen solo de repeticiones', async () => {
    mocks.share.mockResolvedValue(true);
    const { result } = setup();
    await act(async () => {
      await result.current.handleShare(workout);
    });
    expect(mocks.share).toHaveBeenCalledWith({
      exerciseCount: 2,
      totalSets: 3,
      totalVolume: 800,
      date: formatDisplayDate('2026-01-05T10:00:00'),
    });
    expect(mocks.toastSuccess).toHaveBeenCalledWith('history.shared_msg');
  });
  it('avisa con el mensaje de error si compartir falla', async () => {
    mocks.share.mockResolvedValue(false);
    const { result } = setup();
    await act(async () => {
      await result.current.handleShare(workout);
    });
    expect(mocks.toastError).toHaveBeenCalledWith('Error');
  });
  it('guarda la plantilla del día y navega a rutinas', () => {
    const { result } = setup();
    act(() => result.current.handleSaveTemplate([workout], 'lunes'));
    expect(mocks.addRoutine).toHaveBeenCalledTimes(1);
    expect(mocks.addRoutine.mock.calls[0][0]).toMatchObject({
      name: 'history.template_prefix lunes',
      isCustom: true,
    });
    expect(mocks.saveToDb).toHaveBeenCalledWith('u1');
    expect(mocks.toastSuccess).toHaveBeenCalledWith('history.template_saved');
    expect(mocks.navigate).toHaveBeenCalledWith('/routines');
  });
  it('no guarda una plantilla de un día sin series', () => {
    const { result } = setup();
    const empty = { ...workout, sets: [] } as unknown as WorkoutWithSets;
    act(() => result.current.handleSaveTemplate([empty], 'lunes'));
    expect(mocks.addRoutine).not.toHaveBeenCalled();
    expect(mocks.navigate).not.toHaveBeenCalled();
  });
});
