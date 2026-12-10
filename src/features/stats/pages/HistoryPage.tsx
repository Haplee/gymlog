import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Layout } from '@app/components/Layout';
import { useAuthStore } from '@features/auth/stores/authStore';
import { useCardioStore } from '@features/cardio/stores/cardioStore';
import { useHistoryTransfer } from '@features/stats/hooks/useHistoryTransfer';
import { HistoryFilters } from '@features/stats/components/HistoryFilters';
import { EditWorkoutModal } from '@features/stats/components/EditWorkoutModal';
import { HEALTH_SESSIONS_KEY, fetchHealthSessions } from '@features/wearables/api/wearablesQueries';
import { fetchWorkouts } from '@shared/api/queries';
import { useWeight } from '@shared/hooks/useWeight';
import type { WorkoutWithSets } from '@shared/lib/types';
import { useHistoryTimeline } from './hooks/useHistoryTimeline';
import { useHistoryFilters } from './hooks/useHistoryFilters';
import { useHistoryActions } from './hooks/useHistoryActions';
import { HistoryAllView } from './components/HistoryAllView';
import { HistoryCardioView } from './components/HistoryCardioView';
import { HistorySetsView } from './components/HistorySetsView';
import { HistoryWorkoutsView } from './components/HistoryWorkoutsView';
import { DeleteConfirmModal } from './components/HistoryModals/DeleteConfirmModal';
import { ImportConfirmModal } from './components/HistoryModals/ImportConfirmModal';

export function HistoryPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { formatVol } = useWeight();
  const user = useAuthStore((s) => s.user);
  const cardioSessions = useCardioStore((s) => s.sessions);
  const deleteCardioSession = useCardioStore((s) => s.deleteSession);
  const syncCardio = useCardioStore((s) => s.syncFromRemote);
  const filters = useHistoryFilters(user?.id);
  const [deleteId, setDeleteId] = useState<string | null>(null);
  const [editWorkout, setEditWorkout] = useState<WorkoutWithSets | null>(null);
  // Render incremental: limita los días montados y carga más al hacer scroll.
  const [visibleDays, setVisibleDays] = useState(12);
  const [sentinel, setSentinel] = useState<HTMLDivElement | null>(null);

  const {
    data: workouts = [],
    isLoading: loadingWorkouts,
    refetch: refetchWorkouts,
  } = useQuery({
    queryKey: ['workouts', user?.id],
    queryFn: () => fetchWorkouts(user?.id ?? ''),
    enabled: !!user?.id,
    // Evita datos cacheados obsoletos tras cambios de esquema/RPC (p.ej. migración
    // Bilbo que cambió get_workouts_with_sets a formato plano). Al enfocar la
    // ventana/ventana se refetchea y se parsea de nuevo con el formato actual.
    refetchOnWindowFocus: true,
  });
  // Sesiones de salud: una por visita al gimnasio, junto a los workouts del día.
  const { data: healthSessions = [] } = useQuery({
    queryKey: HEALTH_SESSIONS_KEY(user?.id ?? ''),
    queryFn: () => fetchHealthSessions(user?.id ?? ''),
    enabled: !!user?.id,
  });

  useEffect(() => {
    if (!user) return void navigate('/login');
    void syncCardio(user.id);
  }, [user, navigate, syncCardio]);

  // Infinite scroll con callback ref: el nodo cambia al montar cada vista.
  useEffect(() => {
    if (!sentinel || filters.view !== 'all') return;
    const obs = new IntersectionObserver(
      (entries) => entries[0]?.isIntersecting && setVisibleDays((v) => v + 12),
      { rootMargin: '400px' },
    );
    obs.observe(sentinel);
    return () => obs.disconnect();
  }, [sentinel, filters.view]);

  const { timelineByDate, groupedWorkouts } = useHistoryTimeline(
    workouts,
    cardioSessions,
    healthSessions,
  );
  const { handleRepeat, handleSaveTemplate, handleShare, handleDeleteSet } = useHistoryActions({
    refetchSets: filters.refetchSets,
    refetchWorkouts,
    onDeleted: () => setDeleteId(null),
  });
  const transfer = useHistoryTransfer({
    workouts,
    refetchSets: filters.refetchSets,
    refetchWorkouts,
  });

  const goHome = () => navigate('/');
  const deleteCardio = (id: string) => void deleteCardioSession(id, user?.id ?? null);
  const workoutHandlers = { onEdit: setEditWorkout, onRepeat: handleRepeat, onShare: handleShare };

  if (loadingWorkouts) {
    return (
      <Layout>
        <div className="space-y-3">
          <div className="flex gap-2">
            <div className="skeleton h-10 w-36 rounded-card" />
            <div className="skeleton h-10 w-24 rounded-card" />
          </div>
          {[1, 2, 3, 4].map((i) => (
            <div key={i} className="skeleton h-16 rounded-card" />
          ))}
        </div>
      </Layout>
    );
  }

  return (
    <Layout>
      <HistoryFilters
        view={filters.view}
        onView={filters.setView}
        searchText={filters.searchText}
        onSearchText={filters.setSearchText}
        filterExercise={filters.filterExercise}
        onFilterExercise={filters.setFilterExercise}
        exercises={filters.exercises}
        onOpenStats={() => navigate('/stats')}
        onOpenUserStats={() => navigate('/user-stats')}
        exportToExcel={transfer.exportToExcel}
        exportToJson={transfer.exportToJson}
        importFromCsv={transfer.importFromCsv}
        importFromJson={transfer.importFromJson}
        importFromAppleHealth={transfer.importFromAppleHealth}
      />
      {filters.view === 'all' && (
        <HistoryAllView
          groups={timelineByDate}
          visibleDays={visibleDays}
          onSaveTemplate={handleSaveTemplate}
          onDeleteCardio={deleteCardio}
          onStart={goHome}
          sentinelRef={setSentinel}
          {...workoutHandlers}
        />
      )}
      {filters.view === 'cardio' && (
        <HistoryCardioView
          sessions={cardioSessions}
          onDelete={deleteCardio}
          sentinelRef={setSentinel}
        />
      )}
      {filters.view === 'sets' && (
        <HistorySetsView
          filteredSets={filters.filteredSets}
          loadingSets={filters.loadingSets}
          onDeleteSet={setDeleteId}
          onStart={goHome}
          sentinelRef={setSentinel}
        />
      )}
      {filters.view === 'workouts' && (
        <HistoryWorkoutsView
          groups={groupedWorkouts}
          formatVol={formatVol}
          onSaveTemplate={handleSaveTemplate}
          onStart={goHome}
          sentinelRef={setSentinel}
          {...workoutHandlers}
        />
      )}
      {editWorkout && (
        <EditWorkoutModal
          workout={editWorkout}
          onClose={() => setEditWorkout(null)}
          onSaved={() => {
            filters.refetchSets();
            refetchWorkouts();
            queryClient.invalidateQueries({ queryKey: ['workoutsAndSets'], refetchType: 'all' });
            queryClient.invalidateQueries({ queryKey: ['personalRecords'], refetchType: 'all' });
            setEditWorkout(null);
          }}
        />
      )}
      <DeleteConfirmModal
        open={!!deleteId}
        onClose={() => setDeleteId(null)}
        onConfirm={() => deleteId && void handleDeleteSet(deleteId)}
      />
      {transfer.pendingImportSummary && transfer.pendingImport && (
        <ImportConfirmModal
          pendingImport={transfer.pendingImport}
          summary={transfer.pendingImportSummary}
          source={transfer.pendingImportSource}
          onConfirm={() => void transfer.confirmImport()}
          onCancel={transfer.cancelImport}
        />
      )}
    </Layout>
  );
}
