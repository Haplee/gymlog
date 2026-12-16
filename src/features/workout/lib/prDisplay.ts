/**
 * Cómo se pinta un récord personal en Entrenar.
 *
 * `fetchPersonalRecords` solo selecciona el esquema nuevo
 * (`record_type`, `value_num`), que **no guarda reps**: por eso la pantalla
 * pintaba «105.0 kg × 0» al asumir que siempre había reps. Y la etiqueta de las
 * bandas caía a `maxr · …` porque `rep_band` tampoco existe en ese esquema.
 *
 * La regla es no inventar: si no hay reps reales, no se pinta el «× reps»; el
 * peso se muestra solo. El esquema legacy (`weight/reps/one_rm/rep_band`) se
 * mantiene tal cual para no perder etiquetas que sí tienen datos.
 */
import type { PersonalRecord } from '@shared/lib/types';

/** Peso del PR en kg (esquema nuevo: `value_num`; legacy: `weight`). */
export function getPRDisplayWeight(pr: PersonalRecord): number {
  // Esquema nuevo: value_num es el peso para max_weight.
  if (pr.record_type === 'max_weight' && pr.value_num != null) return pr.value_num;
  // Esquema legacy.
  return pr.weight ?? 0;
}

/**
 * Reps reales del PR, o `null` si el esquema no las trae.
 *
 * Devolver `null` (y no 0) es lo que evita el «× 0»: el render decide si pinta
 * el multiplicador. Un 0 guardado tampoco es una rep válida, así que cae a
 * `null` igual.
 */
export function getPRDisplayReps(pr: PersonalRecord): number | null {
  if (pr.reps != null && pr.reps > 0) return pr.reps;
  return null;
}

/** Etiqueta de la banda legacy: 15 o más se agrupa como «15+». */
function bandLabel(band: number): string {
  return band >= 15 ? '15+' : String(band);
}

export interface PRDisplayLabelOptions {
  /** Convierte kg a la unidad del usuario. */
  convertWeight: (kg: number) => number;
  weightUnit: string;
}

/**
 * Etiqueta compacta de un PR («8r · 100.0 kg», «× 5 · 105.0 kg» o «105.0 kg»).
 *
 * No usa `rep_band` para el esquema nuevo (no existe) ni pinta `maxr`: si no
 * hay banda ni reps, el peso solo es la información honesta que hay.
 */
export function getPRDisplayLabel(pr: PersonalRecord, options: PRDisplayLabelOptions): string {
  const weight = `${options.convertWeight(getPRDisplayWeight(pr)).toFixed(1)} ${options.weightUnit}`;

  if (pr.rep_band != null && pr.rep_band > 0) {
    return `${bandLabel(pr.rep_band)}r · ${weight}`;
  }

  const reps = getPRDisplayReps(pr);
  if (reps != null) return `× ${reps} · ${weight}`;

  return weight;
}
