import type { Database } from '@/types/database.types';

export type Tables<T extends keyof Database['public']['Tables']> =
  Database['public']['Tables'][T]['Row'];

export type Profile = Tables<'profiles'>;
export type Exercise = Tables<'exercises'>;
export type Workout = Tables<'workouts'>;
export type WorkoutSet = Tables<'workout_sets'>;
// PersonalRecord: soporta tanto esquema nuevo (record_type/value_num) como legacy (weight/reps/one_rm/rep_band)
export interface PersonalRecord {
  id: string;
  user_id: string;
  exercise_id: string;
  workout_set_id: string | null;
  achieved_at: string | null;
  // Esquema nuevo (BD actual)
  record_type?: string;
  value_num?: number;
  // Esquema legacy (migraciones del repo)
  weight?: number;
  reps?: number;
  one_rm?: number | null;
  rep_band?: number;
}
export type ExerciseNote = Tables<'exercise_notes'>;
export type BodyMeasurement = Tables<'body_measurements'>;

export type Equipment = 'barbell' | 'dumbbell' | 'machine' | 'bodyweight' | 'cable' | 'other';

export interface WorkoutSetWithDetails extends Omit<WorkoutSet, 'exercise' | 'workout'> {
  exercise: { name: string; muscle_group?: string; load_type?: string };
  workout: { started_at: string | null };
}

export interface WorkoutWithSets extends Omit<
  Workout,
  'started_at' | 'finished_at' | 'total_volume' | 'total_sets' | 'duration_min'
> {
  started_at: string | null;
  ended_at: string | null;
  sets: WorkoutSetWithDetails[];
  has_hybrid_blocks: boolean;
  session_type: 'strength' | 'hybrid' | 'cardio_only';
}

/** Fila de músculo ponderado leída de la BD. */
export interface ExerciseMuscle {
  muscle_group: string;
  role: 'primary' | 'secondary';
  weight: number;
}

/** Forma de una fila de serie en el store de entreno (local). */
export interface SetData {
  id?: string;
  reps: string;
  weight: string;
  durationSeconds?: string;
  isWarmup?: boolean;
  notes?: string;
  rpe?: string;
  rir?: string;
  setType?: 'normal' | 'dropset' | 'rest_pause' | 'amrap' | 'bilbo';
  completed?: boolean;
  loadType?: string;
  autofilled?: boolean;
  // Bloques híbridos (Fase 1)
  blockType?: 'strength' | 'amrap' | 'circuit' | 'interval_run' | 'timed_test' | 'bilbo';
  blockIndex?: number;
  roundIndex?: number;
  targetDurationSeconds?: number;
  targetDistanceMeters?: number;
  restAfterSeconds?: number;
  stationOrder?: number;
  rpeSmallint?: number; // 5-10
  // Alias de captura: se aceptan de datos antiguos/importados y la
  // transformación de `rpcSets` los convierte al canónico antes de la red.
  exerciseId?: string | null;
  measuredDurationSeconds?: number;
  roundNumber?: number;
  stationIndex?: number;
}

/** Tipos de bloque híbrido (incluye Bilbo) */
export type BlockType = 'strength' | 'amrap' | 'circuit' | 'interval_run' | 'timed_test' | 'bilbo';

/** WorkoutSet con campos híbridos (tipo base de BD ya los incluye) */
export type WorkoutSetHybrid = WorkoutSet;

/** WorkoutWithSets extendido para sesiones híbridas (tipo base de BD ya los incluye) */
export type WorkoutWithHybrid = WorkoutWithSets & {
  has_hybrid_blocks?: boolean;
  session_type?: 'strength' | 'hybrid' | 'cardio_only';
};

/** Ejercicio con aliases e IDs externos (tipo base de BD ya los incluye) */
export type ExerciseWithAliases = Exercise;

/** Tipos de serie extendidos para incluir Bilbo */
export type SetType = 'normal' | 'dropset' | 'rest_pause' | 'amrap' | 'bilbo';

/** Ciclo Bilbo por usuario + ejercicio */
export interface BilboCycle {
  id: string;
  user_id: string;
  exercise_id: string;
  current_weight: number;
  increment_kg: number;
  cycle_reps_max: number;
  cycle_started_at: string;
  status: 'active' | 'completed';
  records_history: BilboRecord[];
  created_at: string;
  updated_at: string;
}

/** Registro de récord dentro de un ciclo Bilbo */
export interface BilboRecord {
  weight: number;
  reps: number;
  estimated_1rm: number;
  achieved_at: string;
}

/** Resultado de get_or_init_bilbo_cycle */
export interface BilboCycleInit {
  current_weight: number;
  increment_kg: number;
  cycle_reps_max: number;
  records_history: BilboRecord[];
  suggested_start_weight: number;
  is_new_cycle: boolean;
  status: 'active' | 'completed';
}

/** Resultado de propose_next_bilbo_weight */
export interface BilboProposal {
  next_weight: number;
  should_advance: boolean;
  cycle_finished: boolean;
  message: string;
}

/** Serie con flag bilbo (para UI) */
export interface WorkoutSetWithBilbo extends WorkoutSetWithDetails {
  is_bilbo: boolean;
}

/** Workout con flag bilbo */
export interface WorkoutWithBilbo extends WorkoutWithSets {
  has_bilbo_sets: boolean;
}
