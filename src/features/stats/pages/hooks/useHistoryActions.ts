import { useNavigate } from 'react-router';
import { useTranslation } from 'react-i18next';
import { useQueryClient, type QueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { useAuthStore } from '@features/auth/stores/authStore';
import { useWorkoutStore } from '@features/workout/stores/workoutStore';
import { useRoutineStore } from '@features/routine/stores/routineStore';
import { buildTemplateFromWorkouts } from '@features/stats/utils/historyHelpers';
import { supabase } from '@shared/lib/supabase';
import { shareWorkoutImage } from '@shared/lib/shareImage';
import { formatDisplayDate } from '@shared/lib/formatDate';
import { onlyRepSets } from '@shared/lib/setShape';
import type { WorkoutWithSets } from '@shared/lib/types';
import { calculateSessionVolume } from '../../utils/progressionMetrics';

type HistoryQueryClient = Pick<QueryClient, 'invalidateQueries'>;

/**
 * Invalidaciones de caché tras borrar una serie.
 *
 * La secuencia (refetch explícitos primero, luego las tres claves con
 * `refetchType: 'all'`) es la que tenía `HistoryPage`; se conserva tal cual
 * porque de ella dependen los PR, el último peso por ejercicio y las gráficas.
 */
export function invalidateHistoryQueries(
  queryClient: HistoryQueryClient,
  refetch: { refetchSets: () => void; refetchWorkouts: () => void },
) {
  refetch.refetchSets();
  refetch.refetchWorkouts();
  void queryClient.invalidateQueries({ queryKey: ['lastExerciseSets'], refetchType: 'all' });
  void queryClient.invalidateQueries({ queryKey: ['personalRecords'], refetchType: 'all' });
  void queryClient.invalidateQueries({ queryKey: ['workoutsAndSets'], refetchType: 'all' });
}

interface HistoryActionsArgs {
  refetchSets: () => void;
  refetchWorkouts: () => void;
  /** Cierra el modal de borrado cuando el DELETE termina. */
  onDeleted: () => void;
}

export function useHistoryActions({ refetchSets, refetchWorkouts, onDeleted }: HistoryActionsArgs) {
  const navigate = useNavigate();
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const userId = useAuthStore((s) => s.user?.id);
  const repeatWorkout = useWorkoutStore((s) => s.repeatWorkout);
  const addRoutine = useRoutineStore((s) => s.addRoutine);
  const saveRoutinesToDb = useRoutineStore((s) => s.saveToDb);

  const handleRepeat = (workout: WorkoutWithSets) => {
    repeatWorkout(workout);
    navigate('/');
  };

  const handleSaveTemplate = (dayWorkouts: WorkoutWithSets[], label: string) => {
    const hasExercises = dayWorkouts.some((w) => w.sets.length > 0);
    if (!hasExercises) return;
    const name = `${t('history.template_prefix')} ${label}`;
    addRoutine(buildTemplateFromWorkouts(dayWorkouts, name));
    if (userId) void saveRoutinesToDb(userId);
    toast.success(t('history.template_saved'));
    navigate('/routines');
  };

  const handleShare = async (workout: WorkoutWithSets) => {
    const uniqueExercises = [...new Set(workout.sets.map((s) => s.exercise?.name))].length;
    const volume = calculateSessionVolume(onlyRepSets(workout.sets));
    const success = await shareWorkoutImage({
      exerciseCount: uniqueExercises,
      totalSets: workout.sets.length,
      totalVolume: volume,
      date: formatDisplayDate(workout.started_at ?? ''),
    });
    if (success) toast.success(t('history.shared_msg'));
    else toast.error('Error');
  };

  const handleDeleteSet = async (id: string) => {
    await supabase.from('workout_sets').delete().eq('id', id);
    if (userId) {
      invalidateHistoryQueries(queryClient, { refetchSets, refetchWorkouts });
    }
    onDeleted();
  };

  return { handleRepeat, handleSaveTemplate, handleShare, handleDeleteSet };
}
