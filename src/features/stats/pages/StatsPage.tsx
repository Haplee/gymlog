import {
  calculateMuscleGroupDistribution,
  PERIOD_LABELS,
  PERIOD_WEEKS,
  type PeriodFilter,
} from '@features/stats/utils/statsData';
import { useState, useMemo, useEffect, useCallback, lazy, Suspense } from 'react';
import { useNavigate, useSearchParams, Navigate } from 'react-router';
import { AnimatePresence } from 'framer-motion';
import { useQuery } from '@tanstack/react-query';
import { useAuthStore } from '@features/auth/stores/authStore';
import { useCardioStore, CARDIO_LABELS } from '@features/cardio/stores/cardioStore';
import { Layout } from '@app/components/Layout';
import { subWeeks, startOfWeek, eachWeekOfInterval, subDays, format } from 'date-fns';
import { useDateLocale } from '@shared/hooks/useDateLocale';
import {
  fetchWorkoutsAndSets,
  fetchPersonalRecords,
  fetchExerciseGoals,
  upsertExerciseGoal,
  deleteExerciseGoal,
} from '@shared/api/queries';
import { calcular1RM } from '@shared/lib/brzycki';
import { onlyRepSets, onlyTimedSets } from '@shared/lib/setShape';
import { Skeleton } from '@shared/components/ui';
import { KPICard } from '../components/KPICards';
import { StatsSummary } from '../components/StatsSummary';
import { CardioStatsSection } from '../components/CardioStatsSection';
import { ProgressionSection } from '../components/ProgressionSection';
import type { ChartView } from '../components/Charts';
import { ProgressPhotosGallery } from '@features/progress-photos/components/ProgressPhotosGallery';
import { ProgressComparison } from '@features/progress-photos/components/ProgressComparison';
import { UploadProgressPhotoModal } from '@features/progress-photos/components/UploadProgressPhotoModal';
import type { ProgressPhoto } from '@features/progress-photos/utils/progressPhotosApi';
import {
  useProgressPhotos,
  useCaptureProgressPhoto,
  useUpdateProgressPhoto,
  useDeleteProgressPhoto,
} from '@features/progress-photos/hooks/useProgressPhotos';
import { Camera, Upload, X, RowHorizontal } from '@shared/components/icons';
import { Button } from '@shared/components/ui/Button';
import { SectionHeader } from '@shared/components/ui/SectionHeader';
import { toast } from 'sonner';

// recharts es pesado: cargarlo bajo demanda saca ~100kb del chunk inicial de la página
const MuscleGroupChart = lazy(() =>
  import('../components/Charts').then((mod) => ({ default: mod.MuscleGroupChart })),
);
const VolumeChart = lazy(() =>
  import('../components/Charts').then((mod) => ({ default: mod.VolumeChart })),
);
const TimeChart = lazy(() =>
  import('../components/Charts').then((mod) => ({ default: mod.TimeChart })),
);

function ChartFallback() {
  return <div className="h-56 skeleton rounded-card" aria-hidden="true" />;
}
import {
  calculateCurrentStreak,
  calculateMaxStreak,
  calculateWeeklyVolume,
  calculateDailyVolumeThisWeek,
  calculatePreviousWeekVolume,
  calculateSessionCountLast30Days,
  calculateVolumeChangePercent,
  calculateAverageSessionDuration,
  calculateAllTimePRsCount,
} from '../utils/kpiCalculations';
import { buildProgressionData } from '../utils/progressionMetrics';
import {
  analyzeMuscleRecovery,
  getSuggestedMuscleGroup,
  getDaysSinceLastWorkout,
} from '../utils/fatigueAnalysis';
import { useExerciseMusclesMap } from '../hooks/useExerciseMusclesMap';
import { useWeight } from '@shared/hooks/useWeight';
import { FatigueAnalysis } from '../components/FatigueAnalysis';
import { m } from 'framer-motion';
import { useTranslation } from 'react-i18next';
import { devError } from '@shared/lib/devtools';
import { Target, TrendUp, Clock } from '@shared/components/icons';

/** Iniciales de lunes a domingo para la tira de volumen semanal. */
const WEEKDAY_INITIALS = ['L', 'M', 'X', 'J', 'V', 'S', 'D'] as const;

/** Mismo rótulo que SectionHeader: titular en text-fg para máximo contraste. */
function SectionLabel({ children }: { children: React.ReactNode }) {
  return <h2 className="font-display text-base font-bold text-fg px-1">{children}</h2>;
}

export function StatsPage() {
  const { t } = useTranslation();
  const dateLocale = useDateLocale();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const user = useAuthStore((s) => s.user);
  const cardioSessions = useCardioStore((s) => s.sessions);
  const syncCardio = useCardioStore((s) => s.syncFromRemote);

  // Soporte ?tab=progress-photos para navegación directa
  const [activeTab, setActiveTab] = useState<'stats' | 'progress-photos'>(
    searchParams.get('tab') === 'progress-photos' ? 'progress-photos' : 'stats',
  );

  useEffect(() => {
    if (user?.id) void syncCardio(user.id);
  }, [user?.id, syncCardio]);

  // Rango de la semana en curso, como el «12–18 JUL 2026» de la maqueta.
  const weekRangeLabel = useMemo(() => {
    const now = new Date();
    const monday = new Date(now);
    monday.setDate(now.getDate() - (now.getDay() === 0 ? 6 : now.getDay() - 1));
    const sunday = new Date(monday);
    sunday.setDate(monday.getDate() + 6);
    const sameMonth = monday.getMonth() === sunday.getMonth();
    const left = sameMonth
      ? format(monday, 'd', { locale: dateLocale })
      : format(monday, 'd MMM', { locale: dateLocale });
    return `${left}–${format(sunday, 'd MMM yyyy', { locale: dateLocale })}`;
  }, [dateLocale]);

  const [selectedExercise, setSelectedExercise] = useState<string>('');
  const [periodFilter, setPeriodFilter] = useState<PeriodFilter>('4semanas');
  const [metricFilter, setMetricFilter] = useState<'1rm' | 'maxWeight' | 'volume'>('1rm');
  const [chartView, setChartView] = useState<ChartView>('bar');
  const [showProgression, setShowProgression] = useState(true);
  const [goalInput, setGoalInput] = useState('');
  const [showTimeChart, setShowTimeChart] = useState(false);

  // Progress photos state
  const [showComparison, setShowComparison] = useState(false);
  const [comparisonPhotos, setComparisonPhotos] = useState<{
    photoA?: ProgressPhoto;
    photoB?: ProgressPhoto;
  }>({});
  const [pendingPhotoFile, setPendingPhotoFile] = useState<File | null>(null);
  const [fullscreenPhoto, setFullscreenPhoto] = useState<ProgressPhoto | null>(null);

  // Hook para captura/subida de fotos de progreso (cámara o galería)
  const { capture, capturing } = useCaptureProgressPhoto();
  const updatePhotoMutation = useUpdateProgressPhoto();
  const deletePhotoMutation = useDeleteProgressPhoto();

  // Handler para capturar/subir foto de progreso
  const handleCapturePhoto = useCallback(
    async (source: 'camera' | 'gallery') => {
      try {
        const file = await capture(source);
        if (file) {
          setPendingPhotoFile(file);
        }
      } catch (err) {
        // El hook ya maneja errores de cancelación
        console.error('[StatsPage] Error capturando foto:', err);
      }
    },
    [capture],
  );

  const { data, isLoading, error } = useQuery({
    queryKey: ['workoutsAndSets', user?.id],
    queryFn: async () => {
      if (!user?.id) throw new Error('No user');
      const result = await fetchWorkoutsAndSets(user.id);
      if (!result) return { workouts: [], sets: [] };
      return result;
    },
    enabled: !!user?.id,
    retry: 1,
  });

  const { data: personalRecords = [] } = useQuery({
    queryKey: ['personalRecords', user?.id],
    queryFn: () => fetchPersonalRecords(user?.id ?? ''),
    enabled: !!user?.id,
  });

  const { data: exerciseGoals = [], refetch: refetchGoals } = useQuery({
    queryKey: ['exerciseGoals', user?.id],
    queryFn: () => fetchExerciseGoals(user?.id ?? ''),
    enabled: !!user?.id,
  });

  useEffect(() => {
    if (error) {
      devError('Error fetching stats data:', error);
      toast.error(t('stats.load_error'));
    }
  }, [error, t]);

  const workouts = useMemo(() => data?.workouts ?? [], [data?.workouts]);
  const recentSets = useMemo(() => data?.sets ?? [], [data?.sets]);

  /**
   * Solo las series que se miden en repeticiones.
   *
   * Todo lo que sigue —volumen, 1RM, distribución muscular— multiplica peso por
   * repeticiones o estima una marca a partir de ellas, y eso no se puede hacer
   * con una serie por tiempo. Filtrar aquí una vez evita repetirlo en nueve
   * sitios y que el décimo se olvide.
   *
   * Hoy no descarta nada: `reps` es NOT NULL en la BD. Ver
   * `openspec/changes/add-logging-modes/`.
   */
  const strengthSets = useMemo(() => onlyRepSets(recentSets), [recentSets]);

  const currentStreak = useMemo(() => calculateCurrentStreak(workouts), [workouts]);
  const maxStreak = useMemo(() => calculateMaxStreak(workouts), [workouts]);
  const weeklyVolume = useMemo(() => calculateWeeklyVolume(strengthSets), [strengthSets]);
  const dailyVolume = useMemo(() => calculateDailyVolumeThisWeek(strengthSets), [strengthSets]);
  const maxDailyVolume = useMemo(() => Math.max(...dailyVolume, 1), [dailyVolume]);
  const todayIndex = useMemo(() => {
    const d = new Date().getDay();
    return d === 0 ? 6 : d - 1;
  }, []);
  const prevWeekVolume = useMemo(() => calculatePreviousWeekVolume(strengthSets), [strengthSets]);
  const volumeChange = useMemo(
    () => calculateVolumeChangePercent(weeklyVolume, prevWeekVolume),
    [weeklyVolume, prevWeekVolume],
  );
  const sessionCount = useMemo(() => calculateSessionCountLast30Days(workouts), [workouts]);
  const daysSinceLast = useMemo(() => getDaysSinceLastWorkout(workouts), [workouts]);
  const avgDuration = useMemo(() => calculateAverageSessionDuration(workouts), [workouts]);
  const totalPRs = useMemo(() => calculateAllTimePRsCount(personalRecords), [personalRecords]);
  const musclesMap = useExerciseMusclesMap();
  // Volúmenes en la unidad del usuario (kg→t, lb→k lb), no toneladas fijas.
  const { formatVol, format: formatKg, toKg } = useWeight();
  // Aquí van TODAS las series, no solo las de repeticiones. La recuperación no
  // es una medida de volumen sino de recencia —cuántos días hace que se tocó ese
  // músculo— y una plancha trabaja el core igual que un crunch. Filtrarla con
  // `strengthSets` dejaba a la app diciendo que el core llevaba una semana
  // descansando el día después de una sesión entera de planchas. El aviso de
  // «hoy toca X» (`useFatigueSuggestion`) ya usaba las series sin filtrar: esto
  // hace que las dos digan lo mismo.
  const muscleRecovery = useMemo(
    () => analyzeMuscleRecovery(recentSets, musclesMap),
    [recentSets, musclesMap],
  );
  const suggestedGroup = useMemo(() => getSuggestedMuscleGroup(muscleRecovery), [muscleRecovery]);
  const muscleGroupDistribution = useMemo(
    () => calculateMuscleGroupDistribution(strengthSets, musclesMap),
    [strengthSets, musclesMap],
  );
  const uniqueExercises = useMemo(() => {
    return [...new Set(recentSets.map((s) => s.exercise?.name).filter(Boolean))] as string[];
  }, [recentSets]);

  // Estancamiento: ejercicios entrenados en las últimas 2 semanas cuyo PR no
  // mejora desde hace ≥5 semanas. Señal para variar carga/volumen.
  const stagnantExercises = useMemo(() => {
    const now = new Date().getTime();
    const week = 7 * 24 * 60 * 60 * 1000;
    const nameById = new Map<string, string>();
    const trainedRecently = new Set<string>();
    for (const s of recentSets) {
      if (s.exercise_id && s.exercise?.name) nameById.set(s.exercise_id, s.exercise.name);
      const d = new Date(s.workout?.started_at ?? 0).getTime();
      if (s.exercise_id && now - d < 2 * week) trainedRecently.add(s.exercise_id);
    }
    return personalRecords
      .filter((pr) => {
        if (!pr.exercise_id || !trainedRecently.has(pr.exercise_id) || !pr.achieved_at)
          return false;
        return now - new Date(pr.achieved_at).getTime() > 5 * week;
      })
      .map((pr) => ({
        id: pr.exercise_id as string,
        name: nameById.get(pr.exercise_id as string) ?? 'Ejercicio',
        weeks: Math.floor((now - new Date(pr.achieved_at as string).getTime()) / week),
      }))
      .sort((a, b) => b.weeks - a.weeks)
      .slice(0, 4);
  }, [recentSets, personalRecords]);

  const activeExercise = selectedExercise || uniqueExercises[0] || '';

  // Objetivo 1RM del ejercicio activo: id, mejor marca actual y meta fijada.
  const activeExerciseId = useMemo(
    () => recentSets.find((s) => s.exercise?.name === activeExercise)?.exercise_id ?? null,
    [recentSets, activeExercise],
  );
  const currentBest1rm = useMemo(() => {
    let best = 0;
    for (const s of strengthSets) {
      if (s.exercise?.name !== activeExercise) continue;
      if ((s as { is_warmup?: boolean | null }).is_warmup) continue;
      const e = calcular1RM(s.weight, s.reps);
      if (e > best) best = e;
    }
    return Math.round(best);
  }, [strengthSets, activeExercise]);
  const activeGoal = useMemo(
    () => exerciseGoals.find((g) => g.exercise_id === activeExerciseId)?.target_one_rm ?? null,
    [exerciseGoals, activeExerciseId],
  );

  const handleSaveGoal = async () => {
    // El usuario teclea en su unidad; la BD guarda siempre kg.
    const typed = parseFloat(goalInput.replace(',', '.'));
    const target = toKg(typed);
    if (!user || !activeExerciseId || !Number.isFinite(target) || target <= 0) return;
    try {
      await upsertExerciseGoal(user.id, activeExerciseId, target);
      setGoalInput('');
      await refetchGoals();
      toast.success('Objetivo guardado');
    } catch {
      toast.error(t('stats.goal_save_error'));
    }
  };

  const handleClearGoal = async () => {
    if (!user || !activeExerciseId) return;
    try {
      await deleteExerciseGoal(user.id, activeExerciseId);
      await refetchGoals();
    } catch {
      toast.error(t('stats.goal_remove_error'));
    }
  };

  const weeklyVolumeData = useMemo(() => {
    const weeks = PERIOD_WEEKS[periodFilter];
    const now = new Date();
    const start = subWeeks(now, weeks);
    const weekStarts = eachWeekOfInterval({ start, end: now }).map((w) =>
      startOfWeek(w, { weekStartsOn: 1 }),
    );
    return weekStarts
      .map((weekStart, i) => {
        const weekEnd = subDays(weekStart, -7);
        const vol = strengthSets
          .filter((s) => !(s as { is_warmup?: boolean | null }).is_warmup)
          .filter((s) => {
            const dateStr = s.workout?.started_at ?? '';
            if (!dateStr) return false;
            const d = new Date(dateStr);
            return d >= weekStart && d < weekEnd;
          })
          .reduce((sum, s) => sum + s.reps * s.weight, 0);
        return { week: `S${i + 1}`, vol };
      })
      .reverse();
  }, [strengthSets, periodFilter]);

  const progressionData = useMemo(() => {
    return buildProgressionData(strengthSets, activeExercise, metricFilter);
  }, [strengthSets, activeExercise, metricFilter]);

  // Conjuntos por tiempo (planchas, pliometría, etc.) para métricas de duración
  const timeSets = useMemo(() => onlyTimedSets(recentSets), [recentSets]);
  const weeklyTimeData = useMemo(() => {
    const weeks = PERIOD_WEEKS[periodFilter];
    const now = new Date();
    const start = subWeeks(now, weeks);
    const weekStarts = eachWeekOfInterval({ start, end: now }).map((w) =>
      startOfWeek(w, { weekStartsOn: 1 }),
    );
    return weekStarts
      .map((weekStart, i) => {
        const weekEnd = subDays(weekStart, -7);
        const totalSeconds = timeSets
          .filter((s) => !(s as { is_warmup?: boolean | null }).is_warmup)
          .filter((s) => {
            const dateStr = s.workout?.started_at ?? '';
            if (!dateStr) return false;
            const d = new Date(dateStr);
            return d >= weekStart && d < weekEnd;
          })
          .reduce((sum, s) => sum + (s.duration_seconds ?? 0), 0);
        return { week: `S${i + 1}`, seconds: totalSeconds };
      })
      .reverse();
  }, [timeSets, periodFilter]);

  // Total time all-time (for KPI)
  const allTimeSeconds = useMemo(
    () =>
      timeSets
        .filter((s) => !(s as { is_warmup?: boolean | null }).is_warmup)
        .reduce((sum, s) => sum + (s.duration_seconds ?? 0), 0),
    [timeSets],
  );

  // Cardio stats
  const cardioStats = useMemo(() => {
    const now = new Date();
    const weekStart = startOfWeek(now, { weekStartsOn: 1 });
    const weekSessions = cardioSessions.filter((s) => new Date(s.startedAt) >= weekStart);
    const totalTimeWeek = weekSessions.reduce((sum, s) => sum + s.duration, 0);
    const totalDistWeek = weekSessions.reduce((sum, s) => sum + (s.distance ?? 0), 0);
    const totalDistAll = cardioSessions.reduce((sum, s) => sum + (s.distance ?? 0), 0);
    const totalTimeAll = cardioSessions.reduce((sum, s) => sum + s.duration, 0);
    const totalCalAll = cardioSessions.reduce((sum, s) => sum + (s.calories ?? 0), 0);
    const avgDur = cardioSessions.length ? Math.round(totalTimeAll / cardioSessions.length) : 0;
    return {
      sessionsThisWeek: weekSessions.length,
      totalTimeWeek,
      totalDistWeek,
      totalSessions: cardioSessions.length,
      totalDistAll,
      totalTimeAll,
      totalCalAll,
      avgDur,
    };
  }, [cardioSessions]);

  // Progress photos hooks
  const {
    data: progressPhotos = [],
    isLoading: loadingPhotos,
    error: photosError,
  } = useProgressPhotos();

  // Mostrar error de fotos de progreso si hay uno
  useEffect(() => {
    if (photosError) {
      devError('Error cargando fotos de progreso:', photosError);
      toast.error(t('stats.load_error'));
    }
  }, [photosError, t]);

  // Total volume + notes count + best 1RM

  const bestOneRm = useMemo(() => {
    let best = 0;
    for (const pr of personalRecords) {
      const record = pr as {
        record_type?: string;
        value_num?: number;
        one_rm?: number | null;
        weight?: number;
        reps?: number;
      };
      // Esquema nuevo (record_type/value_num): 'max_weight' guarda el peso directo
      if (record.record_type === 'max_weight' && record.value_num != null) {
        if (record.value_num > best) best = record.value_num;
      } else if (record.one_rm != null && record.one_rm > 0) {
        // Compatibilidad con esquema antiguo (one_rm/weight/reps)
        if (record.one_rm > best) best = record.one_rm;
      } else if (record.weight != null && record.reps != null) {
        const e1rm = calcular1RM(Number(record.weight), Number(record.reps));
        if (e1rm > best) best = e1rm;
      }
    }
    return Math.round(best);
  }, [personalRecords]);

  // Cardio weekly breakdown by type
  const cardioTypeBreakdown = useMemo(() => {
    const breakdown: Record<string, number> = {};
    cardioSessions.forEach((s) => {
      breakdown[s.type] = (breakdown[s.type] || 0) + s.duration;
    });
    return Object.entries(breakdown)
      .map(([type, duration]) => ({
        type,
        duration,
        label: CARDIO_LABELS[type as keyof typeof CARDIO_LABELS] ?? type,
      }))
      .sort((a, b) => b.duration - a.duration)
      .slice(0, 4);
  }, [cardioSessions]);

  if (!user) {
    return <Navigate replace to="/login" />;
  }

  const periodButtons: PeriodFilter[] = ['4semanas', '3meses', '6meses', '1año'];

  if (isLoading) {
    return (
      <Layout>
        {/* Replica el layout real: KPIs 2col + charts + heatmap */}
        <div className="space-y-5">
          <div className="grid grid-cols-2 gap-3">
            {[1, 2, 3, 4].map((i) => (
              <Skeleton key={i} className="h-28 rounded-card" />
            ))}
          </div>
          <Skeleton className="h-56 rounded-card" />
          <Skeleton className="h-40 rounded-card" />
        </div>
      </Layout>
    );
  }

  return (
    <Layout>
      {/* Tabs navigation */}
      <nav
        className="mb-4 flex gap-2 border-b border-line"
        role="tablist"
        aria-label={t('stats.tabs_label')}
      >
        <button
          role="tab"
          aria-selected={activeTab === 'stats'}
          aria-controls="stats-panel"
          id="stats-tab"
          onClick={() => {
            setActiveTab('stats');
            navigate('/stats', { replace: true });
          }}
          className={`flex items-center gap-2 px-4 py-3 text-sm font-medium rounded-t-lg transition-colors border-b-2 -mb-px ${
            activeTab === 'stats'
              ? 'text-accent border-accent'
              : 'text-fg-subtle hover:text-fg border-transparent'
          }`}
        >
          {t('nav.stats')}
        </button>
        <button
          role="tab"
          aria-selected={activeTab === 'progress-photos'}
          aria-controls="progress-photos-panel"
          id="progress-photos-tab"
          onClick={() => {
            setActiveTab('progress-photos');
            navigate('/stats?tab=progress-photos', { replace: true });
          }}
          className={`flex items-center gap-2 px-4 py-3 text-sm font-medium rounded-t-lg transition-colors border-b-2 -mb-px ${
            activeTab === 'progress-photos'
              ? 'text-accent border-accent'
              : 'text-fg-subtle hover:text-fg border-transparent'
          }`}
        >
          {t('nav.progress')}
        </button>
      </nav>

      {activeTab === 'stats' && (
        <>
          {/* Cabecera de la referencia visual (`public/screens/stats.png`): titular
              RENDIMIENTO, rango de la semana y los dos números protagonistas.
              Ya no hay botón de volver —/stats es una pestaña, no una subpantalla—
              y las medidas se abren desde el cajón. */}
          <header className="mb-5" id="stats-panel" role="tabpanel" aria-labelledby="stats-tab">
            <h1 className="font-display text-3xl font-bold uppercase tracking-tight text-fg">
              {t('stats.performance')}
            </h1>
            <div className="label-caps mt-1 text-fg-subtle">{weekRangeLabel}</div>

            <div className="mt-5 flex items-end justify-between gap-4 hairline-separator pb-5">
              <div>
                <div className="label-caps text-fg-subtle">{t('stats.streak_short')}</div>
                <div className="text-display-huge font-display tabular leading-none text-fg">
                  {currentStreak}
                  <span className="text-accent">{t('stats.day_short')}</span>
                </div>
              </div>
              <div className="text-right">
                <div className="label-caps text-fg-subtle">{t('stats.volume_short')}</div>
                <div className="text-display-huge font-display tabular leading-none text-fg">
                  {formatVol(weeklyVolume)}
                </div>
              </div>
            </div>

            <button
              type="button"
              onClick={() => navigate('/user-stats')}
              className="mt-4 w-full glass-2 border border-line-accent p-3.5 text-left flex items-center justify-between gap-3 transition-colors active:bg-hover"
            >
              <div className="min-w-0">
                <div className="font-display text-sm font-bold text-fg">{t('nav.progress')}</div>
                <div className="text-xs text-fg-subtle truncate">
                  {t('stats.performance')} ·{' '}
                  {t('stats.fatigue_title', {
                    defaultValue: 'Recuperación, medidas y mapa muscular',
                  })}
                </div>
              </div>
              <span className="text-sm font-bold text-accent shrink-0" aria-hidden="true">
                →
              </span>
            </button>
          </header>

          {/* Tira «VOL. SEMANAL»: una barra por día de la semana en curso, hoy en el
              acento. Es lo que dibuja la maqueta; los gráficos con filtros de
              periodo siguen más abajo.

              Sin volumen esta semana no se dibuja: la caja de 112 px se quedaba
              vacía y parecía un fallo de render (visto en el emulador). */}
          {weeklyVolume > 0 && (
            <section className="mb-6">
              <div className="flex items-baseline justify-between gap-3">
                <span className="label-caps text-fg-subtle">{t('stats.weekly_volume_short')}</span>
                <span className="tabular text-base text-fg">{formatKg(weeklyVolume, 0)}</span>
              </div>
              <div className="mt-3 flex items-end gap-2">
                {dailyVolume.map((vol, i) => (
                  <div key={i} className="flex flex-1 flex-col items-center gap-2">
                    <span className="label-caps h-3 text-accent">
                      {i === todayIndex ? t('common.today') : ''}
                    </span>
                    <div className="flex h-28 w-full items-end">
                      <div
                        className={`w-full rounded-sm ${i === todayIndex ? 'bg-accent' : 'glass-2'}`}
                        // Proporcional al día más cargado, con un mínimo visible para
                        // que un día flojo no desaparezca del todo.
                        style={{
                          height: `${vol > 0 ? Math.max(8, (vol / maxDailyVolume) * 100) : 4}%`,
                        }}
                        aria-hidden="true"
                      />
                    </div>
                    <span
                      className={`label-caps ${i === todayIndex ? 'text-accent' : 'text-fg-subtle'}`}
                    >
                      {WEEKDAY_INITIALS[i]}
                    </span>
                  </div>
                ))}
              </div>
            </section>
          )}

          <div className="space-y-5">
            {/* ── Entrenamiento ── */}
            <section className="space-y-3">
              <SectionLabel>{t('stats.section_training')}</SectionLabel>

              {/* Una sección, un ritmo. Antes eran dos rejillas —2 columnas con 3
                  tarjetas y 3 columnas con otras 3— y salían tres compases seguidos:
                  2, luego 1 a ancho completo con el 60 % vacío, luego 3 pequeñas. El
                  ancho completo lo provocaba el truco de `col-span-2` para la última
                  impar, que resolvía la media fila vacía creando media tarjeta vacía.
                  Con las seis juntas en 2 columnas no hay huérfana, no hace falta el
                  truco, y los números conservan su tamaño: `size="sm"` existe para
                  las rejillas de 3, donde no cabe `text-3xl`. */}
              <m.div
                className="grid grid-cols-2 gap-3"
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
              >
                {/* KPIs esenciales: variación semanal, frecuencia, duración media, tiempo total (si hay series por tiempo) */}
                <KPICard
                  title={t('stats.kpi_vs_last_week')}
                  value={`${volumeChange > 0 ? '+' : ''}${volumeChange}%`}
                  subtitle={t('stats.kpi_volume')}
                  icon="volume"
                  delta={volumeChange}
                />
                <KPICard
                  title={t('stats.kpi_frequency')}
                  value={sessionCount}
                  subtitle={t('stats.kpi_sessions_30d')}
                  icon="frequency"
                />
                <KPICard
                  title={t('stats.kpi_avg_duration')}
                  value={`${avgDuration}m`}
                  subtitle={t('stats.kpi_per_session')}
                  icon="duration"
                />
                {allTimeSeconds > 0 && (
                  <KPICard
                    title={t('stats.kpi_total_time')}
                    value={`${Math.round(allTimeSeconds / 60)}m`}
                    subtitle={t('stats.kpi_all_time')}
                    icon="duration"
                  />
                )}
                <KPICard
                  title={t('stats.kpi_best_1rm')}
                  value={bestOneRm > 0 ? formatKg(bestOneRm, 0) : '—'}
                  subtitle={t('stats.kpi_estimated')}
                  icon="best-1rm"
                />
                <KPICard
                  title={t('stats.kpi_prs_total')}
                  value={totalPRs}
                  subtitle={t('stats.kpi_all_time')}
                  icon="prs"
                />
              </m.div>

              {/* Racha max + PRs */}
              <StatsSummary
                maxStreak={maxStreak}
                totalPRs={totalPRs}
                stagnantExercises={stagnantExercises}
              />
            </section>

            <CardioStatsSection
              stats={cardioStats}
              breakdown={cardioTypeBreakdown}
              Label={SectionLabel}
            />

            {/* ── Volumen semanal (fuerza) ── */}
            <section className="space-y-3">
              <SectionLabel>{t('stats.section_analysis')}</SectionLabel>

              <m.div
                initial={{ opacity: 0, y: 10 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: 0.18 }}
                className="rounded-card p-4 bg-surface"
              >
                <div className="flex items-center justify-between mb-4">
                  <div className="flex items-center gap-2">
                    <TrendUp className="w-4 h-4 text-accent" />
                    <span className="text-sm font-medium text-fg-muted">
                      {t('stats.weekly_volume')}
                    </span>
                  </div>
                  <div className="flex gap-1">
                    {periodButtons.map((p) => (
                      <button
                        type="button"
                        key={p}
                        onClick={() => setPeriodFilter(p)}
                        className="text-2xs px-2 py-1 rounded-sm transition-colors font-medium"
                        style={
                          periodFilter === p
                            ? {
                                backgroundColor: 'var(--interactive-primary)',
                                color: 'var(--interactive-primary-fg)',
                              }
                            : {
                                backgroundColor: 'var(--bg-surface-2)',
                                color: 'var(--text-tertiary)',
                              }
                        }
                      >
                        {PERIOD_LABELS[p]}
                      </button>
                    ))}
                  </div>
                </div>
                <Suspense fallback={<ChartFallback />}>
                  <VolumeChart
                    data={weeklyVolumeData}
                    view={chartView}
                    onViewChange={setChartView}
                  />
                </Suspense>
                <div className="mt-3 pt-3 flex items-center justify-between text-xs border-t border-line">
                  <span className="text-fg-subtle">
                    {t('stats.total_for_period', { period: PERIOD_LABELS[periodFilter] })}
                  </span>
                  <span className="font-semibold text-fg">
                    {formatVol(weeklyVolumeData.reduce((s, d) => s + d.vol, 0))}
                  </span>
                </div>
              </m.div>

              {/* Volumen semanal (tiempo) — para planchas, pliometría, etc. */}
              {timeSets.length > 0 && (
                <m.div
                  initial={{ opacity: 0, y: 10 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ delay: 0.2 }}
                  className="rounded-card p-4 bg-surface"
                >
                  <div className="flex items-center justify-between mb-4">
                    <div className="flex items-center gap-2">
                      <Clock className="w-4 h-4 text-purple-400" />
                      <span className="text-sm font-medium text-fg-muted">
                        {t('stats.weekly_time')}
                      </span>
                    </div>
                    <div className="flex gap-1">
                      <button
                        type="button"
                        onClick={() => setShowTimeChart(!showTimeChart)}
                        className={`text-2xs px-2 py-1 rounded-sm transition-colors font-medium ${
                          showTimeChart ? 'bg-accent text-accent-fg' : 'bg-surface-2 text-fg-subtle'
                        }`}
                      >
                        {showTimeChart ? t('stats.time_chart_hide') : t('stats.time_chart_show')}
                      </button>
                    </div>
                  </div>
                  {showTimeChart && (
                    <Suspense fallback={<ChartFallback />}>
                      <TimeChart data={weeklyTimeData} />
                    </Suspense>
                  )}
                  <div className="mt-3 pt-3 flex items-center justify-between text-xs border-t border-line">
                    <span className="text-fg-subtle">
                      {t('stats.total_time_for_period', { period: PERIOD_LABELS[periodFilter] })}
                    </span>
                    <span className="font-semibold text-fg">
                      {t('stats.min', {
                        count: Math.round(weeklyTimeData.reduce((s, d) => s + d.seconds, 0) / 60),
                      })}
                    </span>
                  </div>
                </m.div>
              )}

              {/* Distribución muscular (solo series de fuerza) */}
              {muscleGroupDistribution.length > 0 && (
                <m.div
                  initial={{ opacity: 0, y: 10 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ delay: 0.22 }}
                  className="rounded-card p-4 bg-surface"
                >
                  <div className="flex items-center gap-2 mb-3">
                    <Target className="w-4 h-4 text-accent" />
                    <span className="text-sm font-medium text-fg-muted">
                      {t('stats.muscle_distribution')}
                    </span>
                  </div>
                  <Suspense fallback={<ChartFallback />}>
                    <MuscleGroupChart data={muscleGroupDistribution} />
                  </Suspense>
                </m.div>
              )}

              <ProgressionSection
                exercises={uniqueExercises}
                selectedExercise={selectedExercise}
                onSelectExercise={setSelectedExercise}
                activeExerciseId={activeExerciseId}
                metric={metricFilter}
                onMetric={setMetricFilter}
                expanded={showProgression}
                onToggle={() => setShowProgression(!showProgression)}
                data={progressionData}
                goal={activeGoal}
                currentBest1rm={currentBest1rm}
                goalInput={goalInput}
                onGoalInput={setGoalInput}
                onSaveGoal={handleSaveGoal}
                onClearGoal={handleClearGoal}
              />
            </section>

            {/* ── Recuperación ── */}
            <FatigueAnalysis
              muscleGroups={muscleRecovery}
              daysSinceLastWorkout={daysSinceLast}
              suggestedGroup={suggestedGroup}
            />
          </div>
        </>
      )}

      {activeTab === 'progress-photos' && (
        <section
          id="progress-photos-panel"
          role="tabpanel"
          aria-labelledby="progress-photos-tab"
          className="space-y-5"
        >
          <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 mb-4">
            <SectionHeader title={t('progressPhotos.gallery.title')} />
            {progressPhotos.length > 0 && (
              <div className="flex flex-col sm:flex-row gap-2 w-full sm:w-auto">
                <Button
                  variant="primary"
                  size="sm"
                  onClick={() => handleCapturePhoto('camera')}
                  disabled={capturing}
                  className="gap-2 flex-1 sm:flex-none"
                >
                  <Camera className="h-4 w-4" />
                  <span>{t('progressPhotos.capture.title')}</span>
                </Button>
                <Button
                  variant="secondary"
                  size="sm"
                  onClick={() => handleCapturePhoto('gallery')}
                  disabled={capturing}
                  className="gap-2 flex-1 sm:flex-none"
                >
                  <Upload className="h-4 w-4" />
                  <span>{t('progressPhotos.upload_from_gallery')}</span>
                </Button>
                {progressPhotos.length >= 2 && (
                  <Button
                    variant="secondary"
                    size="sm"
                    onClick={() => setShowComparison(true)}
                    className="gap-2 flex-1 sm:flex-none"
                  >
                    <RowHorizontal className="h-4 w-4" />
                    <span>{t('progressPhotos.compare_action')}</span>
                  </Button>
                )}
              </div>
            )}
          </div>

          {loadingPhotos ? (
            <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-3">
              {[1, 2, 3, 4].map((i) => (
                <div key={i} className="aspect-square rounded-card bg-surface-2 animate-pulse" />
              ))}
            </div>
          ) : progressPhotos.length === 0 ? (
            <div className="text-center py-12">
              <div className="mx-auto w-16 h-16 rounded-full bg-surface-2 flex items-center justify-center mb-4">
                <Camera className="h-8 w-8 text-fg-subtle" />
              </div>
              <h3 className="font-display text-lg font-bold text-fg mb-1">
                {t('progressPhotos.gallery.empty_title')}
              </h3>
              <p className="text-fg-subtle max-w-xs mx-auto">
                {t('progressPhotos.gallery.empty_desc')}
              </p>
              <div className="flex flex-col gap-3 w-full max-w-xs mx-auto">
                <Button
                  variant="primary"
                  size="md"
                  onClick={() => handleCapturePhoto('camera')}
                  disabled={capturing}
                  className="w-full min-h-11 justify-center gap-2"
                >
                  <Camera className="h-4 w-4" />
                  <span>{t('progressPhotos.capture.title')}</span>
                </Button>
                <Button
                  variant="secondary"
                  size="md"
                  onClick={() => handleCapturePhoto('gallery')}
                  disabled={capturing}
                  className="w-full min-h-11 justify-center gap-2"
                >
                  <Upload className="h-4 w-4" />
                  <span>{t('progressPhotos.upload_from_gallery')}</span>
                </Button>
              </div>
            </div>
          ) : (
            <>
              <ProgressPhotosGallery
                photos={progressPhotos}
                onEdit={(photoId, updates) =>
                  updatePhotoMutation.mutateAsync({
                    photoId,
                    updates,
                  })
                }
                onDelete={(photoId) => deletePhotoMutation.mutateAsync(photoId)}
                onViewFullscreen={setFullscreenPhoto}
              />
              {progressPhotos.length >= 2 && (
                <div className="pt-4 border-t border-line">
                  <h3 className="font-display text-base font-bold text-accent mb-3">
                    {t('progressPhotos.comparison.title')}
                  </h3>
                  <ProgressComparison
                    photos={progressPhotos}
                    onClose={() => setShowComparison(false)}
                  />
                </div>
              )}
            </>
          )}

          {/* Modal de subida */}
          <AnimatePresence>
            {pendingPhotoFile && (
              <UploadProgressPhotoModal
                file={pendingPhotoFile}
                onClose={() => setPendingPhotoFile(null)}
                onSuccess={() => setPendingPhotoFile(null)}
              />
            )}
          </AnimatePresence>

          {/* Modal comparador */}
          <AnimatePresence>
            {showComparison && (
              <button
                type="button"
                className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm"
                onClick={(e) => {
                  if (e.target === e.currentTarget) setShowComparison(false);
                }}
                onKeyDown={(e) => {
                  if (e.key === 'Escape') setShowComparison(false);
                }}
                aria-modal="true"
                aria-labelledby="comparison-title"
              >
                <div
                  className="w-full max-w-4xl max-h-[90vh] overflow-y-auto rounded-2xl bg-canvas"
                  role="dialog"
                  aria-labelledby="comparison-title"
                >
                  <ProgressComparison
                    photos={progressPhotos}
                    onClose={() => setShowComparison(false)}
                    initialPhotoA={comparisonPhotos.photoA}
                    initialPhotoB={comparisonPhotos.photoB}
                  />
                </div>
              </button>
            )}
          </AnimatePresence>

          {/* Visor a pantalla completa */}
          <AnimatePresence>
            {fullscreenPhoto && (
              <button
                type="button"
                className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/80 backdrop-blur-sm"
                onClick={(e) => {
                  if (e.target === e.currentTarget) setFullscreenPhoto(null);
                }}
                onKeyDown={(e) => {
                  if (e.key === 'Escape') setFullscreenPhoto(null);
                }}
                aria-modal="true"
                aria-labelledby="fullscreen-title"
              >
                <div
                  className="w-full max-w-3xl max-h-[90vh] overflow-y-auto rounded-2xl bg-canvas"
                  role="dialog"
                  aria-labelledby="fullscreen-title"
                >
                  <div className="flex items-center justify-between p-4 border-b border-line">
                    <h2 id="fullscreen-title" className="font-display text-lg font-bold text-fg">
                      {t('progressPhotos.gallery.title')}
                    </h2>
                    <Button
                      variant="icon"
                      size="sm"
                      onClick={() => setFullscreenPhoto(null)}
                      aria-label={t('common.close')}
                    >
                      <X className="h-5 w-5" />
                    </Button>
                  </div>
                  <div className="p-4 space-y-4">
                    {fullscreenPhoto.signed_url && (
                      <div className="aspect-square rounded-lg overflow-hidden bg-surface-2">
                        <img
                          src={fullscreenPhoto.signed_url}
                          alt={t('progressPhotos.photo_alt', {
                            pose: t(`progressPhotos.pose.${fullscreenPhoto.pose}`),
                            date: fullscreenPhoto.photo_date,
                          })}
                          className="w-full h-full object-contain"
                        />
                      </div>
                    )}
                    <div className="space-y-2 text-sm">
                      <div className="flex items-center gap-2 text-fg-subtle">
                        <span className="px-2 py-0.5 rounded-full bg-surface-2 text-xs font-medium">
                          {t(`progressPhotos.pose.${fullscreenPhoto.pose}`)}
                        </span>
                        <time dateTime={fullscreenPhoto.photo_date}>
                          {new Date(fullscreenPhoto.photo_date + 'T00:00:00').toLocaleDateString(
                            'es',
                            { day: 'numeric', month: 'long', year: 'numeric' },
                          )}
                        </time>
                      </div>
                      {fullscreenPhoto.weight_kg !== null && (
                        <div className="font-medium text-accent tabular">
                          {t('progressPhotos.weight_label_with_value', {
                            weight: fullscreenPhoto.weight_kg,
                          })}
                        </div>
                      )}
                      {fullscreenPhoto.notes && (
                        <p className="text-fg-muted">{fullscreenPhoto.notes}</p>
                      )}
                    </div>
                    <div className="flex gap-2 pt-2">
                      <Button
                        variant="secondary"
                        size="sm"
                        className="flex-1"
                        onClick={() => {
                          setComparisonPhotos({ photoA: fullscreenPhoto });
                          setFullscreenPhoto(null);
                          setShowComparison(true);
                        }}
                      >
                        <RowHorizontal className="h-4 w-4" />
                        <span>{t('progressPhotos.compare_action')}</span>
                      </Button>
                      <Button
                        variant="primary"
                        size="sm"
                        className="flex-1"
                        onClick={() => {
                          setFullscreenPhoto(null);
                        }}
                      >
                        <span>{t('common.edit')}</span>
                      </Button>
                    </div>
                  </div>
                </div>
              </button>
            )}
          </AnimatePresence>
        </section>
      )}
    </Layout>
  );
}
