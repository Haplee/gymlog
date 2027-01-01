import { useCallback, useMemo, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useNavigate } from 'react-router';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useShallow } from 'zustand/react/shallow';
import { toast } from 'sonner';
import {
  useRoutineSessionStore,
  registraLaSerie,
  type SessionExercise,
} from '@features/routine/stores/routineSessionStore';
import { useProgressionStore } from '@features/routine/stores/progressionStore';
import { useWeight } from '@shared/hooks/useWeight';
import { impact, notificationHaptic, ImpactStyle, NotificationType } from '@shared/lib/haptics';
import { loadStepFromSettings } from '@shared/hooks/useLoadStep';
import { celebrate } from '@shared/lib/celebration';
import { fetchExerciseLibrary } from '@shared/api/queries';
import { weightToInput } from '@shared/lib/weight';
import { normalizeExerciseName, parseRepRange } from '@shared/lib/progressionCycle';
import { isBodyweightLoad, pideCargaExterna } from '@shared/lib/loadType';
import type { Exercise } from '@shared/lib/types';
import type { ExerciseAdvice } from '@features/stats/hooks/useAutoregulation';
import { SessionExerciseCard } from './SessionExerciseCard';
import { SupersetRoundControl } from './SupersetRoundControl';
import { groupPlanExercises } from '@features/routine/utils/planTarget';

interface Props {
  userId: string;
  /** Catálogo cacheado (propios + públicos) para mapear nombre → exercise_id. */
  exercises: Exercise[];
}

// Nombre normalizado: minúsculas y sin acentos. Las rutinas predefinidas usan
// «bíceps», «tríceps», etc.; el catálogo guarda el nombre tal cual lo creó el
// usuario. Sin esta normalización un acento distinto rompería el emparejado.
const normalizeName = normalizeExerciseName;

export function RoutineSession({ userId, exercises }: Props) {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { unit: weightUnit, toKg } = useWeight();

  const routineName = useRoutineSessionStore((s) => s.routineName);
  const dayName = useRoutineSessionStore((s) => s.dayName);
  const sessionExercises = useRoutineSessionStore((s) => s.exercises);
  const saving = useRoutineSessionStore((s) => s.saving);
  const { discard, finish, prefillAdvisedWeight, saveExercise } = useRoutineSessionStore(
    useShallow((s) => ({
      discard: s.discard,
      finish: s.finish,
      prefillAdvisedWeight: s.prefillAdvisedWeight,
      saveExercise: s.saveExercise,
    })),
  );

  const [confirmDiscard, setConfirmDiscard] = useState(false);
  /** Índice del ejercicio con un guardado suelto en curso. */
  const [guardandoIndice, setGuardandoIndice] = useState<number | null>(null);

  /**
   * El cronómetro entrega los segundos de **una** serie, y se escriben en la
   * primera que aún no tenga tiempo propio del usuario.
   *
   * Se recorren en orden en vez de rellenar todas de golpe porque las series de
   * una plancha no duran lo mismo: la cuarta siempre cae respecto a la primera,
   * y eso es justo lo que interesa registrar.
   */
  const registerDuration = useCallback((name: string, seconds: number) => {
    const store = useRoutineSessionStore.getState();
    const exIndex = store.exercises.findIndex((e) => normalizeName(e.name) === normalizeName(name));
    if (exIndex < 0) return;

    const sets = store.exercises[exIndex].sets;
    const objetivo = store.exercises[exIndex].targetDurationSeconds;
    // «Aún sin tiempo propio» = vacía, o con el valor precargado del plan.
    const libre = sets.findIndex(
      (s) =>
        !s.durationSeconds.trim() || (objetivo != null && s.durationSeconds === String(objetivo)),
    );
    const destino = libre >= 0 ? libre : sets.length - 1;

    store.updateSet(exIndex, destino, { durationSeconds: String(seconds) });
    void impact(ImpactStyle.Light);
  }, []);

  /**
   * Recomendación de cada ejercicio, reportada por su tarjeta.
   *
   * Antes se guardaba para machacar con ella **todas** las series al pulsar
   * «Completar», y lo que acababa en el historial era la propuesta de la app en
   * vez del entrenamiento. Ahora se escribe en la fila en cuanto llega, donde se
   * ve y se puede corregir: seguir sin teclear nada es igual de rápido, pero lo
   * que se guarda es lo que hay en la fila.
   */
  const adviceByName = useRef(new Map<string, ExerciseAdvice>());
  const registerAdvice = useCallback(
    (name: string, advice: ExerciseAdvice | null) => {
      const key = normalizeName(name);
      if (!advice) {
        adviceByName.current.delete(key);
        return;
      }
      adviceByName.current.set(key, advice);
      prefillAdvisedWeight(name, weightToInput(advice.suggestion.weight, weightUnit));
    },
    [prefillAdvisedWeight, weightUnit],
  );

  // Fichas de la biblioteca (propios + públicos): aportan la descripción de la
  // forma/ejecución por ejercicio. Reutiliza la caché de la pantalla Biblioteca.
  const { data: library = [] } = useQuery({
    queryKey: ['exerciseLibrary', userId],
    queryFn: () => fetchExerciseLibrary(userId),
    staleTime: 1000 * 60 * 5,
  });

  // Mapeo por nombre normalizado: la rutina guarda nombres, la BD necesita ids.
  const resolveExerciseId = useCallback(
    (name: string): string | null => {
      return exercises.find((e) => normalizeName(e.name) === normalizeName(name))?.id ?? null;
    },
    [exercises],
  );

  const catalogByName = useMemo(
    () => new Map(exercises.map((e) => [normalizeName(e.name), e])),
    [exercises],
  );
  const libraryByName = useMemo(
    () => new Map(library.map((e) => [normalizeName(e.name), e])),
    [library],
  );

  /**
   * ¿Este ejercicio se mide sin carga? Todo menos la carga externa conocida:
   * peso corporal, tiempo y los que no están en el catálogo, donde no consta
   * que haya kilos que escribir (ver `pideCargaExterna`).
   */
  const sinCargaDe = useCallback(
    (name: string) => !pideCargaExterna(catalogByName.get(normalizeName(name))?.load_type),
    [catalogByName],
  );

  /**
   * Ejercicios de la sesión con su contexto de progresión (músculo y nº de
   * series registradas). Es lo que consume el motor para el volumen semanal.
   */
  const progresionDeSesion = useCallback(
    (lista: SessionExercise[]) =>
      lista.map((ex) => {
        const catalog = catalogByName.get(normalizeName(ex.name));
        const bodyweight = isBodyweightLoad(catalog?.load_type);
        const muscleGroup =
          catalog?.muscle_group ??
          libraryByName.get(normalizeName(ex.name))?.muscle_group ??
          undefined;
        const sets = ex.sets.filter((s) =>
          registraLaSerie(s, ex.mode === 'time' || bodyweight),
        ).length;
        return { name: ex.name, muscleGroup, sets };
      }),
    [catalogByName, libraryByName],
  );

  /**
   * Avanza el ciclo de **un** ejercicio con su mejor serie.
   *
   * Se usa tanto al terminar la rutina como al guardar un ejercicio suelto: si
   * solo avanzara al cerrar, quien guarda a media sesión se perdería la
   * progresión de lo que ya hizo.
   */
  const registrarProgresion = useCallback(
    (ex: SessionExercise, exerciseIndex: number, lista: SessionExercise[]) => {
      const catalog = catalogByName.get(normalizeName(ex.name));
      const bodyweight = isBodyweightLoad(catalog?.load_type);
      const valid = ex.sets
        // Las filas del plan que no se enviaron tampoco progresan: en carga
        // externa hacen falta peso o edición, igual que al guardar.
        .filter((s) => registraLaSerie(s, ex.mode === 'time' || bodyweight))
        .map((s) => ({ reps: Number(s.reps), weight: toKg(Number(s.weight)) }))
        .filter((s) => Number.isFinite(s.weight) && Number.isFinite(s.reps) && s.reps > 0)
        // Un 0 kg en un ejercicio con carga externa es una fila vacía, no una
        // serie de 0 kg: proponer 0 la próxima vez sería peor que no proponer.
        .filter((s) => bodyweight || s.weight > 0);
      if (valid.length === 0) return;

      const top = valid.reduce((a, b) =>
        b.weight > a.weight || (b.weight === a.weight && b.reps > a.reps) ? b : a,
      );
      const { repMin, repMax } = parseRepRange(ex.targetReps);
      // `sessionReps` va con todas las series, no solo la mejor: subir el peso
      // porque la primera serie llegó al techo es lo que hacía que la carga
      // creciera cada semana sin haber completado el esquema.
      useProgressionStore.getState().recordSession(
        ex.name,
        { ...top, sessionReps: valid.map((s) => s.reps) },
        {
          repMin,
          repMax,
          bodyweight,
          // El escalón es del ejercicio, no de la sesión: la sentadilla salta lo
          // que den los discos y la polea lo que salte su columna de placas.
          incrementKg: loadStepFromSettings(catalog?.equipment),
          // Copiado del plan: en un ejercicio por lado el objetivo de reps sube
          // de dos en dos (16 → 18), igual que en el resto del motor.
          perSide: ex.perSide === true,
        },
        progresionDeSesion(lista),
        exerciseIndex + 1,
      );
      void useProgressionStore.getState().saveToDb(userId);
    },
    [catalogByName, progresionDeSesion, toKg, userId],
  );

  /**
   * Guarda un ejercicio sin cerrar la sesión.
   *
   * Es lo que pide «Guardar» dentro de un ejercicio: solo ese, con confirmación
   * clara, y la sesión sigue abierta para el resto.
   */
  const handleSaveExercise = async (exerciseIndex: number) => {
    const ex = sessionExercises[exerciseIndex];
    if (!ex) return;
    setGuardandoIndice(exerciseIndex);
    try {
      const result = await saveExercise(userId, exerciseIndex, resolveExerciseId, toKg, sinCargaDe);
      if (result.error) {
        void notificationHaptic(NotificationType.Error);
        toast.error(t(result.error.message));
        return;
      }
      if (!result.success) return;

      void notificationHaptic(NotificationType.Success);
      if (result.alreadySaved) {
        toast.info(t('routine.exercise_already_saved', { name: ex.name }));
      } else {
        toast.success(
          t(result.queued ? 'routine.exercise_saved_offline' : 'routine.exercise_saved', {
            name: ex.name,
          }),
        );
        registrarProgresion(ex, exerciseIndex, sessionExercises);
      }
      if (result.droppedSets > 0) {
        toast.warning(t('routine.session_dropped_sets', { count: result.droppedSets }));
      }
      queryClient.invalidateQueries({ queryKey: ['workouts', userId] });
      queryClient.invalidateQueries({ queryKey: ['workoutsAndSets', userId] });
    } finally {
      setGuardandoIndice(null);
    }
  };

  const handleFinish = async () => {
    // Lo que se guarda es lo que hay en las filas: ya vienen precargadas con el
    // objetivo del plan y el peso recomendado, y con lo que el usuario haya
    // corregido encima. Aquí no se reescribe nada.
    const withWeights = sessionExercises;

    // Hay algo que registrar si alguna fila es un registro de verdad. En un
    // ejercicio con carga externa eso exige peso o edición —las repeticiones del
    // plan, solas, no cuentan—; en peso corporal y en tiempo el plan ya es el
    // registro. La misma regla filtra lo que se manda, para que la pantalla no
    // deje terminar por algo que luego sí se guardaría (ni al revés).
    const hayAlgoQueRegistrar = withWeights.some((ex) =>
      ex.sets.some((s) => registraLaSerie(s, ex.mode === 'time' || sinCargaDe(ex.name))),
    );
    if (!hayAlgoQueRegistrar) {
      void notificationHaptic(NotificationType.Error);
      toast.error(t('routine.session_no_advice'));
      return;
    }

    const result = await finish(userId, resolveExerciseId, toKg, sinCargaDe);

    if (result.error) {
      void notificationHaptic(NotificationType.Error);
      // El store manda claves de i18n, no frases: antes salía en español con la
      // app en inglés.
      toast.error(t(result.error.message));
      return;
    }
    if (!result.success) return;

    // Progresión automática: con la sesión ya guardada, avanza el ciclo de cada
    // ejercicio con su mejor serie. Solo los guardados en este intento: los que
    // ya estaban de un intento anterior no pueden avanzar el ciclo otra vez.
    const savedNames = new Set(result.savedExerciseNames);
    for (const [exerciseIndex, ex] of withWeights.entries()) {
      if (!savedNames.has(ex.name)) continue;
      registrarProgresion(ex, exerciseIndex, withWeights);
    }

    // refetchType: 'all' — HistoryPage/StatsPage pueden no estar montadas y el
    // cliente global usa refetchOnMount: false.
    // IMPORTANTE: Las queries usan ['workouts', userId] así que hay que
    // invalidar con la misma clave exacta, no solo ['workouts'].
    queryClient.invalidateQueries({ queryKey: ['workouts', userId], refetchType: 'all' });
    queryClient.invalidateQueries({ queryKey: ['recentSets', userId], refetchType: 'all' });
    queryClient.invalidateQueries({ queryKey: ['workoutsAndSets', userId], refetchType: 'all' });
    queryClient.invalidateQueries({ queryKey: ['personalRecords', userId], refetchType: 'all' });
    queryClient.invalidateQueries({ queryKey: ['lastWorkoutFull', userId], refetchType: 'all' });

    void notificationHaptic(NotificationType.Success);
    celebrate();
    toast.success(result.queued ? t('routine.session_saved_offline') : t('routine.session_saved'));
    // Un ejercicio con carga externa sin ningún peso escrito no se envía: no
    // sabemos cuánto levantó y guardarlo como 0 kg envenenaría el volumen y la
    // progresión. Antes se caía en silencio y el entreno aparecía a medias en el
    // historial; ahora se dice cuáles faltan.
    const sinRegistrar = withWeights
      .filter((ex) => !ex.savedAt && !savedNames.has(ex.name))
      .map((ex) => ex.name);
    if (!result.queued && sinRegistrar.length > 0) {
      toast.warning(t('routine.session_skipped_exercises', { names: sinRegistrar.join(', ') }));
    }
    // Las series a medias no entran en el entreno. Antes se caían sin decir
    // nada y la única forma de notarlo era mirar el historial.
    if (result.droppedSets > 0) {
      toast.warning(t('routine.session_dropped_sets', { count: result.droppedSets }));
    }
    navigate('/history');
  };

  return (
    <div className="rounded-card p-4 bg-surface border border-line-accent shadow-card">
      <div className="flex items-start justify-between gap-3 mb-4">
        <div className="min-w-0">
          <div className="label-caps text-accent">{t('routine.session_in_progress')}</div>
          <div className="text-data font-display font-bold text-fg truncate">{dayName}</div>
          <div className="text-xs text-fg-subtle truncate">{routineName}</div>
        </div>
        <button
          type="button"
          onClick={() => setConfirmDiscard(true)}
          className="flex-shrink-0 min-h-11 label-caps px-3 py-1.5 rounded-pill bg-surface-2 border border-line text-fg-subtle"
        >
          {t('routine.session_discard')}
        </button>
      </div>

      <div className="space-y-3">
        {groupPlanExercises(sessionExercises).map((grupo) => {
          const tarjetas = grupo.exercises.map((ex, i) => (
            <SessionExerciseCard
              key={ex.name}
              userId={userId}
              exercise={ex}
              // `indices` guarda la posición original en la sesión, que es lo
              // que direccionan las acciones del store. El índice dentro del
              // grupo no sirve: una superserie agrupa ejercicios salteados.
              exerciseIndex={grupo.indices[i]}
              catalog={catalogByName.get(normalizeName(ex.name))}
              libraryExercise={libraryByName.get(normalizeName(ex.name))}
              weightUnit={weightUnit}
              onAdvice={registerAdvice}
              onDuration={registerDuration}
              onSave={() => void handleSaveExercise(grupo.indices[i])}
              isSaved={!!ex.savedAt}
              isSaving={guardandoIndice === grupo.indices[i]}
            />
          ));

          // Un ejercicio suelto se pinta igual que siempre: sin marco, sin
          // etiqueta y sin un nivel de anidamiento de más.
          if (grupo.supersetId === null || grupo.exercises.length < 2) return tarjetas;

          return (
            <div
              key={grupo.supersetId}
              className="rounded-card border border-accent/30 bg-accent/5 p-2"
            >
              <div className="label-caps px-1 pb-2 text-accent">{t('routine.superset_label')}</div>
              {/* Encadenados y en el orden en que se hacen: el marco es lo que
                  dice «esto va seguido», que es la única diferencia real entre
                  una superserie y dos ejercicios uno detrás de otro. */}
              <div className="space-y-2">{tarjetas}</div>
              {/* La ronda se marca en el orden en que se hacen y el descanso
                  empieza al cerrarla, no entre los dos ejercicios. */}
              <SupersetRoundControl
                members={grupo.exercises.map((ex, i) => ({
                  exerciseIndex: grupo.indices[i],
                  name: ex.name,
                  targetSets: ex.targetSets,
                }))}
              />
            </div>
          );
        })}
      </div>

      <button
        type="button"
        onClick={() => {
          void impact(ImpactStyle.Light);
          handleFinish();
        }}
        disabled={saving}
        className="mt-4 w-full min-h-12 rounded-pill text-sm font-display font-bold uppercase tracking-[0.12em] bg-accent text-accent-fg shadow-btn-accent active:scale-[0.98] transition-transform disabled:opacity-50"
      >
        {saving ? t('routine.session_saving') : t('routine.session_finish')}
      </button>

      {confirmDiscard && (
        <div className="fixed inset-0 bg-black/80 flex items-center justify-center p-4 z-50">
          <div className="rounded-card p-4 w-full max-w-sm bg-surface border border-line">
            <div className="text-sm text-fg mb-4">{t('routine.session_discard_confirm')}</div>
            <div className="flex gap-2">
              <button
                type="button"
                onClick={() => setConfirmDiscard(false)}
                className="flex-1 min-h-11 rounded-pill text-sm bg-surface-2 text-fg-muted"
              >
                {t('common.cancel')}
              </button>
              <button
                type="button"
                onClick={() => {
                  discard();
                  setConfirmDiscard(false);
                }}
                className="flex-1 min-h-11 rounded-pill text-sm font-semibold bg-error text-white"
              >
                {t('routine.session_discard')}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
