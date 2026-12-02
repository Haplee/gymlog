/**
 * Filtro de ejercicios por texto.
 *
 * Lo usan dos pantallas con criterios parecidos y hasta ahora distintos:
 * el desplegable del selector y la hoja de búsqueda de la cabecera. El filtro
 * mira siempre los mismos campos —nombre, alias, grupo muscular y detalle— para
 * que buscar «pecho» encuentre tanto «Press banca» como un ejercicio de
 * «Tríceps».
 */

export interface ExerciseSearchable {
  name: string;
  /** Alias de búsqueda, si el ejercicio los tiene. */
  aliases?: readonly string[] | null;
  muscle_group?: string | null;
  muscle_detail?: string | null;
}

/**
 * Normaliza texto para comparar: minúsculas, sin diacríticos y sin espacios
 * repetidos. «Press  banca» y «press banca» tienen que ser la misma búsqueda.
 */
export function normalizeSearchText(text: string): string {
  return text
    .toLowerCase()
    .trim()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/\s+/g, ' ');
}

/** Campos por los que se puede encontrar un ejercicio: nombre, alias, grupo y detalle. */
export function exerciseSearchFields(exercise: ExerciseSearchable): string[] {
  return [
    exercise.name,
    ...(exercise.aliases ?? []),
    exercise.muscle_group ?? '',
    exercise.muscle_detail ?? '',
  ].filter((field) => field.length > 0);
}

/**
 * ¿El ejercicio aparece con este texto?
 *
 * Una consulta vacía devuelve `true`: sin texto no se filtra nada.
 */
export function exerciseMatchesQuery(exercise: ExerciseSearchable, query: string): boolean {
  const normalizedQuery = normalizeSearchText(query);
  if (!normalizedQuery) return true;

  return exerciseSearchFields(exercise).some((field) =>
    normalizeSearchText(field).includes(normalizedQuery),
  );
}

/** Filtra una lista de ejercicios por texto. */
export function filterExercisesByQuery<T extends ExerciseSearchable>(
  exercises: readonly T[],
  query: string,
): T[] {
  if (!query.trim()) return [...exercises];
  return exercises.filter((exercise) => exerciseMatchesQuery(exercise, query));
}

/** Peso de cada campo: el nombre manda sobre el grupo y el detalle. */
const FIELD_WEIGHTS = {
  name: 1.5,
  alias: 1.2,
  muscle_group: 1,
  muscle_detail: 0.8,
} as const;

/**
 * Puntúa cómo de buena es una coincidencia: más alto, mejor.
 *
 * El nombre pesa más que el grupo muscular: escribir «banca» tiene que poner
 * «Press banca» por delante de cualquier ejercicio de «Pecho».
 */
export function scoreExerciseMatch(exercise: ExerciseSearchable, query: string): number {
  const normalizedQuery = normalizeSearchText(query);
  if (!normalizedQuery) return 1;

  const fields: { text: string; weight: number }[] = [
    { text: exercise.name, weight: FIELD_WEIGHTS.name },
    ...(exercise.aliases ?? []).map((alias) => ({ text: alias, weight: FIELD_WEIGHTS.alias })),
    { text: exercise.muscle_group ?? '', weight: FIELD_WEIGHTS.muscle_group },
    { text: exercise.muscle_detail ?? '', weight: FIELD_WEIGHTS.muscle_detail },
  ];

  let best = 0;
  for (const { text, weight } of fields) {
    const normalizedField = normalizeSearchText(text);
    if (!normalizedField) continue;

    let quality = 0;
    if (normalizedField === normalizedQuery) quality = 4;
    else if (normalizedField.startsWith(normalizedQuery)) quality = 3;
    else if (normalizedField.includes(normalizedQuery)) quality = 2;
    else if (isSubsequence(normalizedQuery, normalizedField)) quality = 1;

    if (quality === 0) continue;
    const score = quality * weight;
    if (score > best) best = score;
  }
  return best;
}

/** ¿Están las letras de `query` en orden dentro de `text`? (coincidencia difusa) */
function isSubsequence(query: string, text: string): boolean {
  let queryIndex = 0;
  for (let i = 0; i < text.length && queryIndex < query.length; i++) {
    if (text[i] === query[queryIndex]) queryIndex++;
  }
  return queryIndex === query.length;
}
