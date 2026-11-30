/**
 * Recomendación de peso unificada por estado de carga (fase del mesociclo).
 *
 * Calcula un Peso Base de Referencia (W_base) limpio filtrando series de
 * aproximación, series vacías (peso ≤ 0 en ejercicios con carga externa) y
 * nombres vacíos. A partir de ahí, aplica la regla según la fase activa:
 * Superación, Mantenimiento o Descarga.
 *
 * Esto evita que la recomendación mezcle rampas de subida (series de
 * aproximación sin marcar como warmup) y proponga pesos dispares para un mismo
 * ejercicio en la misma sesión de rutina.
 */

import type { AutoRegSession, AutoRegSet } from './autoregulation';

export type TrainingPhase = 'overload' | 'maintenance' | 'deload';

export type { AutoRegSession, AutoRegSet };

export interface UnifiedRecommendationResult {
  /** Peso único estipulado para todas las series efectivas del ejercicio. */
  recommendedWeight: number;
  /** Repeticiones objetivo para las series efectivas. */
  targetReps: number;
  /** Fase activa que generó la recomendación. */
  phase: TrainingPhase;
  /** Peso base de referencia (Top Set efectivo más pesado). */
  referenceWeight: number;
  /** Clave i18n del motivo para mostrar al usuario. */
  reasonKey: string;
}

/** Redondea al escalón de discos comercial (por defecto 2.5 kg). */
const roundToPlate = (weight: number, step = 2.5): number => {
  return Math.round(weight / step) * step;
};

/**
 * Filtra series válidas para el cálculo del peso base:
 * - No calentamiento (is_warmup !== true)
 * - Peso > 0 (en ejercicios con carga externa; en peso corporal el store guarda el peso real)
 * - Nombre de ejercicio no vacío
 */
function filterValidSets(sets: AutoRegSet[]): AutoRegSet[] {
  return sets.filter(
    (s) =>
      !s.is_warmup &&
      Number.isFinite(s.weight) &&
      s.weight > 0 &&
      Number.isFinite(s.reps) &&
      s.reps > 0,
  );
}

/**
 * Obtiene la Top Set (serie efectiva más pesada) de una sesión.
 * Si hay empate de peso, gana la de más repeticiones.
 */
function getTopSet(sets: AutoRegSet[]): AutoRegSet | null {
  const valid = filterValidSets(sets);
  if (valid.length === 0) return null;
  return valid.reduce((best, s) =>
    s.weight > best.weight || (s.weight === best.weight && s.reps > best.reps) ? s : best,
  );
}

/**
 * Obtiene las sesiones utilizables (con al menos una serie válida), ordenadas
 * de más antigua a más reciente.
 */
function getUsableSessions(sessions: AutoRegSession[]): AutoRegSession[] {
  return sessions
    .filter((s) => s.sets.some((set) => !set.is_warmup && set.weight > 0 && set.reps > 0))
    .slice()
    .sort((a, b) => new Date(a.date).getTime() - new Date(b.date).getTime());
}

/**
 * Calcula la recomendación unificada para un ejercicio según la fase del mesociclo.
 *
 * @param historySets - Historial de series del ejercicio (últimas 2-3 sesiones válidas)
 * @param phase - Fase actual del mesociclo: 'overload' | 'maintenance' | 'deload'
 * @param incrementStep - Escalón de incremento en kg (por defecto 2.5)
 * @returns Recomendación unificada o null si no hay datos válidos
 */
export function getUnifiedExerciseRecommendation(
  historySets: AutoRegSession[],
  phase: TrainingPhase,
  incrementStep = 2.5,
): UnifiedRecommendationResult | null {
  const usable = getUsableSessions(historySets);
  if (usable.length === 0) return null;

  // Tomamos la Top Set de la última sesión válida como peso base de referencia
  const lastSession = usable[usable.length - 1];
  // Aplicamos autoDetectWarmup para filtrar series de aproximación no marcadas
  const cleanedSets = autoDetectWarmup(lastSession.sets);
  const topSet = getTopSet(cleanedSets);
  if (!topSet) return null;

  const baseWeight = topSet.weight;
  const baseReps = topSet.reps;
  const lastRpe =
    topSet.rpe ?? (topSet.rir !== null && topSet.rir !== undefined ? 10 - topSet.rir : 8.5);

  switch (phase) {
    case 'deload': {
      // Descarga: 70% del peso base efectivo, redondeado a discos comerciales
      const deloadWeight = roundToPlate(baseWeight * 0.7, incrementStep);
      return {
        recommendedWeight: deloadWeight,
        targetReps: baseReps,
        phase,
        referenceWeight: baseWeight,
        reasonKey: 'coach.reason.deload_unified',
      };
    }

    case 'maintenance': {
      // Mantenimiento: mismo peso base estable para todas las series efectivas
      return {
        recommendedWeight: baseWeight,
        targetReps: baseReps,
        phase,
        referenceWeight: baseWeight,
        reasonKey: 'coach.reason.maintenance_unified',
      };
    }

    case 'overload': {
      // Superación: sube carga solo si hubo margen de RPE (≤ 8.5)
      // Si RPE ≥ 9, consolida el peso buscando +1 repetición antes de subir kilos
      const canIncreaseWeight = lastRpe <= 8.5;
      return {
        recommendedWeight: canIncreaseWeight
          ? roundToPlate(baseWeight + incrementStep, incrementStep)
          : baseWeight,
        targetReps: canIncreaseWeight ? baseReps : baseReps + 1,
        phase,
        referenceWeight: baseWeight,
        reasonKey: canIncreaseWeight
          ? 'coach.reason.overload_increase'
          : 'coach.reason.overload_consolidate',
      };
    }
  }
}

/**
 * Detecta automáticamente series de aproximación no marcadas como warmup.
 * Si una serie tiene peso < 75% de la Top Set de esa sesión, se considera aproximación.
 */
export function autoDetectWarmup(sets: AutoRegSet[]): AutoRegSet[] {
  const valid = filterValidSets(sets);
  if (valid.length === 0) return sets;

  const topWeight = Math.max(...valid.map((s) => s.weight));
  const threshold = topWeight * 0.75;

  return sets.map((s) => {
    if (s.is_warmup) return s;
    if (s.weight > 0 && s.weight < threshold) {
      return { ...s, is_warmup: true };
    }
    return s;
  });
}

/**
 * Helper para obtener la fase actual desde el store de preferencias de entrenamiento
 * o desde la planificación activa de la rutina.
 * Devuelve 'maintenance' por defecto si no hay preferencia guardada.
 */
export function getCurrentTrainingPhase(
  userPreferences: { trainingPhase?: TrainingPhase } | null | undefined,
): TrainingPhase {
  return userPreferences?.trainingPhase ?? 'maintenance';
}
