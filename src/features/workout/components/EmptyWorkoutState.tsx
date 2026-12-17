import { useState, useEffect, useMemo } from 'react';
import { useNavigate } from 'react-router';
import { useTranslation } from 'react-i18next';
import { useQuery } from '@tanstack/react-query';
import { format, isToday } from 'date-fns';
import { useDateLocale } from '@shared/hooks/useDateLocale';
import {
  Dumbbell,
  Calendar,
  Repeat,
  Timer,
  Refresh,
  TrendUp,
  Walk,
  Flame,
  Fire,
  Search,
  X,
  ChevronRight,
  Flash,
} from '@shared/components/icons';
import { useAuthStore } from '@features/auth/stores/authStore';
import {
  useRoutineStore,
  dayOfWeekFromDate,
  type DayOfWeek,
} from '@features/routine/stores/routineStore';
import { useWearableSync } from '@features/wearables/hooks/useWearableSync';
import { useWearableStore } from '@features/wearables/stores/wearableStore';
import { fetchWorkoutsAndSets } from '@shared/api/queries';
import { fetchExercises } from '@shared/api/queries';
import { Modal } from '@shared/components/ui/Modal';
import { ExerciseSelector } from '@shared/components/ExerciseSelector';
import { canonicalMuscleGroup } from '@shared/lib/muscleGroup';
import {
  calculateWeeklyVolume,
  calculateCurrentStreak,
  type VolumeSet,
} from '@features/stats/utils/kpiCalculations';
import { onlyRepSets } from '@shared/lib/setShape';
import { useWearableDaily } from '@features/wearables/hooks/useWearableConnections';
import {
  isAggregatorAvailable,
  aggregatorHasPermission,
} from '@features/wearables/api/healthAggregator';
import type { WorkoutWithSets, Exercise } from '@shared/lib/types';
import { debounce } from '@shared/lib/debounce';

function getTodayDayOfWeek(): DayOfWeek {
  return dayOfWeekFromDate(new Date());
}

interface RoutineExerciseItemProps {
  exercise: {
    name: string;
    sets?: number;
    reps?: string;
    load_type?: string;
    targetWeight?: number;
  };
  index: number;
  onClick: () => void;
  hasHistory?: boolean;
}

function RoutineExerciseItem({ exercise, index, onClick, hasHistory }: RoutineExerciseItemProps) {
  const { t } = useTranslation();
  const repsText =
    exercise.sets && exercise.reps ? `${exercise.sets} × ${exercise.reps}` : (exercise.reps ?? '—');

  return (
    <button
      type="button"
      onClick={onClick}
      className="flex items-center justify-between gap-3 py-3 px-4 min-w-0 w-full text-left text-fg hover:bg-surface-2 active:bg-surface-3 transition-colors group"
      aria-label={t('workout.start_exercise', { name: exercise.name })}
    >
      <div className="flex items-center gap-3 min-w-0 flex-1">
        <span className="text-fg-subtle text-sm font-mono tabular w-6 text-right shrink-0">
          {index + 1}.
        </span>
        <span className="text-fg font-medium truncate min-w-0">{exercise.name}</span>
        {hasHistory && (
          <span
            className="flex-shrink-0 px-1.5 py-0.5 rounded-xs bg-accent/15 text-accent border border-accent/30 text-[10px] font-semibold leading-none whitespace-nowrap"
            aria-label={t('workout.home_history_available')}
          >
            {t('workout.home_history_badge_short')}
          </span>
        )}
      </div>
      <div className="flex items-center gap-2 shrink-0">
        <span className="font-mono tabular text-fg-muted text-sm text-right whitespace-nowrap">
          {repsText}
        </span>
        <ChevronRight
          className="h-4 w-4 text-fg-subtle group-hover:text-accent transition-colors"
          aria-hidden="true"
        />
      </div>
    </button>
  );
}

function KPICard({
  icon: Icon,
  label,
  value,
  trend,
}: {
  icon: React.ComponentType<{ size?: number; className?: string }>;
  label: string;
  value: string;
  trend?: string;
}) {
  return (
    <div className="bg-surface border border-line rounded-xl p-4">
      <div className="flex items-start justify-between gap-2">
        <div className="flex items-center gap-2">
          <div className="w-8 h-8 rounded-lg bg-accent/10 flex items-center justify-center">
            <Icon size={16} className="text-accent" aria-hidden="true" />
          </div>
          <div>
            <div className="text-xs text-fg-subtle font-medium">{label}</div>
            <div className="text-lg font-display font-bold text-fg">{value}</div>
          </div>
        </div>
        {trend && (
          <div className="text-xs text-green-400 font-medium flex items-center gap-1">
            <TrendUp size={10} aria-hidden="true" />
            {trend}
          </div>
        )}
      </div>
    </div>
  );
}

function HealthConnectStatusPill({
  status,
  lastSyncAt,
  onSync,
}: {
  status: 'connected' | 'disconnected' | 'unavailable' | 'error';
  lastSyncAt: string | null;
  onSync: () => void;
}) {
  const { t } = useTranslation();
  const isSyncing = useWearableStore((s) => s.isSyncing);

  const statusConfig = {
    connected: {
      label: t('wearables.sync_status_connected'),
      color: 'bg-green-500/20 text-green-400 border-green-500/30',
      iconColor: 'text-green-400',
    },
    disconnected: {
      label: t('wearables.sync_status_disconnected'),
      color: 'bg-amber-500/20 text-amber-400 border-amber-500/30',
      iconColor: 'text-amber-400',
    },
    unavailable: {
      label: t('wearables.sync_status_unavailable'),
      color: 'bg-surface-3 text-fg-muted border-line',
      iconColor: 'text-fg-muted',
    },
    error: {
      label: t('wearables.sync_status_error'),
      color: 'bg-red-500/20 text-red-400 border-red-500/30',
      iconColor: 'text-red-400',
    },
  }[status];

  const formatLastSync = (iso: string | null) => {
    if (!iso) return t('wearables.never_synced_label');
    const date = new Date(iso);
    if (isToday(date)) return `${t('common.today')} ${format(date, 'HH:mm')}`;
    return format(date, 'dd/MM HH:mm');
  };

  return (
    <div className="flex items-center gap-2">
      <button
        type="button"
        onClick={onSync}
        disabled={isSyncing || status === 'unavailable'}
        className={`flex items-center gap-1.5 px-3 py-1.5 rounded-full border text-xs font-medium ${statusConfig.color}`}
        aria-label={t('workout.home_health_connect_status')}
      >
        <span
          className={`w-1.5 h-1.5 rounded-full ${status === 'connected' ? 'bg-green-400 animate-pulse' : statusConfig.iconColor}`}
          aria-hidden="true"
        />
        <span>{statusConfig.label}</span>
        {lastSyncAt && <span className="text-[10px] opacity-70">{formatLastSync(lastSyncAt)}</span>}
      </button>
      {status !== 'unavailable' && (
        <button
          type="button"
          onClick={onSync}
          disabled={isSyncing}
          className="w-8 h-8 rounded-full bg-accent/10 text-accent flex items-center justify-center active:scale-95 transition-transform disabled:opacity-50"
          aria-label={t('workout.home_sync_now')}
        >
          {isSyncing ? (
            <div
              className="w-4 h-4 border-2 border-accent border-t-transparent rounded-full animate-spin"
              aria-hidden="true"
            />
          ) : (
            <Refresh size={16} aria-hidden="true" />
          )}
        </button>
      )}
    </div>
  );
}

interface EmptyWorkoutStateProps {
  onAddSet: () => void;
  lastWorkout: WorkoutWithSets | undefined;
  onRepeatLast: () => void;
  onFreeWorkout?: () => void;
  onChangeRoutine?: () => void;
}

export function EmptyWorkoutState({
  onAddSet,
  lastWorkout,
  onRepeatLast,
  onFreeWorkout,
  onChangeRoutine,
}: EmptyWorkoutStateProps) {
  const { t } = useTranslation();
  const dateLocale = useDateLocale();
  const navigate = useNavigate();
  const user = useAuthStore((s) => s.user);

  const { getTodayRoutine, getActiveRoutine } = useRoutineStore();
  const { runSync } = useWearableSync();
  const { lastSyncAt, lastError, isSyncing: wearableSyncing } = useWearableStore();
  const { data: wearableDaily } = useWearableDaily(1);

  const todayRoutine = getTodayRoutine();
  const todayExercises = todayRoutine?.exercises ?? [];
  const activeRoutine = getActiveRoutine();
  const todayDayOfWeek = getTodayDayOfWeek();

  // Fetch catalog exercises for routine exercise matching
  const { data: catalogExercises = [] } = useQuery({
    queryKey: ['catalogExercisesForHome', user?.id],
    queryFn: () => fetchExercises(user?.id ?? ''),
    enabled: !!user?.id,
    staleTime: 1000 * 60 * 5,
  });

  // Fetch workouts for KPIs
  const { data: workoutsData } = useQuery({
    queryKey: ['workoutsForHomeKPIs', user?.id],
    queryFn: () => fetchWorkoutsAndSets(user?.id ?? ''),
    enabled: !!user?.id,
    staleTime: 1000 * 60 * 5,
  });

  const workouts = workoutsData?.workouts ?? [];
  const allSets = workoutsData?.sets ?? [];
  const strengthSets = onlyRepSets(allSets) as VolumeSet[];
  const weeklyVolume = calculateWeeklyVolume(strengthSets);
  const currentStreak = calculateCurrentStreak(workouts);
  const workoutsThisWeek = workouts.filter((w) => {
    if (!w.started_at) return false;
    const now = new Date();
    const dayOfWeek = now.getDay();
    const diffToMonday = dayOfWeek === 0 ? 6 : dayOfWeek - 1;
    const weekStart = new Date(now);
    weekStart.setDate(now.getDate() - diffToMonday);
    weekStart.setHours(0, 0, 0, 0);
    return new Date(w.started_at) >= weekStart;
  }).length;

  // Wearable data for today
  const todayWearable = wearableDaily?.[0];
  const stepsToday = todayWearable?.steps ?? 0;
  const caloriesToday = todayWearable?.calories ?? 0;

  // Determine Health Connect status
  const [aggregatorAvailable, setAggregatorAvailable] = useState(false);
  const [aggregatorGranted, setAggregatorGranted] = useState(false);

  useEffect(() => {
    void isAggregatorAvailable().then(setAggregatorAvailable);
    void aggregatorHasPermission().then(setAggregatorGranted);
  }, []);

  const isHealthConnected = aggregatorAvailable && aggregatorGranted;
  let hcStatus: 'connected' | 'disconnected' | 'unavailable' | 'error' = 'disconnected';
  if (wearableSyncing) hcStatus = 'connected';
  else if (lastError) hcStatus = 'error';
  else if (!aggregatorAvailable) hcStatus = 'unavailable';
  else if (isHealthConnected) hcStatus = 'connected';
  else hcStatus = 'disconnected';

  const hasRoutineToday = Boolean(todayRoutine && todayExercises.length > 0);
  const isRestDay = Boolean(todayRoutine && todayExercises.length === 0);
  const dayName = t(`routine.days.${todayDayOfWeek}`);

  // Search state
  const [searchQuery, setSearchQuery] = useState('');
  const [showSearch, setShowSearch] = useState(false);
  const [searchResults, setSearchResults] = useState<Exercise[]>([]);
  const [isSearching, setIsSearching] = useState(false);

  // Debounced search
  const userId = user?.id ?? '';
  const debouncedSearch = useMemo(
    () =>
      debounce(async (query: string) => {
        if (!query.trim()) {
          setSearchResults([]);
          return;
        }
        setIsSearching(true);
        try {
          const exercises = await fetchExercises(userId);
          const filtered = exercises
            .filter((ex) => ex.name.toLowerCase().includes(query.toLowerCase()))
            .slice(0, 8);
          setSearchResults(filtered);
        } catch {
          setSearchResults([]);
        } finally {
          setIsSearching(false);
        }
      }, 200),
    [userId],
  );

  useEffect(() => {
    debouncedSearch(searchQuery);
    return () => debouncedSearch.cancel();
  }, [searchQuery, debouncedSearch]);

  const handleSearchChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    setSearchQuery(e.target.value);
  };

  // Bilbo modal state
  const [showBilboModal, setShowBilboModal] = useState(false);

  // Filtro para ejercicios de press banca (incluye variantes: barra, mancuernas, inclinado, declinado, etc.)
  const isBenchPressExercise = (ex: { name: string; muscle_group?: string | null }) => {
    const name = ex.name.toLowerCase();
    const muscleGroup = canonicalMuscleGroup(ex.muscle_group ?? '');
    // Filtrar por nombre: press banca, banca, bench press, etc.
    const isBenchPressByName = /press\s*banca|banca\s*press|bench\s*press|press\s*banco/.test(name);
    // También incluir si está en grupo muscular Pecho y el nombre sugiere press
    const isChestPress = muscleGroup === 'Pecho' && /press|empuje|push/.test(name);
    return isBenchPressByName || isChestPress;
  };

  const handleBilboExerciseSelect = (exerciseId: string) => {
    navigate(`/?exercise=${encodeURIComponent(exerciseId)}`, { replace: true });
    onAddSet();
    setShowBilboModal(false);
  };

  const clearSearch = () => {
    setSearchQuery('');
    setSearchResults([]);
    setShowSearch(false);
  };

  const handleExerciseSelect = (exerciseId: string) => {
    navigate(`/?exercise=${encodeURIComponent(exerciseId)}`, { replace: true });
    onAddSet();
  };

  const handleRoutineExerciseClick = (exerciseName: string) => {
    const matched = catalogExercises.find(
      (ex) => ex.name.trim().toLowerCase() === exerciseName.trim().toLowerCase(),
    );
    if (matched) {
      navigate(`/?exercise=${encodeURIComponent(matched.id)}`, { replace: true });
    } else {
      navigate(`/?exerciseName=${encodeURIComponent(exerciseName)}`, { replace: true });
    }
    onAddSet();
  };

  const handleFreeWorkout = () => {
    onFreeWorkout?.();
    onAddSet();
  };

  const handleChangeRoutine = () => {
    onChangeRoutine?.();
    navigate('/routines');
  };

  // Check which routine exercises have history
  const exercisesWithHistory = useMemo(() => {
    if (!workouts.length) return new Set<string>();
    const exerciseNames = new Set<string>();
    workouts.forEach((w) => {
      w.sets?.forEach((s) => {
        if (s.exercise?.name) exerciseNames.add(s.exercise.name);
      });
    });
    return exerciseNames;
  }, [workouts]);

  return (
    <div className="space-y-4 pb-20">
      {/* Header: Greeting + Date + Health Connect Status */}
      <div className="px-4 flex items-center justify-between">
        <div>
          <div className="text-lg font-display font-bold text-fg">{t('workout.home_greeting')}</div>
          <div className="text-sm text-fg-subtle mt-0.5">
            {format(new Date(), 'EEEE, d MMMM', { locale: dateLocale })}
          </div>
        </div>
        <HealthConnectStatusPill
          status={hcStatus}
          lastSyncAt={lastSyncAt}
          onSync={() => void runSync()}
        />
      </div>

      {/* Quick Search Bar - always accessible */}
      <div className="px-4">
        <div className="relative">
          <Search
            className="absolute left-3 top-1/2 -translate-y-1/2 h-5 w-5 text-fg-subtle"
            aria-hidden="true"
          />
          <input
            type="search"
            value={searchQuery}
            onChange={handleSearchChange}
            onFocus={() => setShowSearch(true)}
            placeholder={t('search.placeholder')}
            className="w-full pl-10 pr-10 py-2.5 rounded-xl bg-surface border border-line text-fg placeholder:text-fg-subtle outline-none focus:border-accent focus:ring-1 focus:ring-accent transition-colors"
            aria-label={t('search.placeholder')}
            aria-expanded={showSearch && searchResults.length > 0}
            aria-controls="exercise-search-results"
            autoComplete="off"
            autoFocus={false}
          />
          {searchQuery && (
            <button
              type="button"
              onClick={clearSearch}
              className="absolute right-3 top-1/2 -translate-y-1/2 flex h-8 w-8 items-center justify-center rounded-full bg-surface-2 text-fg-subtle active:bg-surface-3 transition-colors"
              aria-label={t('search.clear')}
            >
              <X className="h-4 w-4" aria-hidden="true" />
            </button>
          )}
        </div>

        {/* Search Results Dropdown */}
        {(showSearch || searchQuery) && searchResults.length > 0 && (
          <div
            id="exercise-search-results"
            className="mt-2 glass-2 rounded-xl border border-line overflow-hidden shadow-lg animate-in fade-in-0 duration-150"
            role="listbox"
            aria-label={t('workout.select_exercise')}
          >
            {searchResults.map((exercise) => (
              <button
                key={exercise.id}
                type="button"
                onClick={() => handleExerciseSelect(exercise.id)}
                className="w-full px-4 py-3 text-left hover:bg-surface-2 active:bg-surface-3 transition-colors flex items-center gap-3 border-b border-line/50 last:border-0"
                role="option"
                aria-selected="false"
              >
                <Dumbbell className="h-5 w-5 text-accent flex-shrink-0" aria-hidden="true" />
                <span className="text-fg font-medium truncate flex-1">
                  {exercise.name && exercise.name.trim()
                    ? exercise.name
                    : t('workout.exercise_fallback')}
                </span>
                <span className="label-caps text-xs px-2 py-0.5 rounded bg-surface-2 text-fg-subtle">
                  {exercise.muscle_group}
                </span>
              </button>
            ))}
            {isSearching && (
              <div className="px-4 py-3 flex items-center justify-center gap-2 text-fg-subtle text-sm">
                <div className="w-4 h-4 border-2 border-accent border-t-transparent rounded-full animate-spin" />
                {t('common.loading')}
              </div>
            )}
          </div>
        )}
      </div>

      {/* Main Card: Today's Routine / Rest Day / No Routine */}
      <div className="px-4">
        {hasRoutineToday ? (
          <div className="bg-surface border border-line rounded-2xl overflow-hidden divide-y divide-line/50">
            {/* Header with search toggle */}
            <div className="flex items-center justify-between px-4 py-3 bg-accent/5 border-b border-line">
              <div className="flex items-center gap-2">
                <Dumbbell size={20} className="text-accent" aria-hidden="true" />
                <div>
                  <div className="font-display font-bold text-fg">
                    {t('workout.home_today_routine')}
                  </div>
                  <div className="text-xs text-fg-subtle">{activeRoutine?.name}</div>
                </div>
              </div>
              <div className="flex items-center gap-2">
                <span className="label-caps px-2.5 py-1 rounded-full bg-accent text-accent-fg text-xs font-semibold">
                  {dayName}
                </span>
                {/* Compact change routine button */}
                <button
                  type="button"
                  onClick={handleChangeRoutine}
                  className="p-2 rounded-lg bg-surface-2 border border-line text-fg-subtle hover:bg-surface-3 active:bg-hover transition-colors"
                  aria-label={t('workout.home_change_routine')}
                >
                  <Refresh size={18} aria-hidden="true" />
                </button>
              </div>
            </div>

            {/* Exercise List - now interactive */}
            <div>
              {todayExercises.map((exercise, index) => (
                <RoutineExerciseItem
                  key={`${exercise.name}-${index}`}
                  exercise={exercise}
                  index={index}
                  onClick={() => handleRoutineExerciseClick(exercise.name)}
                  hasHistory={exercisesWithHistory.has(exercise.name)}
                />
              ))}
            </div>

            {/* Secondary Actions */}
            <div className="p-4 space-y-3">
              <button
                type="button"
                onClick={handleFreeWorkout}
                className="w-full py-3 rounded-xl bg-surface-2 border border-line text-fg font-medium text-sm inline-flex items-center justify-center gap-2 whitespace-nowrap active:bg-hover transition-colors"
              >
                <Fire size={16} aria-hidden="true" />
                <span>{t('workout.home_free_workout')}</span>
              </button>
              {/* Botón Iniciar Método Bilbo - solo press banca */}
              <button
                type="button"
                onClick={() => setShowBilboModal(true)}
                className="w-full py-3 rounded-xl bg-accent/10 border border-accent/30 text-accent font-medium text-sm inline-flex items-center justify-center gap-2 whitespace-nowrap active:bg-accent/20 transition-colors"
              >
                <Flash size={16} aria-hidden="true" />
                <span>{t('bilbo.start_title')}</span>
              </button>
            </div>
          </div>
        ) : isRestDay ? (
          <div className="bg-surface border border-line rounded-2xl overflow-hidden">
            <div className="p-6 text-center">
              <div className="w-16 h-16 rounded-full bg-surface-2 flex items-center justify-center mx-auto mb-4">
                <Timer size={32} className="text-fg-subtle" aria-hidden="true" />
              </div>
              <div className="font-display font-bold text-fg text-lg">
                {t('workout.home_rest_day')}
              </div>
              <div className="text-sm text-fg-subtle mt-1">{dayName}</div>
              <div className="mt-4 flex flex-col sm:flex-row gap-2">
                <button
                  type="button"
                  onClick={handleFreeWorkout}
                  className="flex-1 py-3 rounded-xl bg-accent text-accent-fg font-display font-bold inline-flex items-center justify-center gap-2 whitespace-nowrap shadow-btn-accent active:scale-[0.98]"
                >
                  <Dumbbell size={18} aria-hidden="true" />
                  <span>{t('workout.home_free_workout')}</span>
                </button>
                <button
                  type="button"
                  onClick={handleChangeRoutine}
                  className="flex-1 py-3 rounded-xl bg-surface-2 border border-line text-fg font-medium inline-flex items-center justify-center gap-2 whitespace-nowrap active:bg-hover"
                >
                  <Refresh size={18} aria-hidden="true" />
                  <span>{t('workout.home_pick_routine')}</span>
                </button>
              </div>
            </div>
          </div>
        ) : (
          <div className="bg-surface border border-line rounded-2xl overflow-hidden">
            <div className="p-6 text-center">
              <div className="w-16 h-16 rounded-full bg-surface-2 flex items-center justify-center mx-auto mb-4">
                <Calendar size={32} className="text-fg-subtle" aria-hidden="true" />
              </div>
              <div className="font-display font-bold text-fg text-lg">
                {t('workout.home_no_routine')}
              </div>
              <div className="text-sm text-fg-subtle mt-1">{t('workout.home_no_routine_hint')}</div>
              <div className="mt-4 flex flex-col sm:flex-row gap-2">
                <button
                  type="button"
                  onClick={handleFreeWorkout}
                  className="flex-1 py-3 rounded-xl bg-accent text-accent-fg font-display font-bold inline-flex items-center justify-center gap-2 whitespace-nowrap shadow-btn-accent active:scale-[0.98]"
                >
                  <Dumbbell size={18} aria-hidden="true" />
                  <span>{t('workout.home_free_workout')}</span>
                </button>
                <button
                  type="button"
                  onClick={handleChangeRoutine}
                  className="flex-1 py-3 rounded-xl bg-surface-2 border border-line text-fg font-medium inline-flex items-center justify-center gap-2 whitespace-nowrap active:bg-hover"
                >
                  <Refresh size={18} aria-hidden="true" />
                  <span>{t('workout.home_pick_routine')}</span>
                </button>
              </div>
            </div>
          </div>
        )}
      </div>

      {/* Quick Stats Grid */}
      <div className="px-4 grid grid-cols-2 gap-3">
        <KPICard
          icon={Dumbbell}
          label={t('workout.home_kpi_workouts_week')}
          value={String(workoutsThisWeek)}
        />
        <KPICard
          icon={Flame}
          label={t('workout.home_kpi_volume_week')}
          value={`${Math.round(weeklyVolume / 1000)}k`}
        />
        <KPICard icon={Repeat} label={t('workout.home_kpi_streak')} value={String(currentStreak)} />
        {stepsToday > 0 || caloriesToday > 0 ? (
          <>
            <KPICard
              icon={Walk}
              label={t('workout.home_kpi_steps_today')}
              value={stepsToday > 999 ? `${(stepsToday / 1000).toFixed(1)}k` : String(stepsToday)}
            />
            <div className="sm:col-span-2">
              <KPICard
                icon={Flame}
                label={t('workout.home_kpi_calories_today')}
                value={String(caloriesToday)}
              />
            </div>
          </>
        ) : (
          <>
            <KPICard icon={Walk} label={t('workout.home_kpi_steps_today')} value="—" />
            <div className="sm:col-span-2">
              <KPICard icon={Flame} label={t('workout.home_kpi_calories_today')} value="—" />
            </div>
          </>
        )}
      </div>

      {/* Repeat Last Workout - only if no routine today and there's a last workout */}
      {!hasRoutineToday && !isRestDay && lastWorkout && lastWorkout.sets.length > 0 && (
        <div className="px-4">
          <button
            type="button"
            onClick={onRepeatLast}
            className="w-full py-3 rounded-xl bg-surface-2 border border-line text-fg font-semibold inline-flex items-center justify-center gap-2 active:bg-hover transition-colors"
          >
            <Repeat className="w-5 h-5" aria-hidden="true" />
            <span>{t('workout.repeat_last')}</span>
          </button>
        </div>
      )}

      {/* Modal Iniciar Método Bilbo - selector filtrado a press banca */}
      <Modal
        open={showBilboModal}
        onClose={() => setShowBilboModal(false)}
        title={t('bilbo.start_title')}
        size="lg"
        showCloseButton
      >
        <ExerciseSelector
          userId={userId}
          onSelect={handleBilboExerciseSelect}
          variant="modal"
          onClose={() => setShowBilboModal(false)}
          filter={isBenchPressExercise}
          filterTitle="bilbo.start_filter_title"
        />
      </Modal>
    </div>
  );
}
