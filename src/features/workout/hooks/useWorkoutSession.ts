import { useCallback, useMemo, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useShallow } from 'zustand/react/shallow';
import { format } from 'date-fns';
import { es } from 'date-fns/locale';
import { useAuthStore } from '@features/auth/stores/authStore';
import { useWorkoutStore } from '@features/workout/stores/workoutStore';
import { useSettingsStore } from '@shared/stores/settingsStore';
import { useWeight } from '@shared/hooks/useWeight';
import { toLocalDateKey } from '@shared/lib/dateKeys';
import { calcular1RM } from '@shared/lib/brzycki';
import { loadStepFromSettings } from '@shared/hooks/useLoadStep';
import { useRoutineStore } from '@features/routine/stores/routineStore';
import { useRestTimerStore } from '@features/workout/stores/restTimerStore';
import { useProgressionStore } from '@features/routine/stores/progressionStore';
import type { LoadSuggestion } from '@features/stats/utils/autoregulation';
import {
  fetchExercises,
  fetchPersonalRecords,
  fetchExerciseNotes,
  saveExerciseNote,
  deleteExerciseNote,
  deleteExercise,
  fetchWorkoutsPaginated,
  fetchBodyMeasurements,
} from '@shared/api/queries';
import { bodyWeightAtDate } from '@features/workout/utils/bodyweight';
import { isBodyweightLoad, type LoadType } from '@shared/lib/loadType';
import {
  readSaveScope,
  writeSaveScope,
  resolveSaveScope,
  type SaveScope,
} from '@features/workout/lib/saveScopePreference';
import { pickDaily } from '@features/wearables/utils/pickDaily';
import {
  useWearableDaily,
  useWearableSleep,
} from '@features/wearables/hooks/useWearableConnections';
import { useExerciseAdvice } from '@features/stats/hooks/useExerciseAdvice';
import { useExerciseRepRange } from '@shared/hooks/useExerciseRepRange';
import { impact, notificationHaptic, ImpactStyle, NotificationType } from '@shared/lib/haptics';
import { celebrate } from '@shared/lib/celebration';
import { playSuccessChime } from '@shared/lib/alarm';
import { devError } from '@shared/lib/devtools';
import { isSetRowIntended, selectSetsForSave } from '@features/workout/lib/setValidation';
import { toast } from 'sonner';
import { registerBackAction } from '@shared/lib/backHandler';
import type { ExerciseNote, PersonalRecord } from '@shared/lib/types';

interface UseWorkoutSessionOptions {
  navigate: (path: string) => void;
}

export function useWorkoutSession({ navigate }: UseWorkoutSessionOptions) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const user = useAuthStore((s) => s.user);
  const activeExerciseId = useWorkoutStore((s) => s.activeExerciseId);
  const customExerciseName = useWorkoutStore((s) => s.customExerciseName);
  const sets = useWorkoutStore((s) => s.sets);
  const startedAt = useWorkoutStore((s) => s.startedAt);
  const sessionNotes = useWorkoutStore((s) => s.sessionNotes);
  const sessionRating = useWorkoutStore((s) => s.sessionRating);
  const {
    setActiveExercise,
    addSet,
    setSets,
    updateSet,
    removeSet,
    removeAllSets,
    saveWorkout,
    clearPersistedState,
    setSessionNotes: setSessionNotesStore,
    setSessionRating: setSessionRatingStore,
    setBodyweightContext,
  } = useWorkoutStore(
    useShallow((s) => ({
      setActiveExercise: s.setActiveExercise,
      addSet: s.addSet,
      setSets: s.setSets,
      updateSet: s.updateSet,
      removeSet: s.removeSet,
      removeAllSets: s.removeAllSets,
      saveWorkout: s.saveWorkout,
      clearPersistedState: s.clearPersistedState,
      setSessionNotes: s.setSessionNotes,
      setSessionRating: s.setSessionRating,
      setBodyweightContext: s.setBodyweightContext,
    })),
  );

  const {
    sound,
    restAutoStart,
    restDuration: defaultRest,
    restByExercise,
  } = useSettingsStore(
    useShallow((s) => ({
      sound: s.sound,
      restAutoStart: s.restAutoStart,
      restDuration: s.restDuration,
      restByExercise: s.restByExercise,
    })),
  );
  const { getActiveRoutine, getTodayRoutine, checkAndBackup } = useRoutineStore(
    useShallow((s) => ({
      getActiveRoutine: s.getActiveRoutine,
      getTodayRoutine: s.getTodayRoutine,
      checkAndBackup: s.checkAndBackup,
    })),
  );
  const routines = useRoutineStore((s) => s.routines);
  const activeRoutineId = useRoutineStore((s) => s.activeRoutineId);
  const { unit: weightUnit, convert } = useWeight();
  const startRestTimer = useRestTimerStore((s) => s.start);
  const startForExercise = useRestTimerStore((s) => s.startForExercise);
  const restTimerRunning = useRestTimerStore((s) => s.isRunning);

  const [message, setMessage] = useState('');
  const [messageTone, setMessageTone] = useState<'success' | 'error'>('error');
  const [copyConfirm, setCopyConfirm] = useState<{ reps: number; weight: number }[] | null>(null);
  const [saving, setSaving] = useState(false);
  const [saveSuccess, setSaveSuccess] = useState(false);
  const [setErrors, setSetErrors] = useState<Record<number, string>>({});
  const [focusSet, setFocusSet] = useState<{ index: number; nonce: number } | null>(null);
  const [showRating, setShowRating] = useState(false);
  const [showPlates, setShowPlates] = useState(false);
  const [saveDialog, setSaveDialog] = useState<{
    completedCount: number;
    pendingCount: number;
  } | null>(null);
  const [completed, setCompleted] = useState<{
    minutes: number;
    volume: string;
    sets: number;
    prLabel?: string;
  } | null>(null);
  const [showResumeBanner, setShowResumeBanner] = useState(() => {
    if (startedAt && sets.length > 0) {
      return Date.now() - new Date(startedAt).getTime() < 12 * 60 * 60 * 1000;
    }
    return false;
  });

  useEffect(() => {
    if (!showRating) return;
    return registerBackAction('workout-rating', () => setShowRating(false));
  }, [showRating]);

  useEffect(() => {
    if (!showPlates) return;
    return registerBackAction('workout-plates', () => setShowPlates(false));
  }, [showPlates]);

  useEffect(() => {
    if (!saveDialog) return;
    return registerBackAction('workout-save-dialog', () => setSaveDialog(null));
  }, [saveDialog]);

  const { data: exercises = [] } = useQuery({
    queryKey: ['exercises', user?.id],
    queryFn: () => fetchExercises(user?.id ?? ''),
    enabled: !!user?.id,
    staleTime: 1000 * 60 * 5,
  });

  const { data: personalRecordsList = [] } = useQuery({
    queryKey: ['personalRecords', user?.id],
    queryFn: () => fetchPersonalRecords(user?.id ?? ''),
    enabled: !!user?.id,
    staleTime: 1000 * 60 * 5,
  });

  const { data: exerciseNotes = [] } = useQuery({
    queryKey: ['exerciseNotes', user?.id, activeExerciseId],
    queryFn: () => fetchExerciseNotes(user?.id ?? '', activeExerciseId ?? ''),
    enabled: !!user?.id && !!activeExerciseId,
  });

  const isIdle = sets.length === 0 && !startedAt;

  const haySerieHecha = sets.some((s) => s.completed);

  const [contextoManual, setContextoManual] = useState<{ ex: string | null; abierto: boolean }>({
    ex: null,
    abierto: true,
  });
  const contextoAbierto =
    contextoManual.ex === (activeExerciseId ?? null) ? contextoManual.abierto : !haySerieHecha;
  const abrirContexto = (abierto: boolean) =>
    setContextoManual({ ex: activeExerciseId ?? null, abierto });

  const { data: lastWorkoutPage } = useQuery({
    queryKey: ['lastWorkoutFull', user?.id],
    queryFn: () => fetchWorkoutsPaginated(user?.id ?? '', null, 1),
    enabled: !!user?.id && isIdle,
    staleTime: 1000 * 60 * 5,
  });
  const lastWorkout = lastWorkoutPage?.workouts[0];

  const { data: wearableDaily } = useWearableDaily(7);
  const { data: wearableSleep } = useWearableSleep(7);
  const wearableDay = pickDaily(wearableDaily);

  const prsByExercise = useMemo(() => {
    const map: Record<string, PersonalRecord[]> = {};
    for (const pr of personalRecordsList) {
      (map[pr.exercise_id] ??= []).push(pr);
    }
    for (const k in map) map[k].sort((a, b) => a.rep_band - b.rep_band);
    return map;
  }, [personalRecordsList]);

  useEffect(() => {
    if (!user) {
      navigate('/login');
      return;
    }
    checkAndBackup(user.id);
    if (startedAt && sets.length > 0) {
      if (Date.now() - new Date(startedAt).getTime() >= 12 * 60 * 60 * 1000) {
        clearPersistedState();
      }
    }
  }, [user, navigate, checkAndBackup, startedAt, sets.length, clearPersistedState]);

  const selectedExercise = useMemo(
    () => exercises.find((e) => e.id === activeExerciseId),
    [exercises, activeExerciseId],
  );
  const platesLoadType = (selectedExercise?.load_type as LoadType | undefined) ?? 'external';
  const platesEquipment = selectedExercise?.equipment ?? null;

  const { data: bodyMeasurements = [] } = useQuery({
    queryKey: ['bodyMeasurements', user?.id],
    queryFn: () => fetchBodyMeasurements(user?.id ?? ''),
    enabled: !!user?.id,
    staleTime: 1000 * 60 * 30,
  });
  const currentBodyWeight = useMemo(
    () => bodyWeightAtDate(bodyMeasurements, toLocalDateKey(new Date())),
    [bodyMeasurements],
  );
  const isBodyweightExercise = isBodyweightLoad(selectedExercise?.load_type);

  const activeExerciseName = selectedExercise?.name || customExerciseName;
  const { repMin, repMax } = useExerciseRepRange(activeExerciseName);
  const exerciseAdvice = useExerciseAdvice(user?.id, activeExerciseId ?? undefined, {
    repMin,
    repMax,
    bodyweight: isBodyweightExercise,
    muscleGroup: selectedExercise?.muscle_group ?? undefined,
    equipment: selectedExercise?.equipment ?? null,
  });

  useEffect(() => {
    setBodyweightContext(isBodyweightExercise, currentBodyWeight);
  }, [isBodyweightExercise, currentBodyWeight, setBodyweightContext]);

  const currentPRs = useMemo(
    () => (activeExerciseId ? (prsByExercise[activeExerciseId] ?? []) : []),
    [activeExerciseId, prsByExercise],
  );
  const currentPR = useMemo(() => {
    if (!currentPRs.length) return null;
    return currentPRs.reduce((best, pr) => ((pr.one_rm ?? 0) > (best.one_rm ?? 0) ? pr : best));
  }, [currentPRs]);

  const activeRoutine = useMemo(
    () => getActiveRoutine(),
    [getActiveRoutine, routines, activeRoutineId],
  );
  const todayRoutine = useMemo(
    () => getTodayRoutine(),
    [getTodayRoutine, routines, activeRoutineId],
  );

  const weekdayName = useMemo(() => format(new Date(), 'EEEE', { locale: es }), []);

  const setSelection = useMemo(() => selectSetsForSave(sets), [sets]);

  const sessionVolume = useMemo(
    () =>
      setSelection.selected.reduce((sum, s) => {
        const w = isBodyweightExercise ? (currentBodyWeight ?? 0) + s.weightKg : s.weightKg;
        return sum + (s.reps ?? 0) * w;
      }, 0),
    [setSelection, isBodyweightExercise, currentBodyWeight],
  );

  const validSetCount = setSelection.selected.length;

  const bestEstimate = useMemo(() => {
    let best: { weightKg: number; e1rm: number } | null = null;
    for (const s of setSelection.selected) {
      if (sets[s.index]?.isWarmup) continue;
      const w = s.weightKg;
      const r = s.reps;
      if (r == null || w <= 0) continue;
      const e1rm = calcular1RM(w, r);
      if (!best || e1rm > best.e1rm) best = { weightKg: w, e1rm };
    }
    return best;
  }, [setSelection, sets]);

  const checkIsNewPR = useCallback(
    (weight: string, reps: string): boolean => {
      if (!currentPR) return false;
      const current1RM =
        currentPR.one_rm || calcular1RM(Number(currentPR.weight) || 0, Number(currentPR.reps) || 0);
      return calcular1RM(Number(weight) || 0, Number(reps) || 0) > current1RM;
    },
    [currentPR],
  );

  const handleSave = async (opts: { scope?: SaveScope } = {}) => {
    if (!user || saving) return;

    let scope = opts.scope;
    if (!scope) {
      const completedCount = sets.filter((s) => s.completed).length;
      const pendingCount = setSelection.selected.filter((s) => !sets[s.index].completed).length;
      const decision = resolveSaveScope({
        completedCount,
        pendingCount,
        stored: readSaveScope(),
      });
      if (decision === 'ask') {
        setSaveDialog({ completedCount, pendingCount });
        return;
      }
      scope = decision;
    }

    const onlyCompleted = scope === 'completed-only';
    setMessage('');

    const { selected, errors } = selectSetsForSave(sets, { onlyCompleted });
    setSetErrors(errors);

    const hasGenuineError = Object.keys(errors).some((key) => !key.includes('implausible_weight'));

    const failed = Object.keys(errors).map(Number);
    if (failed.length > 0 && hasGenuineError) {
      void notificationHaptic(NotificationType.Error);
      setMessage(
        t('workout.errors.sets_incomplete', {
          count: failed.length,
          numbers: failed.map((i) => i + 1).join(', '),
        }),
      );
      setMessageTone('error');
      setFocusSet((prev) => ({ index: failed[0], nonce: (prev?.nonce ?? 0) + 1 }));
      return;
    }
    if (!selected.length) {
      setMessage(t('workout.add_valid_set'));
      setMessageTone('error');
      return;
    }

    const summaryMinutes = startedAt
      ? Math.max(1, Math.round((Date.now() - new Date(startedAt).getTime()) / 60000))
      : 0;
    const summarySets = onlyCompleted
      ? selected.filter((s) => sets[s.index].completed).length
      : selected.length;
    const summaryVolume = `${convert(sessionVolume).toFixed(0)} ${weightUnit}`;

    setSaving(true);
    const result = await saveWorkout(user.id, {
      onlyCompleted,
      bodyweight: isBodyweightExercise,
      bodyWeightKg: currentBodyWeight,
    });
    setSaving(false);

    if (result.setErrors && Object.keys(result.setErrors).length > 0) {
      setSetErrors(result.setErrors);
      const first = Number(Object.keys(result.setErrors)[0]);
      setFocusSet((prev) => ({ index: first, nonce: (prev?.nonce ?? 0) + 1 }));
    }

    const recordProgression = () => {
      const name = selectedExercise?.name || customExerciseName.trim();
      if (!name) return;
      const valid = selected
        .filter((s) => s.reps != null && s.reps > 0)
        .filter((s) => isBodyweightExercise || s.weightKg > 0)
        .map((s) => ({ reps: s.reps as number, weight: s.weightKg }));
      if (valid.length === 0) return;
      const top = valid.reduce((a, b) =>
        b.weight > a.weight || (b.weight === a.weight && b.reps > a.reps) ? b : a,
      );
      const loadStepKg = loadStepFromSettings(selectedExercise?.equipment);
      useProgressionStore.getState().recordSession(
        name,
        { ...top, sessionReps: valid.map((s) => s.reps) },
        {
          repMin,
          repMax,
          bodyweight: isBodyweightExercise,
          incrementKg: loadStepKg,
        },
        [
          {
            name,
            muscleGroup: selectedExercise?.muscle_group ?? undefined,
            sets: valid.length,
          },
        ],
        1,
      );
      void useProgressionStore.getState().saveToDb(user.id);
    };

    if (result.error) {
      const texto = t(result.error.message);
      setMessage(texto);
      setMessageTone('error');
      toast.error(texto);
    } else if (result.queued) {
      recordProgression();
      setSaveSuccess(true);
      setMessage(t('workout.saved_offline'));
      setMessageTone('success');
      toast.success(t('workout.saved_offline'));
      void notificationHaptic(NotificationType.Success);
      setTimeout(() => setMessage(''), 2500);
      setTimeout(() => setSaveSuccess(false), 300);
    } else {
      setSaveSuccess(true);
      setMessage(t('workout.saved'));
      setMessageTone('success');
      toast.success(t('workout.saved'));
      void notificationHaptic(NotificationType.Success);
      if (sound) playSuccessChime();
      recordProgression();
      queryClient.invalidateQueries({ queryKey: ['workouts'], refetchType: 'all' });
      queryClient.invalidateQueries({ queryKey: ['recentSets'], refetchType: 'all' });
      queryClient.invalidateQueries({ queryKey: ['workoutsAndSets'], refetchType: 'all' });
      queryClient.invalidateQueries({ queryKey: ['personalRecords'], refetchType: 'all' });
      if (activeExerciseId) {
        queryClient.invalidateQueries({
          queryKey: ['lastExerciseSets', user.id, activeExerciseId],
          refetchType: 'all',
        });
      }

      let max1RM = 0;
      for (const s of selected) {
        if (s.reps == null || s.weightKg <= 0) continue;
        const e1rm = Math.round(calcular1RM(s.weightKg, s.reps));
        if (e1rm > max1RM && checkIsNewPR(String(s.weightKg), String(s.reps))) {
          max1RM = e1rm;
        }
      }

      let prLabel: string | undefined;
      if (max1RM > 0) {
        celebrate();
        void notificationHaptic(NotificationType.Success);
        const exerciseName = selectedExercise?.name || customExerciseName || 'Ejercicio';
        prLabel = `Nuevo PR: ${exerciseName} - ${convert(max1RM).toFixed(1)} ${weightUnit}`;
        setMessage(prLabel);
        setMessageTone('success');
      }

      setCompleted({
        minutes: summaryMinutes,
        volume: summaryVolume,
        sets: summarySets,
        prLabel,
      });

      setTimeout(() => setMessage(''), 2500);
      setTimeout(() => setSaveSuccess(false), 300);
    }
  };

  const chooseSaveScope = (scope: SaveScope) => {
    writeSaveScope(scope);
    setSaveDialog(null);
    void handleSave({ scope });
  };

  const handleAddSet = useCallback(() => {
    void impact(ImpactStyle.Light);
    const lastSet = sets.at(-1);
    const lastHasData = lastSet ? isSetRowIntended(lastSet) : false;
    addSet();
    if (restAutoStart && lastHasData && !restTimerRunning && defaultRest > 0) {
      const fallbackRest =
        restByExercise && selectedExercise?.is_compound
          ? Math.min(defaultRest * 2, 600)
          : defaultRest;
      if (activeExerciseId) {
        const setIndex = sets.length;
        startForExercise(activeExerciseId, setIndex);
      } else {
        startRestTimer(fallbackRest);
      }
    }
  }, [
    sets,
    addSet,
    restAutoStart,
    restTimerRunning,
    defaultRest,
    restByExercise,
    selectedExercise,
    activeExerciseId,
    startRestTimer,
    startForExercise,
  ]);

  const handleAddNextSet = useCallback(
    (data: { reps: string; weight: string; durationSeconds?: string; loadType?: string }) => {
      void impact(ImpactStyle.Light);
      const newSet = {
        id: crypto.randomUUID(),
        reps: data.reps,
        weight: data.weight,
        durationSeconds: data.durationSeconds ?? '',
        isWarmup: false,
        notes: '',
        rpe: '',
        rir: '',
        setType: 'normal' as const,
        completed: false,
        loadType: data.loadType,
        autofilled: true,
      };
      setSets([...sets, newSet]);
      if (restAutoStart && !restTimerRunning && defaultRest > 0) {
        const fallbackRest =
          restByExercise && selectedExercise?.is_compound
            ? Math.min(defaultRest * 2, 600)
            : defaultRest;
        if (activeExerciseId) {
          const setIndex = sets.length;
          startForExercise(activeExerciseId, setIndex);
        } else {
          startRestTimer(fallbackRest);
        }
      }
    },
    [
      sets,
      setSets,
      restAutoStart,
      restTimerRunning,
      defaultRest,
      restByExercise,
      selectedExercise,
      activeExerciseId,
      startRestTimer,
      startForExercise,
    ],
  );

  const [loggingMode, setLoggingMode] = useState<'reps' | 'time'>('reps');

  const exerciseKey = activeExerciseId ?? customExerciseName;
  const [prevExerciseKey, setPrevExerciseKey] = useState(exerciseKey);
  if (prevExerciseKey !== exerciseKey) {
    setPrevExerciseKey(exerciseKey);
    setLoggingMode('reps');
  }

  const applyCopiedSets = useCallback(
    (copied: { reps: number; weight: number }[]) => {
      setSets(
        copied.map((s) => ({
          id: crypto.randomUUID(),
          reps: String(s.reps),
          weight: String(s.weight),
          durationSeconds: '',
          notes: '',
          isWarmup: false,
          rpe: '',
          rir: '',
          setType: 'normal' as const,
          completed: false,
          autofilled: false,
        })),
      );
      void impact(ImpactStyle.Light);
    },
    [setSets],
  );

  const handleCopySets = useCallback(
    (copied: { reps: number; weight: number }[]) => {
      if (!copied.length) return;
      const hasRealData = sets.some((s) => s.reps.trim() !== '' || s.weight.trim() !== '');
      if (hasRealData) {
        setCopyConfirm(copied);
        return;
      }
      applyCopiedSets(copied);
    },
    [sets, applyCopiedSets],
  );

  const handleApplyAdvice = useCallback(
    (suggestion: LoadSuggestion) => {
      const weight = String(suggestion.weight);
      const reps = String(suggestion.reps);
      if (sets.length === 0) {
        addSet();
        updateSet(0, { weight, reps });
      } else {
        updateSet(sets.length - 1, { weight, reps });
      }
      void impact(ImpactStyle.Light);
    },
    [sets.length, addSet, updateSet],
  );

  const handleSaveNote = useCallback(
    async (text: string) => {
      if (!user || !activeExerciseId || !text) return;
      const tempId = `temp-${Date.now()}`;
      queryClient.setQueryData(
        ['exerciseNotes', user.id, activeExerciseId],
        (old: ExerciseNote[] = []) => [
          {
            id: tempId,
            note: text,
            exercise_id: activeExerciseId,
            user_id: user.id,
            created_at: new Date().toISOString(),
          },
          ...old,
        ],
      );
      try {
        const saved = await saveExerciseNote(user.id, activeExerciseId, text);
        queryClient.setQueryData(
          ['exerciseNotes', user.id, activeExerciseId],
          (old: ExerciseNote[] = []) => [saved, ...old.filter((n) => n.id !== tempId)],
        );
      } catch {
        queryClient.setQueryData(
          ['exerciseNotes', user.id, activeExerciseId],
          (old: ExerciseNote[] = []) => old.filter((n) => n.id !== tempId),
        );
        toast.error(t('workout.note_save_error'));
      }
    },
    [user, activeExerciseId, queryClient, t],
  );

  const handleDeleteNote = useCallback(
    async (noteId: string) => {
      if (!user || !activeExerciseId) return;
      queryClient.setQueryData(
        ['exerciseNotes', user.id, activeExerciseId],
        (old: ExerciseNote[] = []) => old.filter((n) => n.id !== noteId),
      );
      await deleteExerciseNote(noteId).catch(() => {
        queryClient.invalidateQueries({ queryKey: ['exerciseNotes', user.id, activeExerciseId] });
      });
    },
    [user, activeExerciseId, queryClient],
  );

  const handleDeleteExercise = useCallback(
    async (exId: string) => {
      try {
        await deleteExercise(exId);
        queryClient.invalidateQueries({ queryKey: ['exercises'] });
        queryClient.invalidateQueries({ queryKey: ['exerciseLibrary'] });
        setActiveExercise(null);
        toast.success(t('workout.delete_exercise_done'));
      } catch (err) {
        devError('Error deleting exercise:', err);
        const code = (err as { code?: string } | null)?.code;
        toast.error(
          code === '23503'
            ? t('workout.delete_exercise_in_use')
            : t('workout.delete_exercise_failed'),
        );
      }
    },
    [queryClient, setActiveExercise, t],
  );

  return {
    // State
    user,
    exercises,
    personalRecordsList,
    exerciseNotes,
    lastWorkout,
    wearableDaily,
    wearableSleep,
    wearableDay,
    bodyMeasurements,
    sets,
    startedAt,
    sessionNotes,
    sessionRating,
    activeExerciseId,
    customExerciseName,
    selectedExercise,
    platesLoadType,
    platesEquipment,
    currentBodyWeight,
    isBodyweightExercise,
    activeExerciseName,
    repMin,
    repMax,
    exerciseAdvice,
    prsByExercise,
    currentPRs,
    currentPR,
    activeRoutine,
    todayRoutine,
    weekdayName,
    setSelection,
    sessionVolume,
    validSetCount,
    bestEstimate,
    setErrors,
    setSetErrors,
    focusSet,
    setFocusSet,
    showRating,
    setShowRating,
    showPlates,
    setShowPlates,
    saveDialog,
    setSaveDialog,
    saveSuccess,
    setSaveSuccess,
    completed,
    setCompleted,
    showResumeBanner,
    setShowResumeBanner,
    contextoManual,
    setContextoManual,
    contextoAbierto,
    abrirContexto,
    haySerieHecha,
    isIdle,
    loggingMode,
    setLoggingMode,
    message,
    setMessage,
    messageTone,
    setMessageTone,
    copyConfirm,
    setCopyConfirm,
    saving,
    setSaving,
    // Actions
    setActiveExercise,
    addSet,
    setSets,
    updateSet,
    removeSet,
    removeAllSets,
    clearPersistedState,
    setSessionNotes: setSessionNotesStore,
    setSessionRating: setSessionRatingStore,
    setBodyweightContext,
    handleSave,
    chooseSaveScope,
    handleAddSet,
    handleAddNextSet,
    handleCopySets,
    handleApplyAdvice,
    handleSaveNote,
    handleDeleteNote,
    handleDeleteExercise,
    checkIsNewPR,
  };
}
