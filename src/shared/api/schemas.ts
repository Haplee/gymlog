// Validación en runtime de lo que devuelve la BD.
//
// Hasta ahora la respuesta de `get_workouts_with_sets` entraba en la app con
// `as unknown as WorkoutWithSets`: la doble aserción que apaga por completo el
// chequeo de tipos. Si la RPC cambiaba de forma, el fallo no aparecía aquí sino
// tres pantallas más allá, como un `undefined` en mitad de un gráfico.
//
// Criterio de diseño: **validar no puede hacer desaparecer datos que hoy
// funcionan**. Por eso los esquemas son permisivos con lo que la BD deja nulo
// y usan `passthrough`, para que añadir una columna no invalide la fila. Solo
// se descarta lo que la app no podría pintar de ninguna manera (una serie sin
// reps o sin peso), y se avisa por consola de cuántas se cayeron.

import { z } from 'zod';
import { devWarn } from '@shared/lib/devtools';
import type { WorkoutWithSets, WorkoutSetWithDetails } from '@shared/lib/types';

/**
 * Serie tal y como la sirve la RPC.
 *
 * `exercise` es nullish a propósito: el join con `exercises` es LEFT, así que
 * un ejercicio borrado deja la serie sin nombre. Eso no es corrupción, es un
 * caso real que la app ya sabe pintar como «Desconocido».
 */
export const RemoteWorkoutSetSchema = z
  .object({
    id: z.string(),
    /**
     * `null` en las series por tiempo: una plancha no tiene repeticiones.
     *
     * Esto tiene que aceptar el nulo **antes** de que la migración lo permita en
     * la BD. Con `z.number()` a secas, la primera serie por tiempo que llegase
     * no fallaría de forma visible: la serie entera se descartaría al validar y
     * el usuario vería su plancha desaparecer del historial sin un solo error.
     */
    reps: z.number().nullish(),
    /** Segundos de la serie por tiempo. `null` en las de repeticiones. */
    duration_seconds: z.number().nullish(),
    weight: z.number(),
    set_num: z.number().nullish(),
    exercise_id: z.string().nullish(),
    workout_id: z.string().nullish(),
    created_at: z.string().nullish(),
    notes: z.string().nullish(),
    is_warmup: z.boolean().nullish(),
    rpe: z.number().nullish(),
    rir: z.number().nullish(),
    exercise: z
      .object({
        name: z.string().nullish(),
        muscle_group: z.string().nullish(),
        load_type: z.string().nullish(),
      })
      .nullish(),
    workout: z.object({ started_at: z.string().nullish() }).nullish(),
  })
  .passthrough();

/**
 * Un campo que la BD declara `T | null`. Se acepta que falte en el payload y se
 * normaliza a `null`, que es lo que promete el tipo generado por `gen:types`.
 */
const nullable = <T extends z.ZodTypeAny>(inner: T) =>
  inner.nullish().transform((v: z.infer<T> | null | undefined) => v ?? null);

/**
 * Entreno tal y como lo sirve la RPC: fila de `workouts` (via `to_jsonb`) con
 * los `sets` anidados.
 *
 * Se enumeran todas las columnas a propósito, aunque sea más verboso: es lo que
 * permite que el objeto validado satisfaga `WorkoutWithSets` de verdad, sin
 * aserción de por medio. `passthrough` deja pasar columnas nuevas sin invalidar
 * la fila, así que añadir una a la tabla no rompe nada aquí.
 */
export const RemoteWorkoutSchema = z
  .object({
    id: z.string(),
    user_id: z.string(),
    started_at: nullable(z.string()),
    finished_at: nullable(z.string()),
    client_id: nullable(z.string()),
    name: nullable(z.string()),
    notes: nullable(z.string()),
    status: nullable(z.string()),
    rating: nullable(z.number()),
    duration_seconds: nullable(z.number()),
    total_volume_kg: nullable(z.number()),
    has_hybrid_blocks: z.boolean().default(false),
    session_type: z.enum(['strength', 'hybrid', 'cardio_only']).default('strength'),
    sets: z.array(z.unknown()).nullish(),
  })
  .passthrough();

/**
 * Convierte una fila validada al tipo que consume la app.
 *
 * El nombre vacío es deliberado: `WorkoutSetWithDetails` promete `name: string`
 * y la BD puede no tenerlo. Normalizarlo aquí evita mentirle al tipo, y aguas
 * abajo el nombre vacío ya cae en el «Desconocido» de siempre por ser falsy.
 */
function toSetWithDetails(raw: z.infer<typeof RemoteWorkoutSetSchema>): WorkoutSetWithDetails {
  return {
    ...raw,
    exercise: {
      name: raw.exercise?.name ?? '',
      ...(raw.exercise?.muscle_group ? { muscle_group: raw.exercise.muscle_group } : {}),
      ...(raw.exercise?.load_type ? { load_type: raw.exercise.load_type } : {}),
    },
    workout: { started_at: raw.workout?.started_at ?? null },
  } as WorkoutSetWithDetails;
}

/**
 * Fila plana de `get_workouts_with_sets` desde la migración
 * 20261210120000_bilbo_method: una fila por serie, con los datos del entreno
 * repetidos en cada una. Los nombres no son los de `workout_sets`
 * (`set_id`, `exercise_name`, `set_notes`), así que necesita su propio esquema.
 *
 * Usa `z.string()` en lugar de `z.enum()` para `set_type` y `block_type`:
 * si la BD tiene valores no contemplados (p.ej. migraciones parciales, datos
 * legacy), no queremos descartar la fila entera; se acepta cualquier string y
 * se normaliza a un valor por defecto solo si es null/undefined.
 */
const FlatWorkoutRowSchema = z
  .object({
    workout_id: z.string(),
    started_at: nullable(z.string()),
    finished_at: nullable(z.string()),
    notes: nullable(z.string()),
    rating: nullable(z.number()),
    set_id: z.string(),
    set_num: z.number(),
    reps: z.number().nullish(),
    weight: z.number(),
    duration_seconds: nullable(z.number()),
    is_warmup: nullable(z.boolean()),
    set_notes: nullable(z.string()),
    rpe: nullable(z.number()),
    rir: nullable(z.number()),
    exercise_id: z.string().nullish(),
    exercise_name: z.string().nullish(),
    muscle_group: z.string().nullish(),
    set_type: z
      .string()
      .nullish()
      .transform((v) => v ?? 'normal'),
    block_type: z
      .string()
      .nullish()
      .transform((v) => v ?? 'strength'),
    block_index: nullable(z.number()),
    round_index: nullable(z.number()),
    target_duration_seconds: nullable(z.number()),
    target_distance_meters: nullable(z.number()),
    rest_after_seconds: nullable(z.number()),
    station_order: nullable(z.number()),
    rpe_smallint: nullable(z.number()),
  })
  .passthrough();

/** Reconstruye una serie con la forma anidada que consume la app. */
function flatRowToSet(row: z.infer<typeof FlatWorkoutRowSchema>): WorkoutSetWithDetails {
  // La RPC plana no devuelve `ws.created_at`; usamos `started_at` del entreno
  // como aproximación razonable (la serie se crea durante el entreno). Esto
  // permite que el ordenamiento por `created_at` en `fetchRecentSets` y la UI
  // funcionen correctamente en lugar de tener siempre `null`.
  const createdAt = row.started_at ?? null;

  // `row.set_type` y `row.block_type` son `string` tras el parseo permisivo;
  // hacemos cast a los tipos de unión esperados por `WorkoutSetWithDetails`.
  const setType = row.set_type as WorkoutSetWithDetails['set_type'];
  const blockType = row.block_type as WorkoutSetWithDetails['block_type'];

  return {
    id: row.set_id,
    workout_id: row.workout_id,
    exercise_id: row.exercise_id ?? '',
    reps: row.reps ?? null,
    weight: row.weight,
    set_num: row.set_num,
    created_at: createdAt,
    notes: row.set_notes,
    is_warmup: row.is_warmup ?? false,
    is_pr: null,
    one_rm: null,
    rpe: row.rpe,
    rir: row.rir,
    duration_seconds: row.duration_seconds,
    set_type: setType,
    block_type: blockType,
    block_index: row.block_index ?? 0,
    round_index: row.round_index ?? 0,
    target_duration_seconds: row.target_duration_seconds,
    target_distance_meters: row.target_distance_meters,
    rest_after_seconds: row.rest_after_seconds,
    station_order: row.station_order,
    rpe_smallint: row.rpe_smallint,
    exercise: {
      name: row.exercise_name ?? '',
      ...(row.muscle_group ? { muscle_group: row.muscle_group } : {}),
    },
    workout: { started_at: row.started_at },
  };
}

/**
 * Reconstruye el entreno a partir de su primera fila plana.
 *
 * La RPC plana no devuelve `user_id`, `client_id`, `name` ni `status`: la UI no
 * los lee del resultado (solo `started_at`, `ended_at`, `sets` y metadatos del
 * entreno), así que se rellenan con los mismos valores neutros que el esquema
 * anidado acepta cuando la BD los deja nulos.
 */
function flatRowToWorkout(row: z.infer<typeof FlatWorkoutRowSchema>): WorkoutWithSets {
  const startedMs = row.started_at ? new Date(row.started_at).getTime() : Number.NaN;
  const finishedMs = row.finished_at ? new Date(row.finished_at).getTime() : Number.NaN;
  const durationSeconds =
    Number.isFinite(startedMs) && Number.isFinite(finishedMs) && finishedMs > startedMs
      ? Math.round((finishedMs - startedMs) / 1000)
      : null;

  return {
    id: row.workout_id,
    user_id: '',
    client_id: null,
    name: null,
    status: null,
    started_at: row.started_at,
    ended_at: row.finished_at,
    notes: row.notes,
    rating: row.rating,
    duration_seconds: durationSeconds,
    total_volume_kg: null,
    has_hybrid_blocks: row.block_type !== 'strength',
    session_type: row.block_type !== 'strength' ? 'hybrid' : 'strength',
    sets: [],
  };
}

const isRecord = (value: unknown): value is Record<string, unknown> =>
  typeof value === 'object' && value !== null && !Array.isArray(value);

/**
 * Valida la respuesta completa de la RPC y descarta lo inservible.
 *
 * Devuelve siempre un array: una respuesta con forma inesperada deja la
 * pantalla vacía, nunca la rompe.
 *
 * Soporta dos formatos:
 * 1. **Anidado** (deploys antiguos y fallback legacy): cada entreno ya trae su
 *    campo `sets[]`.
 * 2. **Plano** (desde 20261210120000_bilbo_method): una fila por serie con los
 *    datos del entreno repetidos. Se agrupa por `workout_id` y se reconstruye
 *    el entreno anidado antes de validar, para que las pantallas sigan
 *    recibiendo la misma forma.
 */
export function parseRemoteWorkouts(data: unknown): WorkoutWithSets[] {
  const rows = z.array(z.unknown()).safeParse(data ?? []);
  if (!rows.success) {
    devWarn('[schemas] respuesta de get_workouts_with_sets con forma inesperada');
    return [];
  }

  let droppedWorkouts = 0;
  let droppedSets = 0;
  const workouts: WorkoutWithSets[] = [];
  // El Map conserva el orden de aparición: la RPC ya devuelve los entrenos de
  // más reciente a más antiguo, y los sets del mismo entreno en orden de serie.
  const flatWorkouts = new Map<string, WorkoutWithSets>();

  for (const raw of rows.data) {
    if (!isRecord(raw)) {
      droppedWorkouts++;
      continue;
    }

    // Formato plano: el primer nivel lleva `workout_id` y no un `sets[]`. Se
    // comprueba por fila, no solo por la primera, para tolerar una respuesta
    // mixta sin perder datos.
    if ('workout_id' in raw && !('sets' in raw)) {
      const parsed = FlatWorkoutRowSchema.safeParse(raw);
      if (!parsed.success) {
        droppedSets++;
        continue;
      }
      const row = parsed.data;
      let workout = flatWorkouts.get(row.workout_id);
      if (!workout) {
        workout = flatRowToWorkout(row);
        flatWorkouts.set(row.workout_id, workout);
        workouts.push(workout);
      }
      workout.sets.push(flatRowToSet(row));
      if (row.block_type !== 'strength') {
        workout.has_hybrid_blocks = true;
        workout.session_type = 'hybrid';
      }
      continue;
    }

    const workout = RemoteWorkoutSchema.safeParse(raw);
    if (!workout.success) {
      droppedWorkouts++;
      continue;
    }

    const sets = (workout.data.sets ?? []).flatMap((rawSet): WorkoutSetWithDetails[] => {
      const parsed = RemoteWorkoutSetSchema.safeParse(rawSet);
      if (!parsed.success) {
        droppedSets++;
        return [];
      }
      return [toSetWithDetails(parsed.data)];
    });

    // Sin aserción: el esquema ya garantiza cada campo que `WorkoutWithSets`
    // exige. `ended_at` es el nombre que usa la app para `finished_at`.
    const { finished_at, ...rest } = workout.data;
    workouts.push({ ...rest, ended_at: finished_at, sets });
  }

  if (droppedWorkouts || droppedSets) {
    devWarn(
      `[schemas] descartados por no validar: ${droppedWorkouts} entrenos, ${droppedSets} series`,
    );
  }

  return workouts;
}
