import { useCallback, useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useNavigate } from 'react-router';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useShallow } from 'zustand/react/shallow';
import { toast } from 'sonner';
import { useAuthStore } from '@features/auth/stores/authStore';
import {
  useRoutineStore,
  dayLabels,
  localDay,
  splitRoutinesByHidden,
  PREDEFINED_ROUTINES,
} from '@features/routine/stores/routineStore';
import { useRoutineSessionStore } from '@features/routine/stores/routineSessionStore';
import { useProgressionStore } from '@features/routine/stores/progressionStore';
import { useSettingsStore } from '@shared/stores/settingsStore';
import { Layout } from '@app/components/Layout';
import type {
  Routine,
  DayOfWeek,
  DayRoutine,
  RoutineExercise,
} from '@features/routine/stores/routineStore';
import { fetchExercises, fetchRecentSets } from '@shared/api/queries';
import { useWeight } from '@shared/hooks/useWeight';
import { isBodyweightLoad } from '@shared/lib/loadType';
import { normalizeExerciseName } from '@shared/lib/progressionCycle';
import { weightToInput } from '@shared/lib/weight';
import type { Exercise } from '@shared/lib/types';
import { SortableExerciseList } from '@features/routine/components/SortableExerciseList';
import { RoutineExerciseEditor } from '@features/routine/components/RoutineExerciseEditor';
import { RoutineSession } from '@features/routine/components/RoutineSession';
import { SectionHeader, BottomSheet, ConfirmDialog } from '@shared/components/ui';
import { EmptyState } from '@shared/components/EmptyStates';
import { ExerciseSelector } from '@shared/components/ExerciseSelector';
import { useRoutineTransfer } from '@features/routine/hooks/useRoutineTransfer';
import { Printer, Share, Upload, Calendar, Eye, EyeOff } from '@shared/components/icons';
import { formatShortDay } from '@shared/lib/formatDate';

const DAYS = Object.keys(dayLabels) as DayOfWeek[];

export function RoutinePage() {
  const { t, i18n } = useTranslation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const user = useAuthStore((s) => s.user);
  const routines = useRoutineStore((s) => s.routines);
  const activeRoutineId = useRoutineStore((s) => s.activeRoutineId);
  // Suscripcion (y no `getState`) para que la tarjeta repinte al programar.
  const schedule = useRoutineStore((s) => s.schedule);
  const hiddenRoutineIds = useRoutineStore((s) => s.hiddenRoutineIds);
  const {
    setActiveRoutine,
    scheduleRoutine,
    unscheduleRoutine,
    hideRoutine,
    unhideRoutine,
    addRoutine,
    cloneRoutine,
    deleteRoutine,
    loadFromDb,
    checkAndBackup,
    getActiveRoutine,
    getTodayRoutine,
    getDayName,
    getSourceDay,
    getRoutineDay,
    moveRoutineDay,
    resetWeekPlan,
  } = useRoutineStore(
    useShallow((s) => ({
      setActiveRoutine: s.setActiveRoutine,
      scheduleRoutine: s.scheduleRoutine,
      unscheduleRoutine: s.unscheduleRoutine,
      hideRoutine: s.hideRoutine,
      unhideRoutine: s.unhideRoutine,
      addRoutine: s.addRoutine,
      cloneRoutine: s.cloneRoutine,
      deleteRoutine: s.deleteRoutine,
      loadFromDb: s.loadFromDb,
      checkAndBackup: s.checkAndBackup,
      getActiveRoutine: s.getActiveRoutine,
      getTodayRoutine: s.getTodayRoutine,
      getSourceDay: s.getSourceDay,
      getRoutineDay: s.getRoutineDay,
      moveRoutineDay: s.moveRoutineDay,
      resetWeekPlan: s.resetWeekPlan,
      getDayName: s.getDayName,
    })),
  );

  const { data: exercises = [] } = useQuery({
    queryKey: ['exercises', user?.id],
    queryFn: () => fetchExercises(user?.id),
    enabled: !!user?.id,
  });

  const { unit: weightUnit } = useWeight();
  const autoFillWeights = useSettingsStore((s) => s.autoFillWeights);
  // Series recientes (con el nombre del ejercicio) para el auto-relleno: con
  // solo recorrerlas en orden se saca el último peso usado de cada ejercicio.
  const { data: recentSets = [] } = useQuery({
    queryKey: ['recentSets', user?.id],
    queryFn: () => fetchRecentSets(user?.id ?? ''),
    enabled: !!user?.id && autoFillWeights,
    staleTime: 1000 * 60 * 5,
  });

  const startSession = useRoutineSessionStore((s) => s.start);
  const sessionStartedAt = useRoutineSessionStore((s) => s.startedAt);
  const sessionExerciseCount = useRoutineSessionStore((s) => s.exercises.length);
  const sessionActive = sessionStartedAt !== null && sessionExerciseCount > 0;

  const [selectedDay, setSelectedDay] = useState<DayOfWeek>(getDayName());
  const [showCreate, setShowCreate] = useState(false);
  const [showHidden, setShowHidden] = useState(false);
  /**
   * Se esta mirando el selector teniendo ya una rutina activa.
   *
   * Es estado de la pantalla, no del entrenamiento: «Cambiar» abre la lista,
   * pero la rutina no se pierde hasta elegir otra.
   */
  const [eligiendo, setEligiendo] = useState(false);
  /** Rutina cuyo calendario se esta editando, o null si el dialogo esta cerrado. */
  const [schedulingId, setSchedulingId] = useState<string | null>(null);
  const [scheduleDraft, setScheduleDraft] = useState('');
  const [newRoutineName, setNewRoutineName] = useState('');
  const [newRoutineDesc, setNewRoutineDesc] = useState('');
  const [showExercisePicker, setShowExercisePicker] = useState(false);
  const [showMovePicker, setShowMovePicker] = useState(false);
  /** Id de la rutina pendiente de confirmar su borrado; null = nada que borrar. */
  const [routineToDelete, setRoutineToDelete] = useState<string | null>(null);
  /**
   * Posición del ejercicio que se está editando dentro del día; null = cerrado.
   *
   * Se guarda el índice y no el objeto para que la hoja siempre lea del store:
   * con una copia, editar y volver a abrir enseñaría lo de antes.
   */
  const [editingIndex, setEditingIndex] = useState<number | null>(null);

  useEffect(() => {
    if (!user) {
      navigate('/login');
      return;
    }
    loadFromDb(user.id);
    checkAndBackup(user.id);
  }, [user, navigate, loadFromDb, checkAndBackup]);

  const activeRoutine = getActiveRoutine();
  const { shareRoutineFile, printRoutine, importRoutineFile } = useRoutineTransfer();
  const todayRoutine = getTodayRoutine();

  /**
   * Obtiene todos los días de la rutina activa que tienen ejercicios.
   * Devuelve un array de tuplas [dayKey, dayName, dayRoutine] ordenado por DAY_ORDER.
   */
  const routineDaysWithExercises = useMemo(() => {
    if (!activeRoutine) return [];
    return DAYS.map((day) => {
      const dr = activeRoutine.days[day];
      return dr?.exercises?.length
        ? ([day, dr.name ?? t(`routine.days.${day}`), dr] as const)
        : null;
    }).filter((x): x is [DayOfWeek, string, DayRoutine] => x !== null);
  }, [activeRoutine, t]);

  /**
   * Días que tienen ejercicios en la rutina (claves: 'monday', 'tuesday', etc.)
   * para mostrar en el indicador superior: "L · M · X · J · V"
   */
  const activeDayKeys = routineDaysWithExercises.map(([day]) => day);

  /**
   * Formatea las claves de día como "L · M · X · J · V" para el indicador.
   */
  const formatActiveDays = (keys: DayOfWeek[]) =>
    keys.map((d) => t(`routine.days.${d}`).slice(0, 1)).join(' · ');

  // Suscribirse al plan (y no solo leerlo con el getter) es lo que hace que la
  // pantalla se repinte al mover un dia.
  const weekPlan = useRoutineStore((s) => s.weekPlan);
  const planMap = useRoutineStore.getState().getWeekPlan()?.map ?? null;
  void weekPlan;

  /**
   * Dia de la rutina cuyo contenido se ve en el dia seleccionado. Con la semana
   * reorganizada no coinciden: el viernes puede estar enseñando el lunes, y
   * editar ahi tiene que escribir en el lunes de la rutina, no crear una copia.
   * `null` = este dia quedo libre al mover su entreno a otro sitio.
   */
  const sourceDay = getSourceDay(selectedDay);
  const dayRoutine = getRoutineDay(selectedDay);
  const dayExercises = dayRoutine?.exercises ?? [];
  /**
   * El ejercicio abierto en la hoja de edición.
   *
   * Se resuelve por índice contra la lista actual: si el día cambia o el
   * ejercicio ya no está, sale `null` y la hoja se cierra sola en vez de
   * escribir sobre el que haya caído en esa posición.
   */
  const editingExercise = editingIndex != null ? (dayExercises[editingIndex] ?? null) : null;

  /**
   * Siguiente cambio del calendario: la fecha futura mas cercana que no sea la
   * rutina que ya esta activa. Es lo unico del calendario que interesa cuando
   * no se esta eligiendo rutina.
   */
  const nextScheduled = (() => {
    const today = localDay();
    const upcoming = Object.entries(schedule)
      .filter(([id, date]) => date > today && id !== activeRoutineId)
      .sort((a, b) => a[1].localeCompare(b[1]))[0];
    if (!upcoming) return null;
    const routine = routines.find((r) => r.id === upcoming[0]);
    return routine ? { name: routine.name, date: upcoming[1] } : null;
  })();

  // El guardado remoto fallaba en silencio: la rutina quedaba solo en local y
  // desaparecía en la siguiente carga. Ahora se avisa al usuario.
  const persistRoutines = useCallback(async (): Promise<boolean> => {
    if (!user) return false;
    const ok = await useRoutineStore.getState().saveToDb(user.id);
    if (!ok) toast.error(t('routine.save_failed'));
    return ok;
  }, [user, t]);

  /**
   * Mover el entreno del dia visible a otro dia de esta semana. La rutina no se
   * toca: lo que cambia es el plan de la semana, que caduca solo el lunes.
   */
  const handleMoveDay = (to: DayOfWeek) => {
    moveRoutineDay(selectedDay, to);
    setShowMovePicker(false);
    setSelectedDay(to);
    void persistRoutines();
    toast.success(t('routine.move_done', { day: t(`routine.days.${to}`) }));
  };

  const handleRestoreWeek = () => {
    resetWeekPlan();
    void persistRoutines();
    toast.success(t('routine.week_restored'));
  };

  const handleSelectRoutine = (routineId: string) => {
    setActiveRoutine(routineId);
    setEligiendo(false);
    void persistRoutines();
  };

  const openScheduler = (e: React.MouseEvent, routineId: string) => {
    e.stopPropagation();
    setScheduleDraft(schedule[routineId] ?? '');
    setSchedulingId(routineId);
  };

  const handleSaveSchedule = () => {
    if (!schedulingId || !scheduleDraft) return;
    scheduleRoutine(schedulingId, scheduleDraft);
    setSchedulingId(null);
    void persistRoutines();
    toast.success(
      t('routine.schedule_saved', { date: formatShortDay(scheduleDraft, i18n.language) }),
    );
  };

  const handleClearSchedule = () => {
    if (!schedulingId) return;
    unscheduleRoutine(schedulingId);
    setSchedulingId(null);
    void persistRoutines();
    toast.success(t('routine.schedule_cleared'));
  };

  const handleUseAsTemplate = (e: React.MouseEvent, routineId: string) => {
    e.stopPropagation();
    const newId = cloneRoutine(routineId);
    if (!newId) return;
    setActiveRoutine(newId);
    void persistRoutines();
    toast.success(t('routine.cloned'));
  };

  /**
   * Restablece una rutina a su plantilla predefinida original.
   * Busca la plantilla por ID base (p.ej. 'franvi' para 'Pivote — 5 días'),
   * elimina copias custom con nombre similar y clona la plantilla limpia.
   */
  const handleResetToTemplate = async (e: React.MouseEvent, routineId: string) => {
    e.stopPropagation();
    const store = useRoutineStore.getState();
    const routine = store.routines.find((r) => r.id === routineId);
    if (!routine) return;

    // Buscar plantilla predefinida que coincida (por nombre base o ID conocido)
    const predefined = PREDEFINED_ROUTINES.find((pr) => {
      const baseName = pr.name.replace(/\s*[—-]\s*\d+\s*d[íi]as?.*$/, '').trim();
      const routineBaseName = routine.name
        .replace(/\s*\(copia\)$/, '')
        .replace(/\s*[—-]\s*\d+\s*d[íi]as?.*$/, '')
        .trim();
      return baseName === routineBaseName || pr.id === routineId.replace(/^custom-\d+$/, '');
    });

    if (!predefined) {
      toast.error(t('routine.template_not_found'));
      return;
    }

    // Eliminar todas las copias custom con nombre similar
    const baseName = predefined.name.replace(/\s*[—-]\s*\d+\s*d[íi]as?.*$/, '').trim();
    const copiesToDelete = store.routines.filter(
      (r) =>
        r.isCustom &&
        r.name
          .replace(/\s*\(copia\)$/, '')
          .replace(/\s*[—-]\s*\d+\s*d[íi]as?.*$/, '')
          .trim() === baseName,
    );
    for (const copy of copiesToDelete) {
      store.deleteRoutine(copy.id);
    }

    // Clonar la plantilla predefinida limpia
    const newId = store.cloneRoutine(predefined.id, predefined.name);
    if (!newId) {
      toast.error(t('routine.clone_failed'));
      return;
    }

    store.setActiveRoutine(newId);
    await persistRoutines();
    toast.success(t('routine.reset_to_template'));
  };

  const handleCreateRoutine = () => {
    if (!newRoutineName.trim()) return;

    const newRoutine: Routine = {
      id: `custom-${Date.now()}`,
      name: newRoutineName,
      description: newRoutineDesc || t('routine.custom_default_desc'),
      isCustom: true,
      createdAt: new Date().toISOString(),
      days: {
        monday: { name: 'Lunes', exercises: [] },
        tuesday: { name: 'Martes', exercises: [] },
        wednesday: { name: 'Miércoles', exercises: [] },
        thursday: { name: 'Jueves', exercises: [] },
        friday: { name: 'Viernes', exercises: [] },
        saturday: { name: 'Sábado', exercises: [] },
        sunday: { name: 'Domingo', exercises: [] },
      },
    };

    addRoutine(newRoutine);
    setActiveRoutine(newRoutine.id);
    setNewRoutineName('');
    setNewRoutineDesc('');
    setShowCreate(false);

    void persistRoutines();
  };

  const handleDeleteRoutine = async (id: string) => {
    // Guardar copia local por si falla el borrado remoto
    const store = useRoutineStore.getState();
    const routineToDelete = store.routines.find((r) => r.id === id);

    deleteRoutine(id);
    setRoutineToDelete(null);

    const ok = await persistRoutines();
    if (!ok && routineToDelete) {
      // Si falló el guardado en Supabase, restaurar localmente y avisar
      store.addRoutine(routineToDelete);
      toast.error(t('routine.delete_failed'));
    } else {
      toast.success(t('routine.deleted'));
    }
  };

  // Las plantillas no se pueden guardar en la nube tal cual: editar una la
  // convierte automáticamente en rutina propia para que el cambio no se pierda
  // al reiniciar la app.
  const ensureEditableRoutine = useCallback((): string | null => {
    const store = useRoutineStore.getState();
    const routine = store.getActiveRoutine();
    if (!routine) return null;
    if (routine.isCustom) return routine.id;

    const newId = store.cloneRoutine(routine.id);
    if (!newId) return null;
    store.setActiveRoutine(newId);
    toast.success(t('routine.cloned'));
    void persistRoutines();
    return newId;
  }, [t, persistRoutines]);

  /**
   * `perSide` se **propone**, no se impone.
   *
   * `is_bilateral === false` significa que el ejercicio se hace un lado cada vez
   * (zancada, remo a una mano), y ahí lo normal es que el objetivo sea por lado.
   * Queda guardado en el plan y editable: la misma zancada se puede planificar
   * «12 por lado» o «12 en total alternando», y eso lo decide quien entrena.
   */
  const addExerciseToDay = (
    day: DayOfWeek,
    exerciseName: string,
    isBilateral?: boolean | null,
    loadType?: string,
  ) => {
    const editableId = ensureEditableRoutine();
    if (!editableId) return;

    const routine = useRoutineStore.getState().routines.find((r) => r.id === editableId);
    if (!routine) return;

    const nuevo: RoutineExercise = {
      name: exerciseName,
      sets: 3,
      reps: '10-12',
      ...(isBilateral === false ? { perSide: true } : {}),
      ...(loadType && loadType !== 'external'
        ? { load_type: loadType as RoutineExercise['load_type'] }
        : {}),
    };

    const updatedDays = { ...routine.days };
    updatedDays[day] = {
      ...updatedDays[day],
      exercises: [...updatedDays[day].exercises, nuevo],
    };

    useRoutineStore.getState().updateRoutine(editableId, { days: updatedDays });

    void persistRoutines();
  };

  /** El ejercicio anterior al índice dado, o `null` si es el primero. */
  const updatedDaysAnterior = (lista: RoutineExercise[], index: number) =>
    index > 0 ? (lista[index - 1] ?? null) : null;

  /** Reemplaza un ejercicio del día por su versión editada. */
  const updateExerciseInDay = (day: DayOfWeek, index: number, next: RoutineExercise) => {
    const editableId = ensureEditableRoutine();
    if (!editableId) return;

    const routine = useRoutineStore.getState().routines.find((r) => r.id === editableId);
    if (!routine) return;

    const anterior = index > 0 ? updatedDaysAnterior(routine.days[day].exercises, index) : null;

    const updatedDays = { ...routine.days };
    updatedDays[day] = {
      ...updatedDays[day],
      exercises: updatedDays[day].exercises.map((ex, i) => {
        if (i === index) return next;
        // Un grupo lo forman DOS filas. El editor solo devuelve la que se estaba
        // editando, así que al encadenar hay que escribir el id también en la
        // de arriba: sin esto el grupo existía a medias —una fila con id y la
        // otra sin él— y `groupPlanExercises`, que exige que coincidan, no
        // pintaba la superserie por ninguna parte.
        if (i === index - 1 && next.supersetId && anterior?.supersetId !== next.supersetId) {
          return { ...ex, supersetId: next.supersetId };
        }
        return ex;
      }),
    };

    useRoutineStore.getState().updateRoutine(editableId, { days: updatedDays });

    void persistRoutines();
  };

  const handleExerciseSelected = (exerciseId: string) => {
    const cached = queryClient.getQueryData<Exercise[]>(['exercises', user?.id]) ?? exercises;
    const exercise = cached.find((e) => e.id === exerciseId);
    if (!exercise) return;
    addExerciseToDay(
      sourceDay ?? selectedDay,
      exercise.name,
      exercise.is_bilateral,
      exercise.load_type,
    );
    setShowExercisePicker(false);
  };

  const removeExerciseFromDay = (day: DayOfWeek, index: number) => {
    const editableId = ensureEditableRoutine();
    if (!editableId) return;

    const routine = useRoutineStore.getState().routines.find((r) => r.id === editableId);
    if (!routine) return;

    const updatedDays = { ...routine.days };
    updatedDays[day] = {
      ...updatedDays[day],
      exercises: updatedDays[day].exercises.filter((_, i) => i !== index),
    };

    useRoutineStore.getState().updateRoutine(editableId, { days: updatedDays });

    void persistRoutines();
  };

  const reorderDay = (day: DayOfWeek, next: RoutineExercise[]) => {
    const editableId = ensureEditableRoutine();
    if (!editableId) return;

    const routine = useRoutineStore.getState().routines.find((r) => r.id === editableId);
    if (!routine) return;

    const updatedDays = { ...routine.days };
    updatedDays[day] = { ...updatedDays[day], exercises: next };

    useRoutineStore.getState().updateRoutine(editableId, { days: updatedDays });

    void persistRoutines();
  };

  // Auto-relleno: precarga en cada ejercicio el peso que sugiere el ciclo de
  // progresión (carga de trabajo actual, con la reducción de descarga si toca).
  // Sin ciclo todavía, usa el último peso registrado de la última sesión. En
  // peso corporal no se rellena carga: solo las reps, que ya van de la plantilla.
  const buildPrefills = useCallback(
    (routine: Routine, day: DayOfWeek): Record<string, string> => {
      const prefills: Record<string, string> = {};
      if (!autoFillWeights || !user) return prefills;

      const lastByExercise = new Map<string, number>();
      for (const s of recentSets) {
        const name = s.exercise?.name;
        if (!name || s.is_warmup || !Number.isFinite(s.weight) || s.weight <= 0) continue;
        const key = normalizeExerciseName(name);
        if (!lastByExercise.has(key)) lastByExercise.set(key, s.weight);
      }

      const catalogByName = new Map(exercises.map((e) => [normalizeExerciseName(e.name), e]));

      for (const ex of routine.days[day].exercises) {
        const key = normalizeExerciseName(ex.name);
        const isBodyweight = isBodyweightLoad(catalogByName.get(key)?.load_type);
        if (isBodyweight) continue;
        const weight = useProgressionStore
          .getState()
          .prefillWeightFor(ex.name, lastByExercise.get(key) ?? null);
        if (weight === null || weight <= 0) continue;
        prefills[key] = weightToInput(weight, weightUnit);
      }
      return prefills;
    },
    [autoFillWeights, user, recentSets, exercises, weightUnit],
  );

  const handleStartSession = useCallback(
    (routine: Routine, day: DayOfWeek, dayRoutine: DayRoutine) => {
      const prefills = buildPrefills(routine, day);
      startSession(routine, day, dayRoutine, prefills);
    },
    [buildPrefills, startSession],
  );

  // El selector solo pinta las visibles. `routines` se queda entera en el store
  // a proposito: la rutina activa y el calendario resuelven por id contra ella,
  // asi que ocultar una plantilla nunca rompe lo que ya estaba en marcha.
  const { visible: routinesVisibles, hidden: routinesOcultas } = useMemo(
    () => splitRoutinesByHidden(routines, hiddenRoutineIds),
    [routines, hiddenRoutineIds],
  );

  return (
    <Layout>
      {sessionActive && user ? (
        <RoutineSession userId={user.id} exercises={exercises} />
      ) : /* Se decide con la rutina ya resuelta, no con el id: si el id apunta a
             una rutina que ya no esta —borrada, reimportada con otro id, o
             perdida en una sincronizacion— la pantalla entraba igualmente en la
             rama de «hay rutina activa» y pintaba una cabecera sin nombre, sin
             plan del dia y sin manera de elegir otra. Sin rutina de verdad, lo
             que toca es el selector. */
      !activeRoutine || eligiendo ? (
        <>
          <SectionHeader title={t('routine.select')} />

          {/* Con una rutina ya activa, entrar aqui es mirar, no renunciar a
              ella. Antes «Cambiar» la desactivaba en el acto: quien entraba por
              curiosidad y volvia atras se quedaba sin rutina y sin plan del
              dia, y si ademas estaba oculta ya no salia en esta lista. */}
          {activeRoutine && (
            <button
              type="button"
              onClick={() => setEligiendo(false)}
              className="w-full min-h-11 mb-3 label-caps rounded-pill bg-surface-2 text-fg-muted active:scale-[0.98] transition-transform"
            >
              {t('routine.keep_current')}
            </button>
          )}

          <div className="space-y-3">
            {routinesVisibles.map((routine) => (
              <div
                key={routine.id}
                role="button"
                tabIndex={0}
                onClick={() => handleSelectRoutine(routine.id)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    handleSelectRoutine(routine.id);
                  }
                }}
                className="p-4 rounded-card cursor-pointer transition-all active:scale-[0.99] bg-surface border border-line"
              >
                {!routine.isCustom && (
                  <span className="label-caps inline-block px-1.5 py-0.5 mb-2 rounded-pill bg-surface-3 text-fg-muted">
                    {t('routine.predefined')}
                  </span>
                )}
                {schedule[routine.id] && (
                  <span className="label-caps inline-flex items-center gap-1 px-1.5 py-0.5 mb-2 ml-1 rounded-pill bg-surface-3 text-accent">
                    <Calendar className="w-3 h-3" aria-hidden="true" />
                    {t('routine.starts_on', {
                      date: formatShortDay(schedule[routine.id], i18n.language),
                    })}
                  </span>
                )}
                {/* Las predefinidas llevan tres controles y el de plantilla es
                    ancho: si comparten linea con el texto, el nombre parte en
                    dos y la descripcion queda estrangulada bajo los botones.
                    Por eso ahi el texto se queda la fila entera (basis-full) y
                    los controles bajan debajo. Las personalizadas solo tienen
                    dos iconos y caben al lado sin apreturas. */}
                <div className="flex items-center gap-3 flex-wrap">
                  <div className={`min-w-0 flex-1 ${routine.isCustom ? '' : 'basis-full'}`}>
                    <div className="text-data font-display font-bold text-fg">{routine.name}</div>
                    <div className="text-xs mt-1 text-fg-subtle">{routine.description}</div>
                  </div>
                  <div className="flex items-center gap-2 ml-auto">
                    <button
                      type="button"
                      onClick={(e) => openScheduler(e, routine.id)}
                      aria-label={t('routine.schedule_action', { name: routine.name })}
                      title={t('routine.schedule_short')}
                      className="flex-shrink-0 w-11 h-11 flex items-center justify-center rounded-pill bg-surface-2 text-fg-muted active:scale-[0.98] transition-transform"
                    >
                      <Calendar className="w-4 h-4" aria-hidden="true" />
                    </button>
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        hideRoutine(routine.id);
                        // El icono no lleva texto y la rutina desaparece: sin
                        // este aviso, quien no supiera qué hacía el ojo se
                        // quedaba creyendo que la había borrado. El deshacer
                        // cubre además el toque de más sobre una lista que se
                        // recoloca bajo el dedo.
                        toast(t('routine.hidden_done', { name: routine.name }), {
                          action: {
                            label: t('routine.hidden_undo'),
                            onClick: () => unhideRoutine(routine.id),
                          },
                        });
                      }}
                      aria-label={t('routine.hide_action', { name: routine.name })}
                      title={t('routine.hide_short')}
                      className="flex-shrink-0 w-11 h-11 flex items-center justify-center rounded-pill bg-surface-2 text-fg-muted active:scale-[0.98] transition-transform"
                    >
                      <EyeOff className="w-4 h-4" aria-hidden="true" />
                    </button>
                    {!routine.isCustom && (
                      <button
                        type="button"
                        onClick={(e) => handleUseAsTemplate(e, routine.id)}
                        className="flex-shrink-0 min-h-11 label-caps px-3 py-1.5 rounded-pill bg-surface-2 text-accent active:scale-[0.98] transition-transform"
                      >
                        {t('routine.use_template')}
                      </button>
                    )}
                  </div>
                </div>
              </div>
            ))}
          </div>

          {/* Ocultar tiene que poder deshacerse desde el mismo sitio: si la
              vuelta atras viviera en Ajustes, esconder una plantilla seria un
              viaje de ida para quien no supiera donde buscar. */}
          {routinesOcultas.length > 0 && (
            <div className="mt-5">
              <button
                type="button"
                onClick={() => setShowHidden((v) => !v)}
                aria-expanded={showHidden}
                className="w-full min-h-11 flex items-center justify-center gap-2 rounded-pill text-xs bg-surface-2 text-fg-muted active:scale-[0.98] transition-transform"
              >
                <Eye className="w-4 h-4" aria-hidden="true" />
                {showHidden
                  ? t('routine.hidden_collapse')
                  : t('routine.hidden_show', { count: routinesOcultas.length })}
              </button>

              {showHidden && (
                <div className="mt-3 space-y-2">
                  <p className="text-xs text-fg-subtle">{t('routine.hidden_hint')}</p>
                  {routinesOcultas.map((routine) => (
                    <div
                      key={routine.id}
                      className="p-3 rounded-card bg-surface border border-line flex justify-between items-center gap-3"
                    >
                      <div className="min-w-0">
                        <div className="text-sm font-display font-bold text-fg-muted truncate">
                          {routine.name}
                        </div>
                        {/* Una rutina escondida y programada sigue entrando
                            sola el dia que le toque: el calendario resuelve por
                            id y no mira lo oculto. Sin esta marca, el cambio
                            llegaba sin ningun aviso previo. */}
                        {schedule[routine.id] && (
                          <span className="label-caps inline-flex items-center gap-1 mt-1 px-1.5 py-0.5 rounded-pill bg-surface-3 text-accent">
                            <Calendar className="w-3 h-3" aria-hidden="true" />
                            {t('routine.starts_on', {
                              date: formatShortDay(schedule[routine.id], i18n.language),
                            })}
                          </span>
                        )}
                        <div className="text-xs mt-0.5 text-fg-subtle truncate">
                          {routine.description}
                        </div>
                      </div>
                      <button
                        type="button"
                        onClick={() => unhideRoutine(routine.id)}
                        aria-label={t('routine.unhide_action', { name: routine.name })}
                        className="flex-shrink-0 min-h-11 label-caps px-3 py-1.5 rounded-pill bg-surface-2 text-accent active:scale-[0.98] transition-transform"
                      >
                        {t('routine.unhide_short')}
                      </button>
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}

          <button
            type="button"
            onClick={() => setShowCreate(true)}
            className="w-full mt-5 min-h-12 rounded-pill text-sm font-display font-bold uppercase tracking-[0.12em] bg-accent text-accent-fg shadow-btn-accent active:scale-[0.98] transition-transform"
          >
            {t('routine.create_custom')}
          </button>

          {/* Recibir la rutina de alguien: entra como una más, nunca sustituye
              a las que ya hay. */}
          <label className="w-full mt-2.5 min-h-12 flex items-center justify-center gap-2 rounded-pill label-caps bg-surface-2 text-fg-muted cursor-pointer active:scale-[0.98] transition-transform">
            <Upload className="w-4 h-4 text-accent" aria-hidden="true" />
            {t('routine.import_file')}
            <input
              type="file"
              accept=".json,application/json"
              onChange={importRoutineFile}
              className="hidden"
            />
          </label>
        </>
      ) : (
        <>
          {/* `items-start` y no `items-center`: con una descripción de cuatro
              líneas, "Cambiar" quedaba flotando a media altura del párrafo en
              vez de emparejado con el nombre de la rutina, que es a lo que se
              refiere. `min-w-0` para que un nombre largo trunque en vez de
              empujar al botón fuera. */}
          <div className="flex items-start justify-between gap-3 mb-4">
            <div className="min-w-0">
              <div className="text-data font-display font-bold text-fg">{activeRoutine?.name}</div>
              <div className="text-xs text-fg-subtle">{activeRoutine?.description}</div>
              {/* Indicador de días activos: "L · M · X · J · V" */}
              {activeDayKeys.length > 1 && (
                <div className="mt-1.5 flex items-center gap-1.5 flex-wrap">
                  <span className="text-xs text-fg-subtle">{t('routine.days_active')}</span>
                  <span className="label-caps text-fg font-mono tracking-wide bg-surface-2 px-2 py-0.5 rounded-pill">
                    {formatActiveDays(activeDayKeys)}
                  </span>
                </div>
              )}
            </div>
            <div className="flex flex-shrink-0 items-center gap-1.5">
              {/* Compartir manda solo el plan: ni entrenamientos, ni pesos, ni
                  pesajes. Imprimir saca la misma rutina en una hoja con casillas
                  para apuntar a boli. */}
              <button
                type="button"
                onClick={() => activeRoutine && void shareRoutineFile(activeRoutine)}
                aria-label={t('routine.share')}
                title={t('routine.share')}
                className="min-h-11 min-w-11 grid place-items-center rounded-pill bg-surface-2 text-fg-muted active:scale-[0.98] transition-transform"
              >
                <Share className="w-4 h-4" aria-hidden="true" />
              </button>
              <button
                type="button"
                onClick={() => activeRoutine && void printRoutine(activeRoutine)}
                aria-label={t('routine.print')}
                title={t('routine.print')}
                className="min-h-11 min-w-11 grid place-items-center rounded-pill bg-surface-2 text-fg-muted active:scale-[0.98] transition-transform"
              >
                <Printer className="w-4 h-4" aria-hidden="true" />
              </button>
            </div>
            <button
              type="button"
              onClick={() => setEligiendo(true)}
              className="label-caps min-h-11 flex-shrink-0 px-3 py-1.5 rounded-pill bg-surface-2 text-fg-muted"
            >
              {t('routine.change')}
            </button>
          </div>

          {/* Solo cuando se está mirando otro día. Con el día de hoy seleccionado
              —que es como abre la pantalla— esta tarjeta repetía exactamente la
              lista de ejercicios que hay dos bloques más abajo, con un tinte de
              acento encima para llamar la atención sobre algo ya visible. Su
              trabajo es recordarte qué toca hoy cuando te has ido a hojear el
              jueves; hoy mismo no tiene nada que contar. */}
          {todayRoutine && todayRoutine.exercises.length > 0 && selectedDay !== getDayName() && (
            <div className="mb-4 p-3 rounded-md bg-accent/10 border border-line-accent">
              <div className="label-caps mb-2 text-accent">
                {t('routine.today')} — {todayRoutine.name}
              </div>
              <div className="flex flex-wrap gap-1.5">
                {todayRoutine.exercises.map((ex) => (
                  <span
                    key={ex.name}
                    className="text-xs px-2 py-1 rounded-pill bg-surface-2 text-fg"
                  >
                    {ex.name}
                  </span>
                ))}
              </div>
            </div>
          )}

          {planMap && (
            <div className="mb-3 p-3 rounded-md bg-surface-2 border border-line flex items-center justify-between gap-3">
              <div className="min-w-0">
                <div className="label-caps text-fg">{t('routine.week_reorganized')}</div>
                <div className="text-xs mt-0.5 text-fg-subtle">
                  {t('routine.week_reorganized_desc')}
                </div>
              </div>
              <button
                type="button"
                onClick={handleRestoreWeek}
                className="flex-shrink-0 min-h-11 label-caps px-3 py-1.5 rounded-pill bg-surface-3 text-accent active:scale-[0.98] transition-transform"
              >
                {t('routine.week_restore')}
              </button>
            </div>
          )}

          {/* Vista semanal: todos los días con ejercicios agrupados */}
          {routineDaysWithExercises.length > 0 ? (
            <div className="space-y-6">
              {routineDaysWithExercises.map(([dayKey, dayName, dayRoutineData]) => {
                const exercises = dayRoutineData.exercises ?? [];
                const isToday = dayKey === getDayName();
                const shifted = planMap != null && planMap[dayKey] !== dayKey;
                const sourceDayForDay = getSourceDay(dayKey);
                const isSourceDifferent = sourceDayForDay !== null && sourceDayForDay !== dayKey;

                return (
                  <div key={dayKey} className="rounded-card p-3 bg-surface border border-line">
                    {/* Cabecera del día */}
                    <div className="hairline-separator flex flex-wrap items-center justify-between gap-2 pb-2 mb-3">
                      <div className="min-w-0 flex items-center gap-2">
                        <div className="flex items-center gap-1.5">
                          <span className={`label-caps ${isToday ? 'text-accent' : 'text-fg'}`}>
                            {dayName}
                          </span>
                          {isToday && (
                            <span className="label-caps text-xs text-accent bg-accent/10 px-1.5 py-0.5 rounded-pill">
                              {t('routine.today')}
                            </span>
                          )}
                          {shifted && (
                            <span
                              className="w-1.5 h-1.5 rounded-pill bg-accent"
                              aria-label={t('routine.day_shifted')}
                            />
                          )}
                          {isSourceDifferent && (
                            <span
                              className="text-xs text-accent"
                              aria-label={t('routine.day_moved_from', {
                                day: t(`routine.days.${sourceDayForDay}`),
                              })}
                            >
                              ← {t(`routine.days.${sourceDayForDay}`).slice(0, 3)}
                            </span>
                          )}
                        </div>
                      </div>
                      <div className="flex flex-shrink-0 items-center gap-1.5">
                        {exercises.length > 0 && (
                          <button
                            type="button"
                            onClick={() => {
                              setSelectedDay(dayKey);
                              setShowMovePicker(true);
                            }}
                            className="flex-shrink-0 min-h-11 text-xs px-2.5 py-1.5 rounded-pill bg-surface-2 text-fg-muted"
                          >
                            {t('routine.move_day')}
                          </button>
                        )}
                        {activeRoutine && exercises.length > 0 && (
                          <button
                            type="button"
                            onClick={() => {
                              setSelectedDay(dayKey);
                              setShowExercisePicker(true);
                            }}
                            className="min-h-11 text-xs px-2.5 py-1.5 rounded-pill bg-surface-2 text-fg-muted"
                          >
                            {t('routine.add_exercise')}
                          </button>
                        )}
                      </div>
                    </div>

                    {/* Lista de ejercicios del día */}
                    {exercises.length === 0 ? (
                      activeRoutine?.isCustom ? (
                        <EmptyState
                          type="workout"
                          title={t('routine.empty_custom_day')}
                          description={t('routine.empty_custom_day_desc')}
                          action={{
                            label: t('routine.add_exercise_full'),
                            onClick: () => {
                              setSelectedDay(dayKey);
                              setShowExercisePicker(true);
                            },
                          }}
                        />
                      ) : (
                        <EmptyState
                          type="routine"
                          title={t('routine.rest_day')}
                          description={t('routine.rest_day_desc')}
                        />
                      )
                    ) : (
                      <SortableExerciseList
                        exercises={exercises}
                        onReorder={(next) => sourceDayForDay && reorderDay(sourceDayForDay, next)}
                        onRemove={(i) =>
                          sourceDayForDay && removeExerciseFromDay(sourceDayForDay, i)
                        }
                        onEdit={(i) => {
                          setSelectedDay(dayKey);
                          setEditingIndex(i);
                        }}
                      />
                    )}
                  </div>
                );
              })}
            </div>
          ) : (
            // Rutina sin ejercicios en ningún día
            <EmptyState
              type="routine"
              title={
                activeRoutine?.isCustom ? t('routine.empty_custom') : t('routine.empty_template')
              }
              description={
                activeRoutine?.isCustom
                  ? t('routine.empty_custom_desc')
                  : t('routine.empty_template_desc')
              }
              action={
                activeRoutine?.isCustom
                  ? {
                      label: t('routine.add_exercise_full'),
                      onClick: () => setShowExercisePicker(true),
                    }
                  : undefined
              }
            />
          )}

          {/* Botón "Lanzar" - para rutinas multidía abre selector de día */}
          {activeRoutine && routineDaysWithExercises.length > 0 && (
            <button
              type="button"
              onClick={() => {
                // Rutina de varios días: se lanza la de hoy si tiene ejercicios
                // y, si no, la primera del plan. Antes esto abría un selector de
                // día cuyo estado nunca se pintaba: el botón no hacía nada.
                const hoy = getDayName();
                const [dayKey, , dayRoutineData] =
                  routineDaysWithExercises.find(([day]) => day === hoy) ??
                  routineDaysWithExercises[0];
                handleStartSession(activeRoutine, dayKey, dayRoutineData);
              }}
              className="w-full mt-4 min-h-12 rounded-pill text-sm font-display font-bold uppercase tracking-[0.12em] bg-accent text-accent-fg shadow-btn-accent active:scale-[0.98] transition-transform"
            >
              {t('routine.start_session')}
            </button>
          )}

          {/* Zona de peligro. Antes era un botón rojo suelto a 4 px del final del
              contenido, flotando en medio del vacío de la pantalla: parecía el
              siguiente paso, no el último recurso. Separado por una línea y con
              aire, se lee como pie de página. */}
          {nextScheduled && (
            <div className="mt-6 p-3 rounded-card glass-1 flex items-center gap-2.5">
              <Calendar className="w-4 h-4 flex-shrink-0 text-accent" aria-hidden="true" />
              <div className="text-xs text-fg-subtle">
                {t('routine.next_scheduled', {
                  name: nextScheduled.name,
                  date: formatShortDay(nextScheduled.date, i18n.language),
                })}
              </div>
            </div>
          )}

          {activeRoutine?.isCustom && (
            <>
              <div className="hairline-separator mt-10" />
              <div className="flex flex-col gap-2 mt-3">
                <button
                  type="button"
                  onClick={(e) => handleResetToTemplate(e, activeRoutine.id)}
                  className="min-h-11 label-caps px-3 py-1.5 rounded-pill bg-surface-2 text-accent active:scale-[0.98] transition-transform"
                >
                  {t('routine.reset_to_template')}
                </button>
                <button
                  type="button"
                  onClick={() => setRoutineToDelete(activeRoutine.id)}
                  className="min-h-11 label-caps text-error"
                >
                  {t('routine.delete_routine')}
                </button>
              </div>
            </>
          )}
        </>
      )}

      {schedulingId && (
        <div className="fixed inset-0 bg-black/80 flex items-center justify-center p-4 z-50">
          <div className="rounded-card p-4 w-full max-w-sm bg-surface border border-line">
            <div className="text-data font-display font-bold text-fg">
              {t('routine.schedule_title')}
            </div>
            <p className="text-xs mt-1 mb-4 text-fg-subtle">{t('routine.schedule_help')}</p>

            <label
              htmlFor="routine-schedule-date"
              className="label-caps block mb-1.5 text-fg-muted"
            >
              {t('routine.schedule_date_label')}
            </label>
            <input
              id="routine-schedule-date"
              type="date"
              value={scheduleDraft}
              min={localDay()}
              onChange={(e) => setScheduleDraft(e.target.value)}
              className="w-full p-2.5 rounded-sm text-sm mb-4 bg-surface-2 border border-line-strong text-fg focus:border-accent outline-none"
            />

            <div className="flex gap-2">
              <button
                type="button"
                onClick={() => setSchedulingId(null)}
                className="flex-1 min-h-11 rounded-pill text-sm bg-surface-2 text-fg-muted"
              >
                {t('common.cancel')}
              </button>
              <button
                type="button"
                onClick={handleSaveSchedule}
                disabled={!scheduleDraft}
                className="flex-1 min-h-11 rounded-sm text-sm font-display font-bold uppercase tracking-[0.08em] bg-accent text-accent-fg disabled:opacity-50"
              >
                {t('common.save')}
              </button>
            </div>

            {schedule[schedulingId] && (
              <button
                type="button"
                onClick={handleClearSchedule}
                className="w-full mt-2 min-h-11 rounded-pill text-sm text-error"
              >
                {t('routine.schedule_clear')}
              </button>
            )}
          </div>
        </div>
      )}

      {showCreate && (
        <div className="fixed inset-0 bg-black/80 flex items-center justify-center p-4 z-50">
          <div className="rounded-card p-4 w-full max-w-sm bg-surface border border-line">
            <div className="text-data font-display font-bold mb-4 text-fg">
              {t('routine.new_routine')}
            </div>

            <input
              type="text"
              placeholder={t('routine.name_placeholder')}
              value={newRoutineName}
              onChange={(e) => setNewRoutineName(e.target.value)}
              className="w-full p-2.5 rounded-sm text-sm mb-2 bg-surface-2 border border-line-strong text-fg placeholder:text-fg-subtle focus:border-accent outline-none"
            />

            <input
              type="text"
              placeholder={t('routine.desc_placeholder')}
              value={newRoutineDesc}
              onChange={(e) => setNewRoutineDesc(e.target.value)}
              className="w-full p-2.5 rounded-sm text-sm mb-4 bg-surface-2 border border-line-strong text-fg placeholder:text-fg-subtle focus:border-accent outline-none"
            />

            <div className="flex gap-2">
              <button
                type="button"
                onClick={() => setShowCreate(false)}
                className="flex-1 min-h-11 rounded-pill text-sm bg-surface-2 text-fg-muted"
              >
                {t('common.cancel')}
              </button>
              <button
                type="button"
                onClick={handleCreateRoutine}
                className="flex-1 min-h-11 rounded-sm text-sm font-display font-bold uppercase tracking-[0.08em] bg-accent text-accent-fg"
              >
                {t('common.create')}
              </button>
            </div>
          </div>
        </div>
      )}

      {user && activeRoutine && (
        <BottomSheet
          open={showExercisePicker}
          onClose={() => setShowExercisePicker(false)}
          title={t('routine.add_exercise')}
          maxHeightVh={95}
        >
          <ExerciseSelector
            userId={user.id}
            onSelect={handleExerciseSelected}
            variant="modal"
            excludeIds={exercises
              .filter((e) => dayExercises.some((ex) => ex.name === e.name))
              .map((e) => e.id)}
          />
        </BottomSheet>
      )}

      <RoutineExerciseEditor
        exercise={editingExercise}
        previous={editingIndex != null && editingIndex > 0 ? dayExercises[editingIndex - 1] : null}
        onClose={() => setEditingIndex(null)}
        onSave={(next) => {
          if (sourceDay != null && editingIndex != null) {
            updateExerciseInDay(sourceDay, editingIndex, next);
          }
        }}
      />

      {activeRoutine && (
        <BottomSheet
          open={showMovePicker}
          onClose={() => setShowMovePicker(false)}
          title={t('routine.move_title', { name: dayRoutine?.name ?? '' })}
        >
          <div className="flex flex-col gap-2 pb-2">
            <p className="text-xs text-fg-subtle">{t('routine.move_help')}</p>
            {DAYS.filter((day) => day !== selectedDay).map((day) => {
              const target = getRoutineDay(day);
              const busy = (target?.exercises.length ?? 0) > 0;
              return (
                <button
                  key={day}
                  type="button"
                  onClick={() => handleMoveDay(day)}
                  className="w-full min-h-12 px-3 py-2 rounded-md flex items-center justify-between gap-3 text-left bg-surface-2 border border-line active:scale-[0.99] transition-transform"
                >
                  <span className="text-sm font-medium text-fg">{t(`routine.days.${day}`)}</span>
                  <span className="text-xs truncate text-fg-subtle">
                    {busy ? target?.name : t('routine.move_free')}
                  </span>
                </button>
              );
            })}
          </div>
        </BottomSheet>
      )}

      {/* El borrado usaba `confirm()` del navegador: en el WebView de Android eso
          abre un diálogo del sistema con la URL de la app en la cabecera, en el
          idioma del dispositivo y sin relación con el tema. */}
      <ConfirmDialog
        open={routineToDelete !== null}
        title={t('routine.delete_confirm')}
        description={t('routine.delete_confirm_desc')}
        confirmLabel={t('routine.delete_routine')}
        variant="danger"
        onConfirm={() => routineToDelete && handleDeleteRoutine(routineToDelete)}
        onCancel={() => setRoutineToDelete(null)}
      />
    </Layout>
  );
}
