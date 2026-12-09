import { useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { fetchRecentSets } from '@shared/api/queries';
import type { HistoryView } from '../history/types';

/**
 * Estado de la barra de filtros y datos de la vista «Series».
 *
 * La query vive aquí porque `view` también: solo se pide al abrir la pestaña
 * de series (`enabled`), igual que hacía la página. Así el skeleton inicial y
 * la vista «Todo» no pagan una segunda consulta pesada.
 */
export function useHistoryFilters(userId: string | undefined) {
  const [view, setView] = useState<HistoryView>('all');
  const [filterExercise, setFilterExercise] = useState('');
  const [searchText, setSearchText] = useState('');

  const {
    data: recentSets = [],
    isLoading: loadingSets,
    refetch: refetchSets,
  } = useQuery({
    queryKey: ['recentSets', userId],
    queryFn: () => fetchRecentSets(userId ?? ''),
    // Solo se necesita en la vista "Series": no bloquear la carga inicial (vista
    // "Todo") con una segunda query pesada de sets.
    enabled: !!userId && view === 'sets',
  });

  const exercises = useMemo(
    () => [...new Set(recentSets.map((s) => s.exercise?.name).filter(Boolean))],
    [recentSets],
  );

  const filteredSets = useMemo(() => {
    const search = searchText.trim().toLowerCase();
    return recentSets
      .filter((s) => !filterExercise || s.exercise?.name === filterExercise)
      .filter((s) => {
        if (!search) return true;
        const name = s.exercise?.name?.toLowerCase() ?? '';
        const notes = s.notes?.toLowerCase() ?? '';
        return name.includes(search) || notes.includes(search);
      })
      .sort(
        (a, b) =>
          new Date(b.workout?.started_at ?? '').getTime() -
          new Date(a.workout?.started_at ?? '').getTime(),
      );
  }, [recentSets, filterExercise, searchText]);

  return {
    view,
    setView,
    filterExercise,
    setFilterExercise,
    searchText,
    setSearchText,
    exercises,
    filteredSets,
    recentSets,
    loadingSets,
    refetchSets,
  };
}
