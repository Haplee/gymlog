import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router';
import { useTranslation } from 'react-i18next';
import { useQuery } from '@tanstack/react-query';
import { format, isToday } from 'date-fns';
import { es } from 'date-fns/locale';
import {
  Play,
  Dumbbell,
  Calendar,
  Repeat,
  Timer,
  Refresh,
  TrendUp,
  Walk,
  Flame,
  Fire,
} from '@shared/components/icons';
import { useAuthStore } from '@features/auth/stores/authStore';
import { useRoutineStore, type DayOfWeek } from '@features/routine/stores/routineStore';
import { useWearableSync } from '@features/wearables/hooks/useWearableSync';
import { useWearableStore } from '@features/wearables/stores/wearableStore';
import { fetchWorkoutsAndSets } from '@shared/api/queries';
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
import type { WorkoutWithSets } from '@shared/lib/types';

function formatDayName(day: DayOfWeek) {
  const dayLabels: Record<DayOfWeek, string> = {
    monday: 'Lunes',
    tuesday: 'Martes',
    wednesday: 'Miércoles',
    thursday: 'Jueves',
    friday: 'Viernes',
    saturday: 'Sábado',
    sunday: 'Domingo',
  };
  return dayLabels[day];
}

function getTodayDayOfWeek(): DayOfWeek {
  const dayNames: DayOfWeek[] = [
    'sunday',
    'monday',
    'tuesday',
    'wednesday',
    'thursday',
    'friday',
    'saturday',
  ];
  return dayNames[new Date().getDay()];
}

function RoutineExerciseItem({
  exercise,
  index,
}: {
  exercise: { name: string; sets?: number; reps?: string };
  index: number;
}) {
  const repsText =
    exercise.sets && exercise.reps ? `${exercise.sets} × ${exercise.reps}` : (exercise.reps ?? '—');

  return (
    <div className="flex items-center justify-between gap-3 py-3 px-4 min-w-0">
      <div className="flex items-center gap-3 min-w-0 flex-1">
        <span className="text-fg-tertiary text-sm font-mono tabular w-6 text-right shrink-0">
          {index + 1}.
        </span>
        <span className="text-fg font-medium truncate min-w-0">{exercise.name}</span>
      </div>
      <div className="flex items-center gap-2 shrink-0">
        <span className="font-mono tabular text-fg-secondary text-sm text-right whitespace-nowrap">
          {repsText}
        </span>
      </div>
    </div>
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
    if (isToday(date)) return `Hoy ${format(date, 'HH:mm')}`;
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
  onStartRoutine?: (routineId: string, day: string) => void;
  routineId?: string;
  day?: string;
  onFreeWorkout?: () => void;
  onChangeRoutine?: () => void;
}

export function EmptyWorkoutState({
  onAddSet,
  lastWorkout,
  onRepeatLast,
  onStartRoutine,
  routineId,
  day,
  onFreeWorkout,
  onChangeRoutine,
}: EmptyWorkoutStateProps) {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const user = useAuthStore((s) => s.user);

  const { getTodayRoutine, getActiveRoutine } = useRoutineStore();
  const { runSync } = useWearableSync();
  const { lastSyncAt, lastError, isSyncing: wearableSyncing } = useWearableStore();
  const { data: wearableDaily } = useWearableDaily(1);

  const todayRoutine = getTodayRoutine();
  const activeRoutine = getActiveRoutine();
  const todayDayOfWeek = getTodayDayOfWeek();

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

  // Determine Health Connect status - mirroring WearablesPage logic
  const [aggregatorAvailable, setAggregatorAvailable] = useState(false);
  const [aggregatorGranted, setAggregatorGranted] = useState(false);

  useEffect(() => {
    void isAggregatorAvailable().then(setAggregatorAvailable);
    void aggregatorHasPermission().then(setAggregatorGranted);
  }, []);

  // Determine status - matches WearablesPage: connected only when both available AND granted
  const isHealthConnected = aggregatorAvailable && aggregatorGranted;
  let hcStatus: 'connected' | 'disconnected' | 'unavailable' | 'error' = 'disconnected';
  if (wearableSyncing) hcStatus = 'connected';
  else if (lastError) hcStatus = 'error';
  else if (!aggregatorAvailable) hcStatus = 'unavailable';
  else if (isHealthConnected) hcStatus = 'connected';
  else hcStatus = 'disconnected';

  const hasRoutineToday = todayRoutine && todayRoutine.exercises.length > 0;
  const isRestDay = todayRoutine && todayRoutine.exercises.length === 0;
  const dayName = formatDayName(todayDayOfWeek);

  const handleStartRoutine = () => {
    if (onStartRoutine && routineId && day) {
      onStartRoutine(routineId, day);
    }
  };

  const handleFreeWorkout = () => {
    onFreeWorkout?.();
    onAddSet();
  };

  const handleChangeRoutine = () => {
    onChangeRoutine?.();
    navigate('/routines');
  };

  return (
    <div className="space-y-4 pb-20">
      {/* Header: Greeting + Date + Health Connect Status */}
      <div className="px-4 flex items-center justify-between">
        <div>
          <div className="text-lg font-display font-bold text-fg">{t('workout.home_greeting')}</div>
          <div className="text-sm text-fg-subtle mt-0.5">
            {format(new Date(), 'EEEE, d MMMM', { locale: es })}
          </div>
        </div>
        <HealthConnectStatusPill
          status={hcStatus}
          lastSyncAt={lastSyncAt}
          onSync={() => void runSync()}
        />
      </div>

      {/* Main Card: Today's Routine / Rest Day / No Routine */}
      <div className="px-4">
        {hasRoutineToday ? (
          <div className="bg-surface border border-line rounded-2xl overflow-hidden divide-y divide-line/50">
            {/* Header */}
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
              <span className="label-caps px-2.5 py-1 rounded-full bg-accent text-accent-fg text-xs font-semibold">
                {dayName}
              </span>
            </div>

            {/* Exercise List - clean list with subtle dividers */}
            <div>
              {todayRoutine.exercises.map((exercise, index) => (
                <RoutineExerciseItem
                  key={`${exercise.name}-${index}`}
                  exercise={exercise}
                  index={index}
                />
              ))}
            </div>

            {/* CTA & Secondary Actions */}
            <div className="p-4 space-y-3">
              <button
                type="button"
                onClick={handleStartRoutine}
                className="w-full py-3.5 rounded-xl bg-accent text-accent-fg font-display font-bold text-base inline-flex items-center justify-center gap-2 whitespace-nowrap shadow-btn-accent active:scale-[0.98] transition-transform"
              >
                <Play className="w-5 h-5 flex-shrink-0" aria-hidden="true" />
                <span>{t('workout.home_start_routine')}</span>
              </button>

              <div className="flex flex-col sm:flex-row gap-2">
                <button
                  type="button"
                  onClick={handleFreeWorkout}
                  className="flex-1 py-3 rounded-xl bg-surface-2 border border-line text-fg font-medium text-sm inline-flex items-center justify-center gap-2 whitespace-nowrap active:bg-hover transition-colors"
                >
                  <Fire size={16} aria-hidden="true" />
                  <span>{t('workout.home_free_workout')}</span>
                </button>
                <button
                  type="button"
                  onClick={handleChangeRoutine}
                  className="flex-1 py-3 rounded-xl bg-surface-2 border border-line text-fg font-medium text-sm inline-flex items-center justify-center gap-2 whitespace-nowrap active:bg-hover transition-colors"
                >
                  <Refresh size={16} aria-hidden="true" />
                  <span>{t('workout.home_change_routine')}</span>
                </button>
              </div>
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
              <div className="text-sm text-fg-subtle mt-1">{t('workout.empty_hint')}</div>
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
    </div>
  );
}
