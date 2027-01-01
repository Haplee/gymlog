import { memo, useCallback, useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useQuery } from '@tanstack/react-query';
import { m } from 'framer-motion';
import { tapSet, completeSet, startTimer } from '@shared/lib/haptics';
import { formatWeightInput } from '@shared/lib/weight';
import {
  Check,
  ChevronDown,
  Dumbbell,
  IconDumbbell,
  Flame,
  Flash,
  Edit,
} from '@shared/components/icons';
import { InputNumber } from '@shared/components/ui/InputNumber';
import { fetchLastExerciseSets } from '@shared/api/queries';
import { WorkTimer } from '@features/workout/components/WorkTimer';
import { estimateRepsForWeight } from '@features/workout/lib/repEstimator';
import type { SetData, SetType } from '@shared/lib/types';
import { BilboIconBadge } from '@shared/components/BilboBadge';

const SET_TYPE_BADGE: Record<Exclude<SetType, 'normal'>, string> = {
  dropset: 'DROP',
  rest_pause: 'R-P',
  amrap: 'AMRAP',
  bilbo: 'BILBO',
};

const SET_TYPES: SetType[] = ['normal', 'dropset', 'rest_pause', 'amrap', 'bilbo'];

/** Peso en la unidad del usuario, sin el ".0" sobrante. */
const displayWeight = (weight: string, convert: (kg: number) => number) => {
  const n = Number(weight);
  if (!weight || Number.isNaN(n)) return '';
  return formatWeightInput(convert(n));
};

/** Icono de grupo muscular según loadType. */
const muscleIcon = (loadType: string | undefined) => {
  if (loadType === 'bodyweight' || loadType === 'bodyweight_loaded')
    return <Dumbbell className="h-4 w-4" />;
  return <IconDumbbell className="h-4 w-4" />;
};

interface SetRowProps {
  set: SetData;
  index: number;
  /** Contexto compartido para la fila */
  ctx: {
    checkIsNewPR: (weight: string, reps: string) => boolean;
    convert: (kg: number) => number;
    convertToKg: (local: number) => number;
    weightUnit: string;
    t: (key: string, options?: Record<string, unknown>) => string;
    setErrors: Record<number, string>;
    onClearError: (index: number) => void;
    updateSet: (index: number, data: Partial<SetData>) => void;
    removeSet: (index: number) => void;
    showWarmupSets: boolean;
    onSelect: (index: number | null) => void;
    setSetErrors: React.Dispatch<React.SetStateAction<Record<number, string>>>;
    lastSet?: {
      reps: number;
      weight: number;
      set_num: number;
      workout_started_at: string | null;
    } | null;
    pickedIndex?: number | null;
  };
}

/**
 * Fila de serie individual — una línea compacta + selector RPE debajo:
 * [Nº] [Input kg] [Input Reps/Tiempo] [Badges] [✓]
 * [Esfuerzo] [5] [6] [7] [8] [9] [10]
 */
const SetRow = memo(function SetRow({ set: s, index: i, ctx }: SetRowProps) {
  const isPR = ctx.checkIsNewPR(s.weight, s.reps);
  const rowError = ctx.setErrors[i];
  const modo: 'reps' | 'time' = Number(s.durationSeconds) > 0 && !s.reps ? 'time' : 'reps';
  const currentRPE = s.rpe ? Number(s.rpe) : null;

  // Flash persistente al completar/descompletar (ref para evitar flasheo al montar)
  const prevCompletedRef = useRef(s.completed);
  const [flash, setFlash] = useState<'success' | 'warning' | null>(null);
  useEffect(() => {
    if (prevCompletedRef.current === s.completed) return;
    prevCompletedRef.current = s.completed;
    setFlash(s.completed ? 'success' : 'warning');
    const timer = window.setTimeout(() => setFlash(null), 400);
    return () => window.clearTimeout(timer);
  }, [s.completed]);

  const handleWeightChange = (val: string) => {
    const cleanForParse = val.replace(',', '.');
    if (cleanForParse === '' || cleanForParse === '.') {
      ctx.updateSet(i, { weight: '' });
    } else {
      const display = parseFloat(cleanForParse);
      if (Number.isNaN(display)) {
        ctx.updateSet(i, { weight: '' });
      } else {
        const kgValue = ctx.convertToKg(display);
        ctx.updateSet(i, { weight: Number.isFinite(kgValue) ? kgValue.toString() : '' });
      }
    }
    if (rowError) ctx.onClearError(i);
  };

  const handleRepsChange = (val: string) => {
    ctx.updateSet(i, { reps: val, durationSeconds: '' });
    if (rowError) ctx.onClearError(i);
  };

  const handleDurationChange = (val: string) => {
    ctx.updateSet(i, { durationSeconds: val, reps: '' });
    if (rowError) ctx.onClearError(i);
  };

  /** Marca esta serie como la activa al enfocar cualquier input */
  const handleFocus = () => {
    ctx.onSelect(i);
  };

  const handleRPEChange = (rpe: number) => {
    ctx.updateSet(i, { rpe: String(rpe) });
  };

  /** Confirma/desmarca la serie: toggle ✓/✗.
   *
   * Requisitos:
   * - Si la serie ya está completada, desmarcarla (completed:false).
   * - Si no está completada, validar medir y marcar completada.
   * - Al completar: haptic, marca completed=true, limpia selección.
   * - El padre detecta la última serie completada y auto-añade la siguiente (autofilled=true). */
  const handleComplete = useCallback(() => {
    if (s.completed) {
      void tapSet();
      ctx.updateSet(i, { completed: false });
      ctx.onSelect(null);
      return;
    }
    const mideAlgo = Number(s.reps) > 0 || Number(s.durationSeconds) > 0;
    if (!mideAlgo) {
      void startTimer();
      ctx.setSetErrors((prev) => ({ ...prev, [i]: 'workout.errors.needs_measure' }));
      return;
    }
    void completeSet();
    ctx.updateSet(i, { completed: true });
    ctx.onSelect(null);
  }, [i, s.reps, s.durationSeconds, s.completed, ctx]);

  const isWarmup = s.isWarmup && ctx.showWarmupSets;
  const warmupBadge = isWarmup ? (
    <span className="label-caps rounded-sm bg-warning/20 px-2 py-0.5 text-warning border border-warning/30 font-mono tabular-nums">
      {ctx.t('workout.warmup')}
    </span>
  ) : null;

  // Selector W (calentamiento) - solo visible si showWarmupSets está activo
  const warmupToggle = ctx.showWarmupSets ? (
    <button
      type="button"
      onClick={() => ctx.updateSet(i, { isWarmup: !s.isWarmup })}
      aria-label={s.isWarmup ? ctx.t('workout.set_as_work') : ctx.t('workout.set_as_warmup')}
      aria-pressed={s.isWarmup}
      className={[
        'flex min-h-[44px] min-w-[44px] items-center justify-center gap-1 rounded-md flex-shrink-0',
        'transition-transform active:scale-95 disabled:opacity-50 disabled:cursor-not-allowed',
        s.isWarmup
          ? 'bg-warning/20 text-warning border border-warning/30'
          : 'bg-surface-2 text-fg-subtle hover:bg-surface-3',
      ].join(' ')}
    >
      <Flame className="h-3.5 w-3.5" aria-hidden="true" />
      <span className="label-caps text-[10px] font-bold">
        {s.isWarmup ? 'CAL' : ctx.t('workout.warmup_short')}
      </span>
    </button>
  ) : null;

  const setTypeBadge =
    s.setType && s.setType !== 'normal' ? (
      <span className="label-caps rounded-sm bg-accent/15 px-2 py-0.5 text-accent border border-accent/30">
        {SET_TYPE_BADGE[s.setType]}
      </span>
    ) : null;

  const prBadge = isPR ? (
    <span className="label-caps rounded-sm bg-accent px-2 py-0.5 text-accent-fg">PR</span>
  ) : null;

  /** ± del campo: misma escalera que el stepper del teclado, en 44 px. */
  const stepper = (field: 'weight' | 'reps', delta: number, step: number) => {
    const raw = field === 'weight' ? s.weight : s.reps;
    const current = raw === '' ? 0 : parseFloat(raw);
    if (Number.isNaN(current)) return;
    const next = Math.max(0, current + delta * step);
    const text = field === 'weight' ? String(next) : String(Math.round(next));
    if (field === 'weight') handleWeightChange(text);
    else handleRepsChange(text);
    if (rowError) ctx.onClearError(i);
  };

  return (
    <m.div
      key={s.id ?? `row-${i}`}
      initial={{ opacity: 0, y: 12, scale: 0.98 }}
      animate={{ opacity: 1, y: 0, scale: 1 }}
      transition={{ type: 'spring', stiffness: 300, damping: 25 }}
      className={`flex flex-col w-full gap-2 px-3 py-3 rounded-lg transition-colors ${
        rowError ? 'bg-error/5 border border-error/20' : 'bg-surface border border-line'
      } ${flash === 'success' ? 'ring-2 ring-success/40' : flash === 'warning' ? 'ring-2 ring-warning/40' : ''}`}
      data-index={i}
      data-completed={s.completed}
      data-testid={`set-row-${i}`}
    >
      {/* Nº de serie + badges + acciones secundarias agrupadas a la derecha */}
      <div className="flex items-center justify-between gap-2">
        <span className="label-caps text-fg-subtle">{ctx.t('workout.set_n', { n: i + 1 })}</span>
        <div className="flex items-center gap-1.5">
          {warmupBadge}
          {setTypeBadge}
          {prBadge}
          {(s.setType === 'bilbo' || s.blockType === 'bilbo') && <BilboIconBadge />}
          <button
            type="button"
            onClick={() => ctx.removeSet(i)}
            aria-label={ctx.t('workout.session_remove_set', { n: i + 1 })}
            className="flex min-h-11 min-w-11 items-center justify-center rounded-md text-fg-subtle hover:text-error active:bg-error/10"
          >
            ×
          </button>
        </div>
      </div>

      {/* FILA PRINCIPAL: PESO | REPS/TIEMPO | ✓ */}
      <div className="grid w-full grid-cols-[1fr_1fr_auto] items-end gap-2">
        {/* PESO */}
        <div className="min-w-0">
          <span className="label-caps mb-1 block text-fg-subtle">{ctx.weightUnit}</span>
          <InputNumber
            variant="compact"
            label={`${ctx.weightUnit} ${i + 1}`}
            value={s.weight}
            onChange={handleWeightChange}
            onFocus={handleFocus}
            step={0.5}
            min={0}
            max={500}
            decimals={1}
            error={!!rowError}
            widthClass="w-full"
            placeholder="0"
          />
        </div>

        {/* REPS / TIEMPO */}
        <div className="min-w-0">
          <span className="label-caps mb-1 block text-fg-subtle">
            {modo === 'time' ? ctx.t('workout.seconds') : ctx.t('workout.reps')}
          </span>
          {modo === 'time' ? (
            <InputNumber
              variant="compact"
              label={`${ctx.t('workout.seconds')} ${i + 1}`}
              value={s.durationSeconds ?? ''}
              onChange={handleDurationChange}
              onFocus={handleFocus}
              step={5}
              min={0}
              max={3600}
              decimals={0}
              error={!!rowError}
              widthClass="w-full"
              placeholder="0"
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  e.preventDefault();
                  handleComplete();
                }
              }}
            />
          ) : (
            <InputNumber
              variant="compact"
              label={`${ctx.t('workout.reps')} ${i + 1}`}
              value={s.reps}
              onChange={handleRepsChange}
              onFocus={handleFocus}
              step={1}
              min={0}
              max={999}
              decimals={0}
              error={!!rowError}
              widthClass="w-full"
              placeholder="0"
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  e.preventDefault();
                  handleComplete();
                }
              }}
            />
          )}
        </div>

        {/* BOTÓN ✓ COMPLETAR — siempre el mismo, en la misma posición */}
        <m.button
          type="button"
          onClick={handleComplete}
          aria-pressed={s.completed}
          aria-label={s.completed ? ctx.t('workout.uncomplete_set') : ctx.t('workout.complete_set')}
          whileTap={{ scale: 0.85 }}
          animate={{
            backgroundColor: s.completed ? 'var(--success)' : 'var(--surface-2)',
            color: s.completed ? 'var(--fg-inverse)' : 'var(--fg-subtle)',
          }}
          transition={{ type: 'spring', stiffness: 400, damping: 20 }}
          className="flex h-12 w-12 items-center justify-center rounded-md flex-shrink-0 hover:bg-surface-3 hover:text-fg"
        >
          <Check className="h-5 w-5" strokeWidth={3} />
        </m.button>
      </div>

      {/* ± para ajustar sin teclado: área táctil de 44 px en ambos */}
      <div className="grid grid-cols-2 gap-2">
        <div className="grid grid-cols-2 gap-1">
          <button
            type="button"
            onClick={() => stepper('weight', -1, 2.5)}
            aria-label={`${ctx.t('workout.weight_minus')} ${ctx.weightUnit}`}
            className="min-h-11 rounded-md bg-surface-2 text-fg-muted text-lg font-medium active:bg-surface-3"
          >
            −
          </button>
          <button
            type="button"
            onClick={() => stepper('weight', 1, 2.5)}
            aria-label={`${ctx.t('workout.weight_plus')} ${ctx.weightUnit}`}
            className="min-h-11 rounded-md bg-surface-2 text-fg-muted text-lg font-medium active:bg-surface-3"
          >
            +
          </button>
        </div>
        <div className="grid grid-cols-2 gap-1">
          <button
            type="button"
            onClick={() => stepper('reps', -1, 1)}
            aria-label={ctx.t('workout.reps_minus')}
            className="min-h-11 rounded-md bg-surface-2 text-fg-muted text-lg font-medium active:bg-surface-3"
          >
            −
          </button>
          <button
            type="button"
            onClick={() => stepper('reps', 1, 1)}
            aria-label={ctx.t('workout.reps_plus')}
            className="min-h-11 rounded-md bg-surface-2 text-fg-muted text-lg font-medium active:bg-surface-3"
          >
            +
          </button>
        </div>
      </div>

      {/* FILA RPE — chips segmentados 5-10 + selector W (calentamiento) */}
      <div className="flex w-full max-w-full items-center gap-2">
        <span className="label-caps text-fg-subtle flex-shrink-0 whitespace-nowrap">
          {ctx.t('workout.rpe')}
        </span>
        <div
          className="flex-1 min-w-0 grid grid-cols-6 gap-1"
          role="group"
          aria-label={ctx.t('workout.rpe_label')}
        >
          {[5, 6, 7, 8, 9, 10].map((rpe) => (
            <button
              key={rpe}
              type="button"
              onClick={() => handleRPEChange(rpe)}
              aria-pressed={currentRPE === rpe}
              aria-label={`${ctx.t('workout.rpe')} ${rpe}`}
              className={[
                'min-h-11 rounded-md font-mono text-sm font-medium transition-colors',
                'active:scale-[0.95]',
                currentRPE === rpe
                  ? 'bg-accent text-accent-fg font-bold'
                  : 'bg-surface-2 text-fg-muted hover:bg-surface-3 hover:text-fg',
              ].join(' ')}
            >
              {rpe}
            </button>
          ))}
        </div>
        {warmupToggle}
      </div>
    </m.div>
  );
});

SetRow.displayName = 'SetRow';

interface WorkoutSetListProps {
  sets: SetData[];
  /** Encabezado del bloque; la maqueta lo pone junto a "SERIE n". */
  exerciseName?: string;
  showWarmupSets: boolean;
  setErrors: Record<number, string>;
  setSetErrors: React.Dispatch<React.SetStateAction<Record<number, string>>>;
  updateSet: (index: number, data: Partial<SetData>) => void;
  removeSet: (index: number) => void;
  checkIsNewPR: (weight: string, reps: string) => boolean;
  weightUnit: string;
  convert: (kg: number) => number;
  convertToKg: (local: number) => number;
  /**
   * Cómo se registra el ejercicio activo y cómo cambiarlo.
   *
   * Vive en el padre y no aquí porque es del **ejercicio**, no de la lista: al
   * cambiar de ejercicio tiene que volver a repeticiones, y un estado local aquí
   * dejaría el cronómetro puesto sobre un press banca.
   */
  loggingMode: 'reps' | 'time';
  onLoggingModeChange: (mode: 'reps' | 'time') => void;
  /**
   * Modo Bilbo activado/deshabilitado para el ejercicio actual.
   */
  bilboEnabled?: boolean;
  onBilboToggle?: (enabled: boolean) => void;
  /**
   * Serie que la pantalla pide abrir (la primera que falla al guardar). El
   * `nonce` distingue dos peticiones seguidas sobre la misma serie.
   */
  focusSet?: { index: number; nonce: number } | null;
  /** Modalidad de carga del ejercicio activo (para etiquetado y lógica de lastre). */
  loadType?: string;
  /** Usuario actual para query de sesión anterior. */
  userId: string;
  /** Ejercicio activo para query de sesión anterior. */
  exerciseId: string;
  /**
   * 1RM de referencia (kg) para estimar las reps del peso seleccionado. Sin
   * valor fiable la pantalla lo dice en vez de inventar un número.
   */
  reference1RM?: number | null;
  /** Peso corporal vigente en modo peso corporal: el kg escrito es lastre. */
  bodyweightKg?: number | null;
}

/**
 * Bloque de series — una serie activa a la vez, en orden natural (1, 2, 3…).
 *
 * Las confirmadas se recogen en un resumen compacto y corregible; la que se
 * está anotando ocupa la fila completa, con etiquetas visibles (kg / reps),
 * ± de área táctil y RPE en chips. Al confirmar, el padre añade la siguiente.
 */
export const WorkoutSetList = memo(function WorkoutSetList({
  sets,
  exerciseName,
  showWarmupSets,
  setErrors,
  setSetErrors,
  updateSet,
  removeSet,
  checkIsNewPR,
  weightUnit,
  convert,
  convertToKg,
  loggingMode,
  onLoggingModeChange,
  focusSet,
  loadType,
  userId,
  exerciseId,
  bilboEnabled,
  onBilboToggle,
  reference1RM = null,
  bodyweightKg = null,
}: WorkoutSetListProps) {
  const { t } = useTranslation();
  const [pickedIndex, setPickedIndex] = useState<number | null>(null);
  const [showDetails, setShowDetails] = useState(false);

  // Query de la última sesión de este ejercicio (para mostrar "Last: 80×8" inline)
  const { data: lastExerciseSets = [] } = useQuery({
    queryKey: ['lastExerciseSets', userId, exerciseId],
    queryFn: () => fetchLastExerciseSets(userId, exerciseId),
    staleTime: 1000 * 60 * 5,
    enabled: !!userId && !!exerciseId,
  });
  const lastSet = lastExerciseSets[0];

  const onSelect = useCallback((index: number | null) => {
    setPickedIndex(index);
    setShowDetails(false);
  }, []);

  const focusIndex = focusSet?.index;
  const focusNonce = focusSet?.nonce;
  useEffect(() => {
    if (focusIndex != null) onSelect(focusIndex);
  }, [focusIndex, focusNonce, onSelect]);

  const onClearError = useCallback(
    (index: number) =>
      setSetErrors((prev) => {
        const next = { ...prev };
        delete next[index];
        return next;
      }),
    [setSetErrors],
  );

  if (sets.length === 0) return null;

  /** La serie que se está anotando: la que el usuario abrió, o la primera sin confirmar. */
  const firstPending = sets.findIndex((s) => !s.completed);
  const activeIndex =
    pickedIndex !== null && pickedIndex < sets.length
      ? pickedIndex
      : firstPending === -1
        ? sets.length - 1
        : firstPending;
  const active = sets[activeIndex];
  const error = setErrors[activeIndex];
  const hasDetails = !!(active.notes || (active.setType && active.setType !== 'normal'));
  const confirmadas = sets.filter((s) => s.completed).length;

  // Repeticiones aproximadas con el peso de la serie activa: se recalcula en
  // cuanto cambia el peso (teclado o ±). Sin referencia fiable se dice.
  const pesoActivoKg = (() => {
    const display = Number(active.weight);
    if (!active.weight || Number.isNaN(display)) return null;
    const kg = convertToKg(display);
    if (!Number.isFinite(kg)) return null;
    return loadType === 'bodyweight' || loadType === 'bodyweight_loaded'
      ? kg + (bodyweightKg ?? 0)
      : kg;
  })();
  const repEstimate = estimateRepsForWeight(pesoActivoKg ?? Number.NaN, reference1RM);

  // Recordatorio efímero del valor de la serie anterior: solo aparece cuando la
  // fila activa está vacía (recién abierta o tras borrar lo heredado).
  const prev = activeIndex > 0 ? sets[activeIndex - 1] : null;
  const previousHint =
    prev && prev.reps && prev.weight && !active.reps && !active.weight
      ? `${t('workout.previous_set')}: ${displayWeight(prev.weight, convert)} ${weightUnit} × ${prev.reps}`
      : null;

  // Contexto compartido para las filas
  const rowCtx = {
    checkIsNewPR,
    convert,
    convertToKg,
    weightUnit,
    t,
    setErrors,
    onClearError,
    updateSet,
    removeSet,
    showWarmupSets,
    onSelect,
    setSetErrors,
    lastSet,
    pickedIndex,
  };

  return (
    <div className="space-y-3">
      {/* HEADER EJERCICIO — compacto con icono músculo */}
      <div className="flex flex-wrap items-center justify-between gap-2 px-1">
        <div className="flex items-center gap-2 min-w-0">
          {muscleIcon(loadType)}
          {exerciseName && (
            <span className="text-lg font-display font-semibold tracking-tight text-fg truncate">
              {exerciseName}
            </span>
          )}
          {confirmadas > 0 && (
            <span className="label-caps text-fg-subtle">
              {t('workout.sets_done_count', { count: confirmadas })}
            </span>
          )}
        </div>

        {/* Selector modo reps/time — toggle button */}
        <div className="flex-shrink-0">
          <button
            type="button"
            onClick={() => {
              const next = loggingMode === 'reps' ? 'time' : 'reps';
              onLoggingModeChange(next);
              // Limpiar dato del modo que se abandona
              if (next === 'time') updateSet(activeIndex, { reps: '' });
              else updateSet(activeIndex, { durationSeconds: '' });
              if (error) onClearError(activeIndex);
            }}
            className={`label-caps px-3 py-1.5 rounded-md border transition-colors flex items-center gap-1.5 min-w-[100px] ${
              loggingMode === 'reps'
                ? 'bg-accent text-accent-fg border-accent'
                : 'bg-surface-2 text-fg-muted border-line-interactive'
            }`}
            aria-pressed={loggingMode === 'time'}
          >
            <span className="flex items-center gap-1">
              {loggingMode === 'reps' ? (
                <>
                  <span className="font-medium">{t('workout.mode_reps')}</span>
                  <span className="text-[10px] opacity-50">/</span>
                  <span className="opacity-50">{t('workout.mode_time')}</span>
                </>
              ) : (
                <>
                  <span className="opacity-50">{t('workout.mode_reps')}</span>
                  <span className="text-[10px] opacity-50">/</span>
                  <span className="font-medium">{t('workout.mode_time')}</span>
                </>
              )}
            </span>
          </button>
        </div>

        {/* Toggle Bilbo — solo si hay ejercicio seleccionado */}
        {exerciseId && bilboEnabled !== undefined && onBilboToggle && (
          <div className="flex-shrink-0">
            <button
              type="button"
              onClick={() => onBilboToggle?.(!bilboEnabled)}
              className={`label-caps px-3 py-1.5 rounded-md border transition-colors flex items-center gap-1.5 min-w-[100px] ${
                bilboEnabled
                  ? 'bg-accent text-accent-fg border-accent'
                  : 'bg-surface-2 text-fg-muted border-line-interactive'
              }`}
              aria-pressed={bilboEnabled}
              aria-label={t(bilboEnabled ? 'bilbo.toggle_off' : 'bilbo.toggle_on')}
            >
              <span className="flex items-center gap-1">
                <Flash className="h-3.5 w-3.5" aria-hidden="true" />
                <span className="font-medium">
                  {bilboEnabled ? t('bilbo.toggle_off') : t('bilbo.toggle_on')}
                </span>
              </span>
            </button>
          </div>
        )}
      </div>

      {/* RESUMEN DE SERIES CONFIRMADAS — compacto y corregible */}
      {confirmadas > 0 && (
        <ul className="space-y-1" aria-label={t('workout.sets_done_summary')}>
          {sets.map((s, i) =>
            s.completed ? (
              <li key={s.id ?? `done-${i}`}>
                <div className="flex items-center gap-2 rounded-md border border-line bg-surface px-3 py-1.5">
                  <Check
                    className="h-4 w-4 flex-shrink-0 text-success"
                    strokeWidth={3}
                    aria-hidden="true"
                  />
                  <span className="label-caps text-fg-muted flex-1 truncate">
                    {t('workout.set_n', { n: i + 1 })}
                    {s.isWarmup && showWarmupSets ? ` · ${t('workout.warmup')}` : ''}
                  </span>
                  <span className="tabular text-sm text-fg">
                    {displayWeight(s.weight, convert) || '0'} {weightUnit} × {s.reps || '—'}
                  </span>
                  <button
                    type="button"
                    onClick={() => onSelect(i)}
                    aria-label={t('workout.edit_set', { n: i + 1 })}
                    className="flex min-h-11 min-w-11 items-center justify-center rounded-md text-fg-subtle hover:text-fg active:bg-surface-2"
                  >
                    <Edit className="h-4 w-4" aria-hidden="true" />
                  </button>
                  <button
                    type="button"
                    onClick={() => removeSet(i)}
                    aria-label={t('workout.session_remove_set', { n: i + 1 })}
                    className="flex min-h-11 min-w-11 items-center justify-center rounded-md text-fg-subtle hover:text-error active:bg-error/10"
                  >
                    ×
                  </button>
                </div>
              </li>
            ) : null,
          )}
        </ul>
      )}

      {/* SERIE ACTIVA — una sola a la vez */}
      <SetRow set={active} index={activeIndex} ctx={rowCtx} />

      {/* Repeticiones aproximadas con este peso */}
      {repEstimate.status === 'ok' && (
        <p className="px-1 text-xs text-fg-muted">
          {t('workout.approx_reps', { reps: repEstimate.reps })}
        </p>
      )}
      {repEstimate.status === 'insufficient_data' && (
        <p className="px-1 text-xs text-fg-subtle">{t('workout.approx_reps_no_data')}</p>
      )}
      {repEstimate.status === 'out_of_range' && (
        <p className="px-1 text-xs text-fg-subtle">{t('workout.approx_reps_out_of_range')}</p>
      )}

      {/* Cronómetro integrado en modo TIEMPO */}
      {loggingMode === 'time' && (
        <m.div
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          exit={{ opacity: 0, y: -8 }}
          className="mt-2 rounded-xl bg-surface-2 border border-line p-4"
        >
          <WorkTimer
            targetSeconds={null}
            onAccept={(seconds: number) => {
              // Determinar la serie objetivo para el tiempo:
              // 1. Si hay una serie explícitamente seleccionada (pickedIndex), usar esa
              // 2. Si no, buscar la serie que esté en modo tiempo (tiene durationSeconds pero no reps)
              // 3. Fallback: última serie del array (la siguiente por rellenar)
              let targetIndex = activeIndex;
              if (pickedIndex !== null && pickedIndex < sets.length) {
                targetIndex = pickedIndex;
              } else {
                const timeModeIndex = sets.findIndex(
                  (st) => Number(st.durationSeconds) > 0 && !st.reps,
                );
                if (timeModeIndex !== -1) targetIndex = timeModeIndex;
              }
              if (targetIndex !== null && targetIndex < sets.length) {
                updateSet(targetIndex, { durationSeconds: String(seconds) });
              }
            }}
          />
        </m.div>
      )}

      {/* Previous hint */}
      {previousHint && <div className="text-xs text-fg-subtle px-1">{previousHint}</div>}

      {/* Error de la fila activa */}
      {error && <div className="text-xs text-error px-1">{t(error)}</div>}

      {/* Detalles plegables (nota, tipo de serie) — de la serie activa */}
      <m.div
        initial={{ opacity: 0, height: 0 }}
        animate={{ opacity: 1, height: 'auto' }}
        exit={{ opacity: 0, height: 0 }}
        className="mt-2 space-y-3 overflow-hidden"
      >
        {/* Nota de serie */}
        <button
          type="button"
          onClick={() => setShowDetails((v) => !v)}
          aria-expanded={showDetails}
          className={`flex min-h-11 w-full items-center gap-1.5 rounded-md border px-3 label-caps transition-colors active:opacity-60 ${
            hasDetails ? 'border-accent text-accent' : 'border-line text-fg-subtle'
          }`}
        >
          <Check className="h-4 w-4" strokeWidth={3} />
          {t('workout.set_note')}
          <ChevronDown
            className={`ml-auto h-3.5 w-3.5 transition-transform ${showDetails ? 'rotate-180' : ''}`}
          />
        </button>
        {showDetails && (
          <div className="space-y-3 pl-10">
            <input
              type="text"
              placeholder={t('workout.set_note_placeholder')}
              value={active.notes ?? ''}
              onChange={(e) => updateSet(activeIndex, { notes: e.target.value.slice(0, 500) })}
              className="w-full glass-2 rounded-md px-3 py-2 text-sm text-fg outline-none border border-line-interactive focus:border-accent"
            />
            {/* Tipo de serie */}
            <div>
              <div className="label-caps mb-1.5 text-fg-subtle">{t('workout.set_type_label')}</div>
              <div className="flex flex-wrap gap-1.5">
                {SET_TYPES.map((val) => {
                  const on = (active.setType ?? 'normal') === val;
                  return (
                    <button
                      key={val}
                      type="button"
                      onClick={() => {
                        void tapSet();
                        updateSet(activeIndex, { setType: val });
                      }}
                      aria-pressed={on}
                      className={`min-h-11 rounded-md border px-2.5 text-xs font-medium transition-colors ${
                        on
                          ? 'border-accent bg-accent text-accent-fg'
                          : 'border-line bg-surface text-fg-muted'
                      }`}
                    >
                      {t(`workout.set_type_${val}`)}
                    </button>
                  );
                })}
              </div>
            </div>
          </div>
        )}
      </m.div>
    </div>
  );
});
