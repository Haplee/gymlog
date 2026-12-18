// Normalización de las series justo antes de mandarlas al RPC.
//
// El servidor calcula la huella de idempotencia casteando cada campo numérico
// del JSON (`(s->>'rpe')::numeric`). Un campo **presente pero vacío** (`''`) no
// es un número: Postgres aborta la llamada entera con «invalid input syntax for
// type numeric» y el guardado falla sin escribir nada. La app manda `rpe: ''`
// en todas las series, así que ese `''` tumbaba **todos** los guardados.
//
// La RPC trata la clave ausente como «sin dato» (NULL), que es lo que de verdad
// significa una serie sin RPE. Aquí se quita la clave en vez de mandar `''`.
//
// Además de limpiar, esta capa es la última barrera antes de la red para los
// campos de los bloques híbridos: la RPC es atómica y un solo `block_type`
// desconocido, un `block_index` decimal o un `exercise_id` que no sea UUID
// aborta el guardado entero. Se normaliza, se valida y se descarta lo inválido.

import { devError } from './devtools';

/** Lo que Postgres acepta como número; el resto se descarta como si no viniera. */
const NUMERO = /^-?\d+(\.\d+)?$/;

/** Entero no negativo en texto. */
const ENTERO = /^\d+$/;

/** UUID v1–v5 en cualquier caja (los ids del catálogo son v4). */
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

/**
 * Campos numéricos OPCIONALES que la RPC castea y no deben ir como string vacío.
 *
 * La lista es también la documentación de qué claves puede tocar esta capa; el
 * resto (campos requeridos, notas, tipos) viaja tal cual.
 */
export const NUMERIC_FIELDS = [
  'rpe',
  'rir',
  'duration_seconds',
  // Bloques híbridos (Fase 1)
  'rpe_smallint',
  'block_index',
  'round_index',
  'target_duration_seconds',
  'target_distance_meters',
  'rest_after_seconds',
  'station_order',
] as const;

const BLOCK_TYPES = ['strength', 'amrap', 'circuit', 'interval_run', 'timed_test'] as const;
type BlockTypeValue = (typeof BLOCK_TYPES)[number];

/** Alias aceptados en datos antiguos o importados. El canónico siempre gana. */
const ALIASES = [
  { alias: 'round_number', canonical: 'round_index' },
  { alias: 'station_index', canonical: 'station_order' },
  { alias: 'measured_duration_seconds', canonical: 'duration_seconds' },
] as const;

/** Metadatos que solo tienen sentido si `block_type` es válido. */
const HYBRID_METADATA_FIELDS = [
  'block_index',
  'round_index',
  'target_duration_seconds',
  'target_distance_meters',
  'rest_after_seconds',
  'station_order',
  'rpe_smallint',
] as const;

/** Enteros ≥ 0. `0` es un valor («primera ronda», «sin descanso»), no un vacío. */
const NON_NEGATIVE_INT_FIELDS = [
  'block_index',
  'round_index',
  'station_order',
  'rest_after_seconds',
] as const;

/** Objetivos: solo tienen sentido a partir de 1. */
const POSITIVE_INT_FIELDS = ['target_duration_seconds', 'target_distance_meters'] as const;

/** Legacy ya soportado: el rango lo filtra la RPC, aquí solo el formato. */
const LEGACY_NUMERIC_FIELDS = ['rpe', 'rir', 'duration_seconds'] as const;

/** reps: debe ser entero positivo (>0) o null/ausente. Un 0 se trata como «no medido en reps». */
function validateReps(value: unknown): boolean {
  if (value === null || value === undefined) return true; // null/ausente = serie por tiempo
  if (typeof value === 'number') return Number.isInteger(value) && value > 0;
  if (typeof value === 'string') {
    const text = value.trim();
    if (text === '') return true; // string vacío = ausente
    if (!ENTERO.test(text)) return false;
    return Number(text) > 0;
  }
  return false;
}

function isNumericLike(value: unknown): boolean {
  if (typeof value === 'number') return Number.isFinite(value);
  if (typeof value === 'string') {
    const text = value.trim();
    return text !== '' && NUMERO.test(text);
  }
  return false;
}

function isIntInRange(value: unknown, min: number, max = Number.MAX_SAFE_INTEGER): boolean {
  if (typeof value === 'number') {
    return Number.isInteger(value) && value >= min && value <= max;
  }
  if (typeof value === 'string') {
    const text = value.trim();
    if (!ENTERO.test(text)) return false;
    const parsed = Number(text);
    return parsed >= min && parsed <= max;
  }
  return false;
}

/** Un valor ausente o vacío no debe pisar el alias. Un `0` sí cuenta. */
function isMissing(value: unknown): boolean {
  return (
    value === undefined || value === null || (typeof value === 'string' && value.trim() === '')
  );
}

/** UUID válido para la RPC; expuesto para validar antes de encolar. */
export function isUuid(value: unknown): value is string {
  return typeof value === 'string' && UUID.test(value.trim());
}

function isBlockType(value: string): value is BlockTypeValue {
  return (BLOCK_TYPES as readonly string[]).includes(value);
}

/**
 * Normaliza UNA serie para el RPC. Pura, sin mutación.
 *
 * Devuelve el mismo objeto si no hay nada que cambiar, para conservar la
 * identidad en los arrays que no traen datos sucios.
 *
 * Orden deliberado:
 * 1. Alias → canónico (el canónico nunca se sobrescribe).
 * 2. `rpe_smallint` válido sin `rpe` → se espeja en `rpe` para que la RPC lo
 *    persista (hoy `rpe_smallint` se deriva de `rpe` en el servidor).
 * 3. `block_type` y `exercise_id`.
 * 4. Limpieza numérica, conservando `0` donde es un valor válido.
 */
export function transformSetForRpc<T extends object>(set: T): T {
  let result: T = set;

  const read = () => result as unknown as Record<string, unknown>;
  const ensureCopy = (): Record<string, unknown> => {
    if (result === set) result = { ...set } as T;
    return read();
  };
  const has = (field: string) => field in read();
  const get = (field: string) => read()[field];

  // 1. Alias → canónico. Si el canónico trae un valor (incluido 0), gana y el
  // alias se elimina; si falta o está vacío, se promociona el alias.
  for (const { alias, canonical } of ALIASES) {
    if (!has(alias)) continue;
    const aliasValue = get(alias);
    if (isMissing(get(canonical)) && !isMissing(aliasValue)) {
      ensureCopy()[canonical] = aliasValue;
    }
    ensureCopy();
    delete read()[alias];
  }

  // 2. `rpe_smallint` válido y sin RPE utilizable → espejo en `rpe`.
  const rpeSmallint = get('rpe_smallint');
  if (isIntInRange(rpeSmallint, 5, 10) && !isNumericLike(get('rpe'))) {
    ensureCopy().rpe = String(rpeSmallint);
  }

  // 3a. `block_type`: minúsculas y allowlist. Un valor inválido se elimina —
  // nunca se degrada en silencio a `strength` — junto con los metadatos que
  // dejarían de tener sentido.
  if (has('block_type')) {
    const raw = get('block_type');
    const normalized = typeof raw === 'string' ? raw.trim().toLowerCase() : '';
    if (isBlockType(normalized)) {
      if (raw !== normalized) ensureCopy().block_type = normalized;
    } else {
      const copy = ensureCopy();
      delete copy.block_type;
      for (const field of HYBRID_METADATA_FIELDS) {
        if (field in copy) delete copy[field];
      }
    }
  }

  // 3b. `exercise_id`: la RPC hace `::UUID` sin guarda. Solo viaja un UUID.
  if (has('exercise_id')) {
    const raw = get('exercise_id');
    if (isUuid(raw)) {
      if (raw !== raw.trim()) ensureCopy().exercise_id = raw.trim();
    } else {
      ensureCopy();
      delete read().exercise_id;
      devError('[rpcSets] exercise_id inválido descartado', { exerciseId: raw });
    }
  }

  // 4. Limpieza numérica. Los números válidos se conservan tal cual (incluido
  // `0`); null, NaN, vacíos, decimales fuera de rango y strings no numéricos se
  // eliminan.
  const applyRule = (field: string, valid: (value: unknown) => boolean) => {
    if (!has(field)) return;
    if (valid(get(field))) return;
    ensureCopy();
    delete read()[field];
  };

  for (const field of NON_NEGATIVE_INT_FIELDS) applyRule(field, (v) => isIntInRange(v, 0));
  for (const field of POSITIVE_INT_FIELDS) applyRule(field, (v) => isIntInRange(v, 1));
  applyRule('rpe_smallint', (v) => isIntInRange(v, 5, 10));
  for (const field of LEGACY_NUMERIC_FIELDS) applyRule(field, isNumericLike);

  // reps: solo entero positivo (>0) o null/ausente. 0 o negativo → se elimina la clave
  // (la RPC lo interpretará como NULL = serie por tiempo).
  applyRule('reps', validateReps);

  return result;
}

/**
 * Normaliza un array de series.
 *
 * Devuelve el mismo array si ningún elemento cambió y conserva la referencia de
 * los elementos limpios, para no crear objetos de más en cada guardado.
 */
export function transformSetsForRpc<T extends object>(sets: T[]): T[] {
  let changed = false;

  const transformed = sets.map((set) => {
    const next = transformSetForRpc(set);
    if (next !== set) changed = true;
    return next;
  });

  return changed ? transformed : sets;
}

/**
 * Alias histórico de `transformSetsForRpc`.
 *
 * Los dos caminos de guardado (online y flush de la cola) pasan por aquí, así
 * que ambos aplican exactamente la misma transformación.
 */
export function toRpcSets<T extends object>(sets: T[]): T[] {
  return transformSetsForRpc(sets);
}
