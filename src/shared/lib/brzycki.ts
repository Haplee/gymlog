/**
 * Repeticiones por encima de las cuales una estimación de 1RM deja de decir algo
 * sobre la fuerza máxima y pasa a hablar de resistencia.
 *
 * Las fórmulas submáximas (Brzycki, Epley, Lombardi) coinciden bastante a pocas
 * repeticiones y divergen en dos dígitos según suben. Una serie de 20 no permite
 * afirmar cuánto levantas a una: el número sale, pero es humo.
 *
 * **Es un umbral de presentación, no de cálculo.** `calcular1RM` sigue
 * respondiendo por encima del límite a propósito: la detección de estancamiento
 * y la de récords comparan series entre sí, y ahí lo que importa es que la
 * métrica sea consistente, no que sea un 1RM creíble. Quien pinta el número al
 * usuario es quien debe avisar.
 */
export const REPS_MAX_FIABLE_1RM = 12;

/** ¿La estimación de 1RM a partir de estas repeticiones es defendible? */
export function es1RMFiable(reps: number): boolean {
  return Number.isFinite(reps) && reps >= 1 && reps <= REPS_MAX_FIABLE_1RM;
}

/**
 * Calcula el 1RM (una repetición máxima) usando la fórmula de Epley.
 * Epley: weight * (1 + reps / 30) — estable para cualquier rango de reps,
 * no tiene singularidad como Brzycki (denominador → 0 en reps ≥ 37).
 *
 * Para rangos bajos (reps ≤ 12) los resultados son muy cercanos a Brzycki.
 * Para saber si el resultado es presentable al usuario, ver `es1RMFiable`.
 */
export function calcular1RM(weight: number, reps: number): number {
  if (!Number.isFinite(weight) || !Number.isFinite(reps)) return 0;
  if (weight <= 0 || reps <= 0) return 0;
  const r = Math.max(1, Math.floor(reps));
  if (r === 1) return weight;
  // Epley formula: weight * (1 + reps / 30)
  return Math.round(weight * (1 + r / 30) * 10) / 10; // 1 decimal
}
