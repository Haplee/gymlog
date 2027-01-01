import { REPS_MAX_FIABLE_1RM } from '@shared/lib/brzycki';

/**
 * Repeticiones aproximadas que caben con un peso dado, a partir de un 1RM de
 * referencia (Epley invertido: 1RM = peso × (1 + reps / 30)).
 *
 * Es una orientación antes de la serie, no una predicción: sin una referencia
 * fiable o fuera del rango submáximo donde Epley dice algo, se dice claramente
 * en vez de inventar un número.
 */
export type RepEstimate =
  { status: 'ok'; reps: number } | { status: 'insufficient_data' } | { status: 'out_of_range' };

export function estimateRepsForWeight(
  weightKg: number,
  reference1RM: number | null | undefined,
): RepEstimate {
  if (
    !Number.isFinite(weightKg) ||
    weightKg <= 0 ||
    reference1RM == null ||
    !Number.isFinite(reference1RM) ||
    reference1RM <= 0
  ) {
    return { status: 'insufficient_data' };
  }

  const reps = Math.round(30 * (reference1RM / weightKg - 1));
  if (reps < 1 || reps > REPS_MAX_FIABLE_1RM) return { status: 'out_of_range' };
  return { status: 'ok', reps };
}
