/**
 * Grupo muscular canónico de un valor de `exercises.muscle_group`.
 *
 * La BD guarda siempre el literal español del catálogo (lo escribe el trigger
 * `autoclassify_muscle_group`), pero los datos importados y algunos registros
 * antiguos llegan con valores compuestos o con detalle pegado dentro del mismo
 * campo: «Espalda / Potencia tracción», «Espalda (Dorsal / Romboides)»,
 * «Pierna / Cuádriceps»… Pintados tal cual se convertían en cabeceras y chips
 * que parecían categorías nuevas («Espalda / Potencia tracción» como si fuera
 * un grupo distinto de «Espalda»).
 *
 * Esta función defiende la UI sin tocar el dato: normaliza el texto y lo
 * reduce al grupo de `MUSCLE_GROUPS` que le corresponde. Es **conservadora a
 * propósito**: ante un valor ambiguo o desconocido devuelve el grupo neutro
 * `Otro` en vez de inventar una categoría específica. El valor original sigue
 * en la fila y se conserva para editar el ejercicio.
 */
import { DEFAULT_MUSCLE_GROUP, MUSCLE_GROUPS } from '@shared/constants/muscleGroups';

/** Minúsculas, sin diacríticos y con los espacios colapsados. */
function normalize(raw: string): string {
  return raw
    .toLowerCase()
    .trim()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/\s+/g, ' ');
}

/**
 * Alias conocidos, en orden de prioridad.
 *
 * Cada entrada es `[término, grupo]`. El orden importa: los términos más
 * específicos van antes que los genéricos, y el primer acierto gana. Por eso
 * «Espalda / Potencia tracción» acaba en Espalda y «Glúteo / Isquios» en
 * Glúteo, no al revés.
 */
const ALIASES: ReadonlyArray<readonly [string, string]> = [
  // Espalda y sus sinónimos anatómicos / de movimiento frecuentes.
  ['espalda', 'Espalda'],
  ['dorsal', 'Espalda'],
  ['dorsales', 'Espalda'],
  ['romboides', 'Espalda'],
  ['lats', 'Espalda'],
  ['lat', 'Espalda'],
  ['trapecio', 'Espalda'],
  ['trapecios', 'Espalda'],
  ['remo', 'Espalda'],
  ['dominada', 'Espalda'],
  ['dominadas', 'Espalda'],
  ['jalon', 'Espalda'],

  // Glúteo antes que pierna: «Glúteo / Isquios» debe quedarse en Glúteo.
  ['gluteo', 'Glúteo'],
  ['gluteos', 'Glúteo'],

  // Pierna y sus porciones.
  ['pierna', 'Pierna'],
  ['piernas', 'Pierna'],
  ['cuadriceps', 'Pierna'],
  ['cuadricep', 'Pierna'],
  ['isquio', 'Pierna'],
  ['isquios', 'Pierna'],
  ['isquiotibiales', 'Pierna'],
  ['femoral', 'Pierna'],
  ['femoralis', 'Pierna'],
  ['aductor', 'Pierna'],
  ['aductores', 'Pierna'],
  ['gemelo', 'Pierna'],
  ['gemelos', 'Pierna'],
  ['pantorrilla', 'Pierna'],
  ['pantorrillas', 'Pierna'],
  ['pliometria', 'Pierna'],

  // Pecho.
  ['pecho', 'Pecho'],
  ['pectoral', 'Pecho'],
  ['pectorales', 'Pecho'],
  ['press banca', 'Pecho'],
  ['banca', 'Pecho'],

  // Hombro.
  ['hombro', 'Hombro'],
  ['hombros', 'Hombro'],
  ['deltoide', 'Hombro'],
  ['deltoides', 'Hombro'],

  // Brazo.
  ['biceps', 'Bíceps'],
  ['bicep', 'Bíceps'],
  ['triceps', 'Tríceps'],
  ['tricep', 'Tríceps'],
  ['antebrazo', 'Antebrazo'],
  ['antebrazos', 'Antebrazo'],
  // «Brazos» es un grupo del catálogo por sí mismo (lo usan el importador y el
  // CHECK de la tabla), no un alias de Bíceps: se conserva tal cual.
  ['brazos', 'Brazos'],
  ['brazo', 'Brazos'],

  // Core.
  ['core', 'Core'],
  ['abdomen', 'Core'],
  ['abdominal', 'Core'],
  ['abdominales', 'Core'],
  ['oblicuo', 'Core'],
  ['oblicuos', 'Core'],

  // Cardio.
  ['cardio', 'Cardio'],
  ['hiit', 'Cardio'],
];

/** `true` si `alias` aparece al principio de `text` como palabra completa. */
function startsWithTerm(text: string, term: string): boolean {
  if (!text.startsWith(term)) return false;
  const next = text.charAt(term.length);
  return next === '' || !/[a-z0-9]/.test(next);
}

/** `true` si `alias` aparece en cualquier posición como palabra completa. */
function containsTerm(text: string, term: string): boolean {
  let from = 0;
  while (from <= text.length - term.length) {
    const index = text.indexOf(term, from);
    if (index === -1) return false;
    const before = index === 0 ? '' : text.charAt(index - 1);
    const after = text.charAt(index + term.length);
    const beforeOk = before === '' || !/[a-z0-9]/.test(before);
    const afterOk = after === '' || !/[a-z0-9]/.test(after);
    if (beforeOk && afterOk) return true;
    from = index + 1;
  }
  return false;
}

/** Grupo canónico (uno de `MUSCLE_GROUPS`) al que pertenece `raw`. */
export function canonicalMuscleGroup(raw: string | null | undefined): string {
  if (!raw) return DEFAULT_MUSCLE_GROUP;

  const text = normalize(raw);
  if (!text) return DEFAULT_MUSCLE_GROUP;

  // 1) Ya es un grupo del catálogo (comparado sin acentos ni mayúsculas).
  for (const group of MUSCLE_GROUPS) {
    if (normalize(group) === text) return group;
  }

  // 2) El valor empieza por un grupo o alias conocido: manda el prefijo.
  for (const [term, group] of ALIASES) {
    if (startsWithTerm(text, term)) return group;
  }

  for (const group of MUSCLE_GROUPS) {
    if (startsWithTerm(text, normalize(group))) return group;
  }

  // 3) El valor contiene un alias en cualquier posición (compuestos cuyo
  //    primer término no es el grupo: «Torso / Pecho»).
  for (const [term, group] of ALIASES) {
    if (containsTerm(text, term)) return group;
  }

  // 4) Sin coincidencia clara: grupo neutro, sin inventar categoría.
  return DEFAULT_MUSCLE_GROUP;
}
