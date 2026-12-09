import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useAuthStore } from '@features/auth/stores/authStore';
import { supabase } from '@shared/lib/supabase';
import type { BilboCycleInit, BilboRecord } from '@shared/lib/types';
import {
  getOrInitBilboCycle,
  proposeNextBilboWeight,
  updateBilboIncrement,
  resetBilboCycle,
  updateBilboCycleStatus,
} from '@shared/api/queries';

/** Keys para react-query */
const BILBO_KEYS = {
  cycle: (userId: string | undefined, exerciseId: string | undefined) =>
    ['bilboCycle', userId, exerciseId] as const,
  allCycles: (userId: string | undefined) => ['bilboCycles', userId] as const,
};

/**
 * Hook para obtener/inicializar el ciclo Bilbo de un ejercicio.
 * Devuelve el estado actual y funciones para proponer siguiente peso, cambiar incremento, reiniciar.
 */
export function useBilboCycle(exerciseId: string | undefined, known1RM: number | null = null) {
  const user = useAuthStore((s) => s.user);
  const userId = user?.id;
  const queryClient = useQueryClient();

  // Query: obtener ciclo (o inicializar si no existe)
  const {
    data: cycle,
    isLoading,
    error,
    refetch,
  } = useQuery({
    queryKey: BILBO_KEYS.cycle(userId, exerciseId),
    queryFn: () => getOrInitBilboCycle(userId!, exerciseId!, known1RM),
    enabled: !!userId && !!exerciseId,
    staleTime: 5 * 60 * 1000, // 5 min
    gcTime: 10 * 60 * 1000,
  });

  // Mutation: proponer siguiente peso tras completar Serie Bilbo
  const proposeNext = useMutation({
    mutationFn: ({ reps, weight }: { reps: number; weight: number }) =>
      proposeNextBilboWeight(userId!, exerciseId!, reps, weight),
    onSuccess: (proposal) => {
      if (proposal?.should_advance) {
        // Invalidar ciclo para que refetch traiga el nuevo peso
        queryClient.invalidateQueries({ queryKey: BILBO_KEYS.cycle(userId, exerciseId) });
      }
    },
  });

  // Mutation: cambiar incremento kg
  const setIncrement = useMutation({
    mutationFn: (incrementKg: number) => updateBilboIncrement(userId!, exerciseId!, incrementKg),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: BILBO_KEYS.cycle(userId, exerciseId) });
    },
  });

  // Mutation: reiniciar ciclo
  const resetCycle = useMutation({
    mutationFn: () => resetBilboCycle(userId!, exerciseId!),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: BILBO_KEYS.cycle(userId, exerciseId) });
    },
  });

  // Helpers computados
  const isNewCycle = cycle?.is_new_cycle ?? true;
  const currentWeight = cycle?.current_weight ?? 0;
  const incrementKg = cycle?.increment_kg ?? 2.5;
  const cycleRepsMax = cycle?.cycle_reps_max ?? 0;
  const recordsHistory = cycle?.records_history ?? [];
  const suggestedStartWeight = cycle?.suggested_start_weight ?? currentWeight;
  const status = cycle?.status ?? 'active';

  // Mutation: actualizar estado del ciclo (reactivar/completar)
  const setStatus = useMutation({
    mutationFn: (newStatus: 'active' | 'completed') =>
      updateBilboCycleStatus(userId!, exerciseId!, newStatus),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: BILBO_KEYS.cycle(userId, exerciseId) });
    },
  });

  return {
    // Estado
    cycle: cycle as BilboCycleInit | null,
    isLoading,
    error,
    isNewCycle,
    currentWeight,
    incrementKg,
    cycleRepsMax,
    recordsHistory,
    suggestedStartWeight,
    status,
    isCompleted: status === 'completed',

    // Acciones
    proposeNextWeight: proposeNext.mutateAsync,
    setIncrement: setIncrement.mutateAsync,
    resetCycle: resetCycle.mutateAsync,
    setStatus: setStatus.mutateAsync,
    refetch,

    // Estados de mutaciones
    isProposing: proposeNext.isPending,
    isSettingIncrement: setIncrement.isPending,
    isResetting: resetCycle.isPending,
    isSettingStatus: setStatus.isPending,
  };
}

/** Hook para obtener todos los ciclos Bilbo del usuario (para dashboard/resumen) */
export function useAllBilboCycles() {
  const user = useAuthStore((s) => s.user);
  const userId = user?.id;

  return useQuery({
    queryKey: BILBO_KEYS.allCycles(userId),
    queryFn: async () => {
      if (!userId) return [];
      const { data, error } = await supabase.from('bilbo_cycles').select('*').eq('user_id', userId);
      if (error) throw error;
      return (
        (data as {
          id: string;
          user_id: string;
          exercise_id: string;
          current_weight: number;
          increment_kg: number;
          cycle_reps_max: number;
          cycle_started_at: string;
          status: 'active' | 'completed';
          records_history: BilboRecord[];
          created_at: string;
          updated_at: string;
        }[]) ?? []
      );
    },
    enabled: !!userId,
    staleTime: 5 * 60 * 1000,
  });
}
