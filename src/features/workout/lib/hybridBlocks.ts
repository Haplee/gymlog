import type { BlockType, SetData } from '@shared/lib/types';
import {
  HYBRID_NOTIF_ID_MIN,
  HYBRID_NOTIF_ID_SPAN,
  hybridNotificationId,
} from '@shared/lib/hybridNotificationIds';

export { HYBRID_NOTIF_ID_MIN, HYBRID_NOTIF_ID_SPAN, hybridNotificationId };

/**
 * Motor de bloques híbridos (Fase 2).
 *
 * Todo lo que hay aquí es **puro**: no toca React, ni Zustand, ni Capacitor, ni
 * `Date.now()`. Las funciones reciben el reloj por parámetro. Eso es lo que
 * permite probar saltos de tiempo, pausas y rehidrataciones con timestamps
 * explícitos en vez de con esperas reales.
 *
 * La fuente de verdad es la **timeline precomputada**: una lista ordenada de
 * pasos (`prepare | work | rest`) con su duración. La UI y el store solo miran
 * en qué índice cae `now`; no hay fases inventadas ni transiciones implícitas.
 */

export type HybridEngineType = Exclude<BlockType, 'strength' | 'bilbo'>;

export type HybridPhase = 'prepare' | 'work' | 'rest';

export interface HybridStation {
  name: string;
  /** Segundos de trabajo de la estación. */
  durationSeconds: number;
  /** Descanso propio tras esta estación; si falta, se usa el del bloque. */
  restAfterSeconds?: number | null;
}

export interface HybridInterval {
  /** Duración cerrada en segundos. Si falta, el intervalo se mide por distancia. */
  durationSeconds?: number | null;
  /** Distancia objetivo. Sin duración, el paso es abierto y se cierra a mano. */
  distanceMeters?: number | null;
  restAfterSeconds?: number | null;
}

export interface HybridBlockConfig {
  type: HybridEngineType;
  /** Circuitos: número de rondas. AMRAP/interval: se ignora o se usa como nº de intervalos. */
  rounds?: number;
  /** Tope de AMRAP / test / trabajo por ronda. `null` = sin tope donde se permita. */
  workSeconds?: number | null;
  /** Descanso genérico entre estaciones, rondas o intervalos. */
  restSeconds?: number | null;
  /** Cuenta atrás inicial. 0 o ausente = sin preparación. */
  prepareSeconds?: number | null;
  /** Circuitos. */
  stations?: HybridStation[];
  /** Intervalos de carrera. */
  intervals?: HybridInterval[];
  /** `timed_test` sin tope: corre hacia arriba y se cierra a mano. */
  openEnded?: boolean;
  /** Etiqueta libre del bloque (no se usa para la lógica). */
  label?: string;
  /**
   * Índice estable del bloque dentro del entreno. Lo asigna el store al crearlo
   * y se persiste con el bloque; nunca se deriva de la posición en la lista de
   * la UI, que cambia al borrar otros bloques.
   */
  blockIndex?: number;
}

export interface HybridStep {
  index: number;
  phase: HybridPhase;
  /** `null` = fase abierta: no hay fin automático y se cierra a mano. */
  durationMs: number | null;
  /** 1-based. 0 en la preparación. */
  round: number;
  /** 0-based dentro de la ronda. `null` si no aplica. */
  stationIndex: number | null;
  targetDistanceMeters: number | null;
  /** Descanso prescrito tras este paso, en segundos. */
  restAfterSeconds: number | null;
  /** Nombre de estación o clave i18n de la fase. */
  label: string;
  /** `true` = `label` es una clave i18n; `false` = nombre literal de estación. */
  labelIsKey: boolean;
}

export type HybridAttentionReason = 'clock-jump' | 'clock-backwards' | 'rehydrated';

export type HybridBlockStatus = 'running' | 'paused' | 'finished' | 'aborted';

export interface HybridStepResult {
  stepIndex: number;
  phase: HybridPhase;
  round: number;
  stationIndex: number | null;
  /** Tiempo realmente medido en el paso, en ms. */
  elapsedMs: number;
  targetDurationSeconds: number | null;
  targetDistanceMeters: number | null;
  restAfterSeconds: number | null;
  stationName: string | null;
  completedAt: number;
}

export interface HybridBlockRuntime {
  id: string;
  config: HybridBlockConfig;
  timeline: HybridStep[];
  status: HybridBlockStatus;
  stepIndex: number;
  /** Inicio de pared del paso actual, o `null` si está pausado/terminado. */
  stepStartedAt: number | null;
  /** Fin absoluto del paso actual si es cerrado; `null` si es abierto. */
  stepEndsAt: number | null;
  /** Referencia monótona emparejada con las marcas de pared. */
  monoAt: number | null;
  wallAt: number | null;
  /** Tiempo acumulado de un paso abierto (excluye pausas). */
  elapsedMs: number;
  /** Remanente de un paso cerrado en pausa. */
  pausedRemainingMs: number | null;
  needsAttention: boolean;
  attentionReason: HybridAttentionReason | null;
  notificationIds: number[];
  results: HybridStepResult[];
  /** Última marca de actividad foreground; acota la rehidratación abierta. */
  lastActiveAt: number | null;
  /** `null` = sus resultados aún no se han volcado al entreno. */
  resultsSavedAt: number | null;
}

export interface HybridClock {
  now: number;
  mono: number;
}

export const CLOCK_JUMP_TOLERANCE_MS = 3000;
export const HYBRID_NOTIF_MAX_PER_BLOCK = 60;
export const DEFAULT_FOREGROUND_GRACE_MS = 1500;
export const MAX_HYBRID_STEP_SECONDS = 3600;

export type HybridConfigErrorCode =
  | 'invalid_type'
  | 'missing_cap'
  | 'invalid_rounds'
  | 'missing_stations'
  | 'invalid_station'
  | 'missing_intervals'
  | 'invalid_interval';

export class HybridConfigError extends Error {
  readonly code: HybridConfigErrorCode;

  constructor(code: HybridConfigErrorCode, message: string) {
    super(message);
    this.name = 'HybridConfigError';
    this.code = code;
  }
}

/* ------------------------------------------------------------------ validación ---- */

function positiveSeconds(value: unknown, code: HybridConfigErrorCode, what: string): number {
  const n = typeof value === 'number' ? value : Number.NaN;
  if (!Number.isFinite(n) || n <= 0 || n > MAX_HYBRID_STEP_SECONDS) {
    throw new HybridConfigError(
      code,
      `${what} debe ser un número de segundos entre 1 y ${MAX_HYBRID_STEP_SECONDS}`,
    );
  }
  return n;
}

function optionalRestSeconds(value: unknown): number | null {
  if (value == null) return null;
  const n = typeof value === 'number' ? value : Number.NaN;
  if (!Number.isFinite(n) || n < 0) return null;
  return Math.min(n, MAX_HYBRID_STEP_SECONDS);
}

function assertKnownType(type: string): asserts type is HybridEngineType {
  if (type !== 'amrap' && type !== 'circuit' && type !== 'interval_run' && type !== 'timed_test') {
    throw new HybridConfigError('invalid_type', `Tipo de bloque desconocido: ${type}`);
  }
}

/* -------------------------------------------------------------------- timeline ---- */

/**
 * Construye la lista ordenada de pasos. Es la única fuente de verdad: el store
 * no añade ni quita fases por su cuenta.
 *
 * Lanza `HybridConfigError` con un `code` estable cuando la configuración no
 * puede ejecutarse (AMRAP sin tope, circuito sin estaciones, intervalo vacío…).
 */
export function buildTimeline(config: HybridBlockConfig): HybridStep[] {
  assertKnownType(config.type);

  const steps: HybridStep[] = [];
  const push = (step: Omit<HybridStep, 'index'>): void => {
    steps.push({ ...step, index: steps.length });
  };

  const prepareSeconds = optionalRestSeconds(config.prepareSeconds);
  if (prepareSeconds != null && prepareSeconds > 0) {
    push({
      phase: 'prepare',
      durationMs: Math.round(prepareSeconds * 1000),
      round: 0,
      stationIndex: null,
      targetDistanceMeters: null,
      restAfterSeconds: null,
      label: 'workout.hybrid.phase_prepare',
      labelIsKey: true,
    });
  }

  if (config.type === 'amrap') {
    if (config.openEnded) {
      throw new HybridConfigError('missing_cap', 'AMRAP abierto no está permitido en esta fase');
    }
    const cap = positiveSeconds(config.workSeconds, 'missing_cap', 'El tope de AMRAP');
    push({
      phase: 'work',
      durationMs: Math.round(cap * 1000),
      round: 1,
      stationIndex: null,
      targetDistanceMeters: null,
      restAfterSeconds: optionalRestSeconds(config.restSeconds),
      label: 'workout.hybrid.phase_work',
      labelIsKey: true,
    });
    return steps;
  }

  if (config.type === 'timed_test') {
    if (config.openEnded) {
      push({
        phase: 'work',
        durationMs: null,
        round: 1,
        stationIndex: null,
        targetDistanceMeters: null,
        restAfterSeconds: optionalRestSeconds(config.restSeconds),
        label: 'workout.hybrid.phase_work',
        labelIsKey: true,
      });
      return steps;
    }
    const cap = positiveSeconds(config.workSeconds, 'missing_cap', 'El tope del test');
    push({
      phase: 'work',
      durationMs: Math.round(cap * 1000),
      round: 1,
      stationIndex: null,
      targetDistanceMeters: null,
      restAfterSeconds: optionalRestSeconds(config.restSeconds),
      label: 'workout.hybrid.phase_work',
      labelIsKey: true,
    });
    return steps;
  }

  if (config.type === 'circuit') {
    const rounds = config.rounds ?? 1;
    if (!Number.isInteger(rounds) || rounds < 1) {
      throw new HybridConfigError('invalid_rounds', 'El circuito necesita al menos una ronda');
    }
    const stations = config.stations ?? [];
    if (stations.length === 0) {
      throw new HybridConfigError('missing_stations', 'El circuito necesita al menos una estación');
    }
    const restFallback = optionalRestSeconds(config.restSeconds);

    for (let round = 1; round <= rounds; round += 1) {
      for (let s = 0; s < stations.length; s += 1) {
        const station = stations[s]!;
        const name = typeof station.name === 'string' ? station.name.trim() : '';
        if (!name) {
          throw new HybridConfigError('invalid_station', 'Cada estación necesita un nombre');
        }
        const duration = positiveSeconds(
          station.durationSeconds,
          'invalid_station',
          `La duración de «${name}»`,
        );
        const rest = optionalRestSeconds(station.restAfterSeconds) ?? restFallback;

        push({
          phase: 'work',
          durationMs: Math.round(duration * 1000),
          round,
          stationIndex: s,
          targetDistanceMeters: null,
          restAfterSeconds: rest,
          label: name,
          labelIsKey: false,
        });

        const isLast = round === rounds && s === stations.length - 1;
        if (!isLast && rest != null && rest > 0) {
          const nextRound = s === stations.length - 1;
          push({
            phase: 'rest',
            durationMs: Math.round(rest * 1000),
            round: nextRound ? round + 1 : round,
            stationIndex: nextRound ? 0 : s + 1,
            targetDistanceMeters: null,
            restAfterSeconds: rest,
            label: nextRound ? 'workout.hybrid.next_round' : 'workout.hybrid.phase_rest',
            labelIsKey: true,
          });
        }
      }
    }
    return steps;
  }

  // interval_run
  const intervals = config.intervals ?? [];
  if (intervals.length === 0) {
    throw new HybridConfigError('missing_intervals', 'El bloque de intervalos está vacío');
  }
  const restFallback = optionalRestSeconds(config.restSeconds);

  intervals.forEach((interval, i) => {
    const rawDuration = interval.durationSeconds;
    const hasDuration =
      typeof rawDuration === 'number' && Number.isFinite(rawDuration) && rawDuration > 0;
    const rawDistance = interval.distanceMeters;
    const hasDistance =
      typeof rawDistance === 'number' && Number.isFinite(rawDistance) && rawDistance > 0;

    if (!hasDuration && !hasDistance) {
      throw new HybridConfigError(
        'invalid_interval',
        'Cada intervalo necesita duración o distancia',
      );
    }
    if (hasDuration && rawDuration > MAX_HYBRID_STEP_SECONDS) {
      throw new HybridConfigError(
        'invalid_interval',
        `El intervalo supera ${MAX_HYBRID_STEP_SECONDS} s`,
      );
    }

    const rest = optionalRestSeconds(interval.restAfterSeconds) ?? restFallback;
    push({
      phase: 'work',
      durationMs: hasDuration ? Math.round(rawDuration * 1000) : null,
      round: i + 1,
      stationIndex: null,
      targetDistanceMeters: hasDistance ? Math.round(rawDistance) : null,
      restAfterSeconds: rest,
      label: 'workout.hybrid.phase_work',
      labelIsKey: true,
    });

    const isLast = i === intervals.length - 1;
    if (!isLast && rest != null && rest > 0) {
      push({
        phase: 'rest',
        durationMs: Math.round(rest * 1000),
        round: i + 2,
        stationIndex: null,
        targetDistanceMeters: null,
        restAfterSeconds: rest,
        label: 'workout.hybrid.next_interval',
        labelIsKey: true,
      });
    }
  });

  return steps;
}

/* ------------------------------------------------------------------ localización ---- */

export interface LocatedStep {
  index: number;
  stepStartMs: number;
  stepEndMs: number | null;
}

/**
 * Busca en qué paso cae `now` partiendo del inicio del paso actual. O(n) simple:
 * las timelines reales tienen decenas de pasos, no miles. Si `now` supera el
 * final de la timeline devuelve `null` (bloque terminado).
 */
export function locateTimelineIndex(
  timeline: readonly HybridStep[],
  stepIndex: number,
  stepStartMs: number,
  nowMs: number,
): LocatedStep | null {
  if (timeline.length === 0) return null;
  let cursor = stepStartMs;
  for (let i = Math.max(0, Math.min(stepIndex, timeline.length)); i < timeline.length; i += 1) {
    const step = timeline[i]!;
    if (step.durationMs == null) {
      return { index: i, stepStartMs: cursor, stepEndMs: null };
    }
    const end = cursor + step.durationMs;
    if (nowMs < end) return { index: i, stepStartMs: cursor, stepEndMs: end };
    cursor = end;
  }
  return null;
}

export interface AdvanceResult {
  /** Índice del primer paso que no ha terminado, o `timeline.length`. */
  index: number;
  stepStartMs: number;
  stepEndMs: number | null;
  /** Pasos que se han cruzado por completo desde `stepIndex`. */
  completed: number[];
}

/**
 * Avanza por los pasos cerrados consumidos. Se detiene en el primero abierto o
 * en el que aún no ha terminado.
 *
 * No inventa resultados: devuelve qué índices han pasado para que el store
 * decida si tiene evidencia de que el usuario los completó (un solo paso) o si
 * fue un salto grande (ninguno).
 */
export function advanceClosedSteps(
  timeline: readonly HybridStep[],
  stepIndex: number,
  stepStartMs: number,
  nowMs: number,
): AdvanceResult {
  const completed: number[] = [];
  let cursor = stepStartMs;
  let i = Math.max(0, Math.min(stepIndex, timeline.length));

  while (i < timeline.length) {
    const step = timeline[i]!;
    if (step.durationMs == null) {
      return { index: i, stepStartMs: cursor, stepEndMs: null, completed };
    }
    const end = cursor + step.durationMs;
    if (nowMs < end) {
      return { index: i, stepStartMs: cursor, stepEndMs: end, completed };
    }
    completed.push(i);
    cursor = end;
    i += 1;
  }

  return { index: i, stepStartMs: cursor, stepEndMs: null, completed };
}

/* ---------------------------------------------------------------- runtime puro ---- */

export function stepKey(blockId: string, stepIndex: number): string {
  return `${blockId}:${stepIndex}`;
}

export function createBlockRuntime(
  id: string,
  config: HybridBlockConfig,
  timeline: HybridStep[],
  clock: HybridClock,
): HybridBlockRuntime {
  const first = timeline[0];
  if (!first) {
    throw new HybridConfigError('invalid_type', 'La timeline no puede estar vacía');
  }
  return {
    id,
    config,
    timeline,
    status: 'running',
    stepIndex: 0,
    stepStartedAt: clock.now,
    stepEndsAt: first.durationMs != null ? clock.now + first.durationMs : null,
    monoAt: clock.mono,
    wallAt: clock.now,
    elapsedMs: 0,
    pausedRemainingMs: null,
    needsAttention: false,
    attentionReason: null,
    notificationIds: [],
    results: [],
    lastActiveAt: clock.now,
    resultsSavedAt: null,
  };
}

function clamp(value: number, min: number, max: number): number {
  return Math.min(Math.max(value, min), max);
}

export function elapsedMsForOpenStep(block: HybridBlockRuntime, nowMs: number): number {
  const step = block.timeline[block.stepIndex];
  if (!step || step.durationMs != null) return 0;
  if (block.status === 'running' && block.stepStartedAt != null) {
    return Math.max(0, block.elapsedMs + (nowMs - block.stepStartedAt));
  }
  return Math.max(0, block.elapsedMs);
}

function pauseForAttention(
  block: HybridBlockRuntime,
  clock: HybridClock,
  reason: HybridAttentionReason | null,
): HybridBlockRuntime {
  const needsAttention = reason !== null;
  const step = block.timeline[block.stepIndex];
  if (!step) {
    return {
      ...block,
      status: 'paused',
      needsAttention,
      attentionReason: reason,
    };
  }

  if (step.durationMs == null) {
    return {
      ...block,
      status: 'paused',
      stepStartedAt: null,
      stepEndsAt: null,
      elapsedMs: elapsedMsForOpenStep(block, clock.now),
      pausedRemainingMs: null,
      needsAttention,
      attentionReason: reason,
      wallAt: clock.now,
      monoAt: clock.mono,
    };
  }

  const end = block.stepEndsAt ?? clock.now + step.durationMs;
  return {
    ...block,
    status: 'paused',
    stepStartedAt: null,
    stepEndsAt: null,
    pausedRemainingMs: clamp(end - clock.now, 0, step.durationMs),
    needsAttention,
    attentionReason: reason,
    wallAt: clock.now,
    monoAt: clock.mono,
  };
}

function clockGuard(
  block: HybridBlockRuntime,
  step: HybridStep,
  clock: HybridClock,
): HybridAttentionReason | null {
  if (block.monoAt != null && block.wallAt != null) {
    const wallDelta = clock.now - block.wallAt;
    const monoDelta = clock.mono - block.monoAt;
    if (monoDelta < 0) return 'clock-jump';
    if (Math.abs(wallDelta - monoDelta) > CLOCK_JUMP_TOLERANCE_MS) return 'clock-jump';
  }

  if (block.stepStartedAt != null && clock.now < block.stepStartedAt) {
    return 'clock-backwards';
  }

  if (step.durationMs != null && block.stepEndsAt != null) {
    const remaining = block.stepEndsAt - clock.now;
    if (remaining > step.durationMs) return 'clock-backwards';
  }

  return null;
}

export function pauseBlockRuntime(
  block: HybridBlockRuntime,
  clock: HybridClock,
): HybridBlockRuntime {
  if (block.status !== 'running') return block;
  return pauseForAttention(block, clock, null);
}

export function resumeBlockRuntime(
  block: HybridBlockRuntime,
  clock: HybridClock,
): HybridBlockRuntime {
  if (block.status !== 'paused') return block;
  const step = block.timeline[block.stepIndex];
  if (!step) return block;

  if (step.durationMs == null) {
    return {
      ...block,
      status: 'running',
      stepStartedAt: clock.now,
      stepEndsAt: null,
      pausedRemainingMs: null,
      needsAttention: false,
      attentionReason: null,
      wallAt: clock.now,
      monoAt: clock.mono,
      lastActiveAt: clock.now,
    };
  }

  const remaining = clamp(block.pausedRemainingMs ?? step.durationMs, 0, step.durationMs);
  return {
    ...block,
    status: 'running',
    stepStartedAt: clock.now,
    stepEndsAt: clock.now + remaining,
    pausedRemainingMs: null,
    needsAttention: false,
    attentionReason: null,
    wallAt: clock.now,
    monoAt: clock.mono,
    lastActiveAt: clock.now,
  };
}

function resultFromStep(
  step: HybridStep,
  elapsedMs: number,
  completedAt: number,
): HybridStepResult {
  return {
    stepIndex: step.index,
    phase: step.phase,
    round: step.round,
    stationIndex: step.stationIndex,
    elapsedMs: Math.max(0, Math.round(elapsedMs)),
    targetDurationSeconds:
      step.durationMs != null ? Math.max(1, Math.round(step.durationMs / 1000)) : null,
    targetDistanceMeters: step.targetDistanceMeters,
    restAfterSeconds: step.restAfterSeconds,
    stationName: step.labelIsKey ? null : step.label,
    completedAt,
  };
}

function moveToNextStep(
  block: HybridBlockRuntime,
  stepIndex: number,
  stepStartMs: number,
  clock: HybridClock,
  changes: Partial<HybridBlockRuntime> = {},
): HybridBlockRuntime {
  if (stepIndex >= block.timeline.length) {
    return {
      ...block,
      ...changes,
      status: 'finished',
      stepIndex: block.timeline.length,
      stepStartedAt: null,
      stepEndsAt: null,
      pausedRemainingMs: null,
      elapsedMs: 0,
      notificationIds: [],
      wallAt: clock.now,
      monoAt: clock.mono,
      lastActiveAt: clock.now,
    };
  }

  const next = block.timeline[stepIndex]!;
  return {
    ...block,
    ...changes,
    status: 'running',
    stepIndex,
    stepStartedAt: stepStartMs,
    stepEndsAt: next.durationMs != null ? stepStartMs + next.durationMs : null,
    pausedRemainingMs: null,
    elapsedMs: 0,
    wallAt: clock.now,
    monoAt: clock.mono,
    lastActiveAt: clock.now,
  };
}

export interface AdvanceOutcome {
  block: HybridBlockRuntime;
  changed: boolean;
  /** Clave del paso que debe sonar en foreground, o `null`. */
  chimeKey: string | null;
  finished: boolean;
  crossedSteps: number;
}

/**
 * Tick de un bloque **cerrado**. No hace nada si el paso actual es abierto: esos
 * se cierran con `completeOpenPhase` / `skipStep`.
 */
export function advanceBlockRuntime(
  block: HybridBlockRuntime,
  clock: HybridClock,
  opts: { silent?: boolean } = {},
): AdvanceOutcome {
  if (block.status !== 'running') {
    return {
      block,
      changed: false,
      chimeKey: null,
      finished: block.status === 'finished',
      crossedSteps: 0,
    };
  }
  const step = block.timeline[block.stepIndex];
  if (!step) {
    return { block, changed: false, chimeKey: null, finished: true, crossedSteps: 0 };
  }

  const guard = clockGuard(block, step, clock);
  if (guard) {
    return {
      block: pauseForAttention(block, clock, guard),
      changed: true,
      chimeKey: null,
      finished: false,
      crossedSteps: 0,
    };
  }

  if (step.durationMs == null || block.stepEndsAt == null || clock.now < block.stepEndsAt) {
    return { block, changed: false, chimeKey: null, finished: false, crossedSteps: 0 };
  }

  const stepStart = block.stepStartedAt ?? block.stepEndsAt - step.durationMs;
  const advance = advanceClosedSteps(block.timeline, block.stepIndex, stepStart, clock.now);
  const crossed = advance.completed;

  let results = block.results;
  let chimeKey: string | null = null;

  // Solo se registra un resultado cuando el tick vio terminar **un** paso. Un
  // salto que cruza varios (app cerrada, reloj ido) no permite afirmar que el
  // usuario los hiciera: se avanza el índice, pero no se inventan series.
  if (crossed.length === 1) {
    const completedIndex = crossed[0]!;
    const completedStep = block.timeline[completedIndex]!;
    if (completedStep.phase === 'work') {
      results = [
        ...results,
        resultFromStep(completedStep, completedStep.durationMs ?? 0, clock.now),
      ];
    }
    // El aviso in-app solo tiene sentido si llegamos a tiempo. Si el paso
    // terminó hace más de la cuenta (app en segundo plano), la notificación del
    // sistema ya avisó y un timbre al volver sería ruido a destiempo.
    const late =
      block.stepEndsAt != null && clock.now - block.stepEndsAt > DEFAULT_FOREGROUND_GRACE_MS;
    if (!opts.silent && !late) chimeKey = stepKey(block.id, completedIndex);
  }

  const nextBlock = moveToNextStep(block, advance.index, advance.stepStartMs, clock, {
    results,
  });

  return {
    block: nextBlock,
    changed: true,
    chimeKey,
    finished: nextBlock.status === 'finished',
    crossedSteps: crossed.length,
  };
}

/**
 * Cierra manualmente una fase abierta. Es el único camino para terminarla; una
 * cerrada usa el reloj.
 */
export function completeOpenPhase(
  block: HybridBlockRuntime,
  clock: HybridClock,
): { block: HybridBlockRuntime; result: HybridStepResult | null } {
  const step = block.timeline[block.stepIndex];
  if (!step || step.durationMs != null) return { block, result: null };

  const elapsed = elapsedMsForOpenStep(block, clock.now);
  const result = step.phase === 'work' ? resultFromStep(step, elapsed, clock.now) : null;
  const results = result ? [...block.results, result] : block.results;
  const next = moveToNextStep(block, block.stepIndex + 1, clock.now, clock, {
    results,
  });
  return { block: next, result };
}

/** Salta el paso actual sin registrar resultado. */
export function skipStepRuntime(block: HybridBlockRuntime, clock: HybridClock): HybridBlockRuntime {
  if (block.status === 'finished' || block.status === 'aborted') return block;
  return moveToNextStep(block, block.stepIndex + 1, clock.now, clock);
}

/**
 * Rehidratación. Un bloque cerrado que corría recomputa su índice real; una
 * fase abierta se pausa y su tiempo se acota por la última actividad conocida,
 * para no sumar las horas que la app estuvo cerrada.
 */
export function rehydrateBlockRuntime(
  block: HybridBlockRuntime,
  clock: HybridClock,
): HybridBlockRuntime {
  const timeline = Array.isArray(block.timeline) ? block.timeline : [];
  const base: HybridBlockRuntime = {
    ...block,
    timeline,
    notificationIds: [],
  };

  if (!timeline.length) {
    return { ...base, status: 'aborted', stepStartedAt: null, stepEndsAt: null };
  }

  if (base.status !== 'running') {
    return {
      ...base,
      wallAt: clock.now,
      monoAt: clock.mono,
      lastActiveAt: clock.now,
    };
  }

  const step = timeline[Math.min(base.stepIndex, timeline.length - 1)];
  if (!step) {
    return { ...base, status: 'aborted', stepStartedAt: null, stepEndsAt: null };
  }

  if (step.durationMs == null) {
    const start = base.stepStartedAt ?? clock.now;
    const bound = Math.max(start, base.lastActiveAt ?? start);
    return {
      ...base,
      status: 'paused',
      stepStartedAt: null,
      stepEndsAt: null,
      elapsedMs: Math.max(0, base.elapsedMs + (bound - start)),
      pausedRemainingMs: null,
      attentionReason: 'rehydrated',
      wallAt: clock.now,
      monoAt: clock.mono,
      lastActiveAt: clock.now,
    };
  }

  const start = base.stepStartedAt ?? clock.now;
  const located = locateTimelineIndex(timeline, base.stepIndex, start, clock.now);
  if (!located) {
    return {
      ...base,
      status: 'finished',
      stepIndex: timeline.length,
      stepStartedAt: null,
      stepEndsAt: null,
      pausedRemainingMs: null,
      elapsedMs: 0,
      wallAt: clock.now,
      monoAt: clock.mono,
      lastActiveAt: clock.now,
    };
  }

  const current = timeline[located.index]!;
  if (current.durationMs == null) {
    const bound = Math.max(located.stepStartMs, base.lastActiveAt ?? located.stepStartMs);
    return {
      ...base,
      status: 'paused',
      stepIndex: located.index,
      stepStartedAt: null,
      stepEndsAt: null,
      elapsedMs: Math.max(0, bound - located.stepStartMs),
      pausedRemainingMs: null,
      attentionReason: 'rehydrated',
      wallAt: clock.now,
      monoAt: clock.mono,
      lastActiveAt: clock.now,
    };
  }

  return {
    ...base,
    status: 'running',
    stepIndex: located.index,
    stepStartedAt: located.stepStartMs,
    stepEndsAt: located.stepEndMs,
    pausedRemainingMs: null,
    elapsedMs: 0,
    wallAt: clock.now,
    monoAt: clock.mono,
    lastActiveAt: clock.now,
  };
}

/* -------------------------------------------------------------------- selectores ---- */

export function remainingMsForBlock(block: HybridBlockRuntime, nowMs: number): number | null {
  const step = block.timeline[block.stepIndex];
  if (!step || step.durationMs == null) return null;
  if (block.status === 'paused' && block.pausedRemainingMs != null) {
    return Math.max(0, block.pausedRemainingMs);
  }
  if (block.stepEndsAt == null) return null;
  return Math.max(0, block.stepEndsAt - nowMs);
}

export function blockProgress(block: HybridBlockRuntime): number {
  if (block.timeline.length === 0) return 0;
  return Math.min(1, block.stepIndex / block.timeline.length);
}

/** `mm:ss` a partir de milisegundos. Nunca negativo. */
export function formatClockMs(ms: number): string {
  const totalSeconds = Math.max(0, Math.ceil(ms / 1000));
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`;
}

export function currentStep(block: HybridBlockRuntime): HybridStep | null {
  return block.timeline[block.stepIndex] ?? null;
}

/* ------------------------------------------------------------------ notificaciones ---- */

export interface HybridNotificationTarget {
  id: number;
  stepIndex: number;
  atMs: number;
}

/**
 * Límites countdown que merecen aviso nativo. Solo se programan pasos cerrados
 * contiguos: al llegar a una fase abierta no se puede saber cuándo termina.
 */
export function notificationTargetsForBlock(
  block: HybridBlockRuntime,
  nowMs: number,
  opts: { max?: number; graceMs?: number } = {},
): HybridNotificationTarget[] {
  if (block.status !== 'running') return [];
  const max = opts.max ?? HYBRID_NOTIF_MAX_PER_BLOCK;
  const graceMs = opts.graceMs ?? DEFAULT_FOREGROUND_GRACE_MS;
  const first = block.timeline[block.stepIndex];
  if (!first || first.durationMs == null || block.stepEndsAt == null) return [];

  const targets: HybridNotificationTarget[] = [];
  let end = block.stepEndsAt;

  for (let i = block.stepIndex; i < block.timeline.length && targets.length < max; i += 1) {
    const step = block.timeline[i]!;
    if (step.durationMs == null) break;
    if (i > block.stepIndex) end += step.durationMs;
    targets.push({
      id: hybridNotificationId(block.id, i),
      stepIndex: i,
      atMs: end + graceMs,
    });
  }

  // No se programa nada que ya haya pasado: el sistema lo dispararía al
  // instante y sería un aviso a destiempo.
  return targets.filter((t) => t.atMs > nowMs);
}

/* --------------------------------------------------------------------- guardado ---- */

export interface HybridBlockResultSource {
  config: HybridBlockConfig;
  results: readonly HybridStepResult[];
}

/**
 * Convierte los resultados medidos en filas del entreno.
 *
 * `durationSeconds` es la **duración medida**, no una constante: una plancha de
 * 47 s tiene que guardar 47. El mínimo es 1 porque `selectSetsForSave` (y el
 * CHECK de la BD) rechazan una serie que no mida nada.
 */
export function blockResultsToSets(block: HybridBlockResultSource): SetData[] {
  const blockIndex = block.config.blockIndex ?? 0;
  return block.results
    .filter((result) => result.phase === 'work')
    .map((result) => ({
      reps: '',
      weight: '',
      durationSeconds: String(Math.max(1, Math.round(result.elapsedMs / 1000))),
      setType: 'normal' as const,
      completed: true,
      autofilled: false,
      blockType: block.config.type,
      blockIndex,
      roundIndex: result.round,
      targetDurationSeconds: result.targetDurationSeconds ?? undefined,
      targetDistanceMeters: result.targetDistanceMeters ?? undefined,
      restAfterSeconds: result.restAfterSeconds ?? undefined,
      stationOrder: result.stationIndex != null ? result.stationIndex + 1 : undefined,
    }));
}
