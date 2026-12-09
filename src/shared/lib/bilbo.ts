/**
 * Método Bilbo - Lógica pura de progresión por ciclos
 *
 * Principios:
 * - Calentamiento/aproximación ligera sin fatiga
 * - Serie Bilbo: explosiva a máxima velocidad, carga ~40-50% 1RM inicial,
 *   altas reps, corte antes del fallo agónico / pérdida clara de velocidad
 * - Trabajo accesorio posterior (8-15 reps, hipertrofia/control)
 * - Progresión: si >15 reps explosivas → +incremento; si ≤15 → fin de ciclo
 *
 * Todo puro: sin React, sin Supabase, testeable unitariamente.
 */

import type { BilboCycleInit, BilboProposal, BilboRecord } from './types';

/** Configuración por defecto del método */
export const BILBO_DEFAULTS = {
  /** % del 1RM para carga inicial (45-50%) */
  INITIAL_PERCENTAGE: 0.475,
  /** Umbral de reps para avanzar de peso */
  ADVANCE_THRESHOLD_REPS: 15,
  /** Incrementos permitidos (kg) */
  ALLOWED_INCREMENTS: [1.25, 2.0, 2.5] as const,
  /** Incremento por defecto */
  DEFAULT_INCREMENT: 2.5,
  /** Peso mínimo sugerido */
  MIN_START_WEIGHT: 1.25,
} as const;

/** Redondea al incremento más cercano (hacia arriba para peso inicial) */
export function roundToIncrement(weight: number, increment: number): number {
  if (increment <= 0) return weight;
  // Usar precisión decimal para evitar errores de punto flotante
  const factor = 1 / increment;
  return Math.round(weight * factor) / factor;
}

/** Calcula el peso inicial sugerido a partir del 1RM conocido */
export function calculateInitialWeight(
  known1RM: number,
  increment: number = BILBO_DEFAULTS.DEFAULT_INCREMENT,
  percentage: number = BILBO_DEFAULTS.INITIAL_PERCENTAGE,
): number {
  if (known1RM <= 0) return BILBO_DEFAULTS.MIN_START_WEIGHT;

  const raw = known1RM * percentage;
  const rounded = roundToIncrement(raw, increment);
  return Math.max(rounded, BILBO_DEFAULTS.MIN_START_WEIGHT);
}

/** Estima 1RM usando fórmula de Epley: weight * (1 + reps/30) */
export function estimate1RM(weight: number, reps: number): number {
  if (reps <= 0) return weight;
  if (reps === 1) return weight;
  return Math.round(weight * (1 + reps / 30) * 10) / 10; // 1 decimal
}

/** Detecta si es un récord Bilbo (mejores reps a ese peso O mejor 1RM estimado) */
export function isBilboRecord(
  newWeight: number,
  newReps: number,
  newEstimated1RM: number,
  history: BilboRecord[],
): { isRecord: boolean; reason: 'reps' | '1rm' | 'both' | 'none' } {
  if (history.length === 0) return { isRecord: true, reason: 'both' };

  const sameWeightRecords = history.filter((r) => r.weight === newWeight);
  const maxRepsAtWeight =
    sameWeightRecords.length > 0 ? Math.max(...sameWeightRecords.map((r) => r.reps)) : 0;

  const max1RM = history.length > 0 ? Math.max(...history.map((r) => r.estimated_1rm)) : 0;

  const beatReps = newReps > maxRepsAtWeight;
  const beat1RM = newEstimated1RM > max1RM;

  if (beatReps && beat1RM) return { isRecord: true, reason: 'both' };
  if (beatReps) return { isRecord: true, reason: 'reps' };
  if (beat1RM) return { isRecord: true, reason: '1rm' };
  return { isRecord: false, reason: 'none' };
}

/** Determina si el ciclo debe avanzar o finalizar según las reps de la Serie Bilbo */
export function evaluateCycleProgression(
  currentCycle: BilboCycleInit,
  lastBilboReps: number,
  _lastBilboWeight: number,
): BilboProposal {
  const { increment_kg, current_weight, cycle_reps_max } = currentCycle;

  // Umbral: >15 reps explosivas sin fallo agónico = avanzar
  if (lastBilboReps > BILBO_DEFAULTS.ADVANCE_THRESHOLD_REPS) {
    const nextWeight = current_weight + increment_kg;
    return {
      next_weight: nextWeight,
      should_advance: true,
      cycle_finished: false,
      message: `Avance: ${current_weight} kg → ${nextWeight} kg (+${increment_kg} kg). Reps: ${lastBilboReps}`,
    };
  }

  // Fin de ciclo: ≤15 reps o estancamiento (no supera máx anterior)
  const isStagnant = lastBilboReps <= cycle_reps_max && cycle_reps_max > 0;
  const reason = isStagnant
    ? `Estancamiento (reps: ${lastBilboReps} ≤ máx ciclo: ${cycle_reps_max})`
    : `Reps ≤ ${BILBO_DEFAULTS.ADVANCE_THRESHOLD_REPS} (${lastBilboReps})`;

  return {
    next_weight: 0,
    should_advance: false,
    cycle_finished: true,
    message: `Ciclo completado (${reason}). Inicie nuevo ciclo recalculando desde 1RM.`,
  };
}

/** Genera el estado inicial de un ciclo (para UI) */
export function createInitialCycleState(
  known1RM: number | null,
  increment: number = BILBO_DEFAULTS.DEFAULT_INCREMENT,
): BilboCycleInit {
  const suggestedStartWeight =
    known1RM && known1RM > 0
      ? calculateInitialWeight(known1RM, increment)
      : BILBO_DEFAULTS.MIN_START_WEIGHT * 8; // ~10 kg fallback conservador

  return {
    current_weight: suggestedStartWeight,
    increment_kg: increment,
    cycle_reps_max: 0,
    records_history: [],
    suggested_start_weight: suggestedStartWeight,
    is_new_cycle: true,
    status: 'active' as const,
  };
}

/** Valida que el incremento esté en la lista permitida */
export function validateIncrement(
  increment: number,
): increment is (typeof BILBO_DEFAULTS.ALLOWED_INCREMENTS)[number] {
  return (BILBO_DEFAULTS.ALLOWED_INCREMENTS as readonly number[]).includes(increment);
}

/** Obtiene el siguiente incremento sugerido (para UI selector) */
export function getNextIncrement(
  current: number,
): (typeof BILBO_DEFAULTS.ALLOWED_INCREMENTS)[number] {
  const idx = (BILBO_DEFAULTS.ALLOWED_INCREMENTS as readonly number[]).indexOf(current);
  if (idx >= 0 && idx < BILBO_DEFAULTS.ALLOWED_INCREMENTS.length - 1) {
    return BILBO_DEFAULTS.ALLOWED_INCREMENTS[idx + 1];
  }
  return BILBO_DEFAULTS.DEFAULT_INCREMENT;
}

/** Formatea mensaje de guía rápida para UI */
export function getBilboGuide(): string[] {
  return [
    '1. Calentamiento: 2-3 series ligeras progresivas (sin fatiga)',
    '2. Serie Bilbo: carga ~45-50% 1RM, máxima velocidad, corta antes del fallo',
    '3. Objetivo: >15 reps explosivas manteniendo velocidad',
    '4. Si >15 reps → próximo entreno +2.5 kg (o tu incremento)',
    '5. Si ≤15 reps → ciclo terminado, recalcula desde 1RM actual',
    '6. Accesorios: 3-4 series 8-15 reps controladas tras la Serie Bilbo',
  ];
}
