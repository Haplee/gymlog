-- ============================================================
-- FASE 1: Bloques híbridos + catálogo con aliases/IDs externos
-- ============================================================

BEGIN;

-- 1. EXTENDER exercises: aliases + external_ids
-- ------------------------------------------------------------
ALTER TABLE public.exercises
  ADD COLUMN IF NOT EXISTS aliases text[] DEFAULT '{}',
  ADD COLUMN IF NOT EXISTS external_ids jsonb DEFAULT '{}'::jsonb;

CREATE INDEX IF NOT EXISTS idx_exercises_aliases ON public.exercises USING gin (aliases);
CREATE INDEX IF NOT EXISTS idx_exercises_external_ids ON public.exercises USING gin (external_ids);

COMMENT ON COLUMN public.exercises.aliases IS
  'Nombres alternativos del ejercicio (p.ej. ["Press banca", "Bench press", "BP"]) para búsqueda y deduplicación en importación.';
COMMENT ON COLUMN public.exercises.external_ids IS
  'IDs de catálogos externos: {"exercisedb": "exdb_123", "wger": "42", "openfit": "OF-999", "garmin": "GAR-777"}';

-- 2. EXTENDER workout_sets: block_type + campos estructurados
-- ------------------------------------------------------------
CREATE TYPE public.workout_block_type AS ENUM (
  'strength',      -- Fuerza tradicional (reps × peso)
  'amrap',         -- AMRAP: máximo rondas/reps en tiempo fijo
  'circuit',       -- Circuito: estaciones secuenciales
  'interval_run',  -- Intervalos de carrera (distancia/tiempo + descanso)
  'timed_test'     -- Test/simulacro cronometrado (p.ej. Cooper, 1000m)
);

ALTER TABLE public.workout_sets
  ADD COLUMN IF NOT EXISTS block_type public.workout_block_type DEFAULT 'strength',
  ADD COLUMN IF NOT EXISTS block_index integer DEFAULT 0,           -- Orden del bloque dentro del entreno
  ADD COLUMN IF NOT EXISTS round_index integer DEFAULT 0,           -- Ronda actual (para AMRAP/circuit)
  ADD COLUMN IF NOT EXISTS target_duration_seconds integer,         -- Objetivo de tiempo del bloque/intervalo
  ADD COLUMN IF NOT EXISTS target_distance_meters integer,          -- Objetivo de distancia (interval_run)
  ADD COLUMN IF NOT EXISTS rest_after_seconds integer,              -- Descanso tras esta serie/bloque
  ADD COLUMN IF NOT EXISTS station_order integer,                   -- Orden en circuito
  ADD COLUMN IF NOT EXISTS rpe_smallint smallint;                   -- RPE 5-10 (SMALLINT, CHECK en trigger)

-- Constraint: RPE 5-10
ALTER TABLE public.workout_sets
  DROP CONSTRAINT IF EXISTS workout_sets_rpe_range;
ALTER TABLE public.workout_sets
  ADD CONSTRAINT workout_sets_rpe_range
  CHECK (rpe_smallint IS NULL OR (rpe_smallint BETWEEN 5 AND 10));

-- Índices
CREATE INDEX IF NOT EXISTS idx_workout_sets_block ON public.workout_sets (workout_id, block_index, block_type);
CREATE INDEX IF NOT EXISTS idx_workout_sets_round ON public.workout_sets (workout_id, block_index, round_index);

COMMENT ON COLUMN public.workout_sets.block_type IS
  'Tipo de bloque: strength | amrap | circuit | interval_run | timed_test';
COMMENT ON COLUMN public.workout_sets.round_index IS
  'Número de ronda (1-based) para AMRAP/circuit. 0 = no aplica.';
COMMENT ON COLUMN public.workout_sets.target_duration_seconds IS
  'Segundos objetivo del bloque/intervalo (AMRAP cap, interval duration, test duration).';
COMMENT ON COLUMN public.workout_sets.target_distance_meters IS
  'Metros objetivo para interval_run (p.ej. 400, 1000).';
COMMENT ON COLUMN public.workout_sets.rest_after_seconds IS
  'Descanso prescrito tras esta serie/bloque (segundos). NULL = usar default/restByExercise.';

-- 3. EXTENDER workouts: metadatos de sesión híbrida
-- ------------------------------------------------------------
ALTER TABLE public.workouts
  ADD COLUMN IF NOT EXISTS has_hybrid_blocks boolean DEFAULT false,
  ADD COLUMN IF NOT EXISTS session_type text DEFAULT 'strength'  -- 'strength' | 'hybrid' | 'cardio_only'
    CHECK (session_type IN ('strength', 'hybrid', 'cardio_only'));

-- 4. RPC: save_workout_with_sets (compatibilidad hacia atrás + multi-ejercicio)
-- ------------------------------------------------------------
-- La firma NO cambia: p_sets jsonb sigue aceptando duration_seconds, reps, etc.
-- Los nuevos campos viajan dentro del JSON de cada serie.
-- Soporte multi-ejercicio: cada serie puede traer su propio exercise_id (circuitos/Hyrox).
-- COALESCE((s->>'exercise_id')::UUID, p_exercise_id) mantiene compatibilidad.

CREATE OR REPLACE FUNCTION public.save_workout_with_sets(
  p_user_id uuid,
  p_exercise_id uuid,
  p_started_at timestamptz,
  p_finished_at timestamptz,
  p_sets jsonb,
  p_notes text DEFAULT NULL,
  p_rating integer DEFAULT NULL,
  p_client_id uuid DEFAULT NULL
)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
DECLARE
  v_workout_id UUID;
  v_dur INTEGER;
  v_has_hybrid BOOLEAN;
  v_sess_type TEXT;
BEGIN
  IF p_user_id IS NULL OR p_user_id <> auth.uid() THEN
    RAISE EXCEPTION 'unauthorized';
  END IF;

  v_dur := GREATEST(0, EXTRACT(EPOCH FROM (p_finished_at - p_started_at))::INT);

  -- Detectar bloques híbridos en el payload (->> devuelve text sin comillas)
  v_has_hybrid := EXISTS (
    SELECT 1 FROM jsonb_array_elements(p_sets) s
    WHERE (s->>'block_type') IS NOT NULL
      AND (s->>'block_type') <> 'strength'
  );
  v_sess_type := CASE
    WHEN v_has_hybrid THEN 'hybrid'
    ELSE 'strength'
  END;

  INSERT INTO workouts (user_id, started_at, finished_at, duration_seconds, notes, rating, client_id, has_hybrid_blocks, session_type)
  VALUES (
    p_user_id,
    p_started_at,
    p_finished_at,
    v_dur,
    NULLIF(btrim(COALESCE(p_notes, '')), ''),
    CASE WHEN p_rating BETWEEN 1 AND 5 THEN p_rating::SMALLINT ELSE NULL END,
    p_client_id,
    v_has_hybrid,
    v_sess_type
  )
  ON CONFLICT (user_id, client_id) WHERE client_id IS NOT NULL DO NOTHING
  RETURNING id INTO v_workout_id;

  IF v_workout_id IS NULL THEN
    SELECT id INTO v_workout_id
    FROM workouts
    WHERE user_id = p_user_id AND client_id = p_client_id;

    RETURN v_workout_id;
  END IF;

  INSERT INTO workout_sets
    (workout_id, exercise_id, set_num, reps, weight, is_warmup, notes, rpe, rir, set_type, duration_seconds,
     block_type, block_index, round_index, target_duration_seconds, target_distance_meters, rest_after_seconds, station_order, rpe_smallint)
  SELECT
    v_workout_id,
    -- Multi-ejercicio: cada serie puede traer su exercise_id; fallback al p_exercise_id
    COALESCE(
      CASE
        WHEN (s->>'exercise_id') IS NOT NULL AND (s->>'exercise_id') <> ''
        THEN (s->>'exercise_id')::UUID
        ELSE NULL
      END,
      p_exercise_id
    ),
    (s->>'set_num')::INT,
    CASE
      WHEN (s->>'reps') ~ '^\d+$' AND (s->>'reps')::INT > 0 THEN (s->>'reps')::INT
      ELSE NULL
    END,
    (s->>'weight')::NUMERIC,
    COALESCE((s->>'is_warmup')::BOOLEAN, FALSE),
    NULLIF(s->>'notes', ''),
    CASE
      WHEN (s->>'rpe') ~ '^\d+$' AND (s->>'rpe')::INT BETWEEN 1 AND 10
        THEN (s->>'rpe')::SMALLINT
      ELSE NULL
    END,
    CASE
      WHEN (s->>'rir') ~ '^\d+$' AND (s->>'rir')::INT BETWEEN 0 AND 5
        THEN (s->>'rir')::SMALLINT
      WHEN (s->>'rpe') ~ '^\d+$' AND (s->>'rpe')::INT BETWEEN 1 AND 10
        THEN LEAST(10 - (s->>'rpe')::INT, 5)::SMALLINT
      ELSE NULL
    END,
    CASE
      WHEN (s->>'set_type') IN ('normal', 'dropset', 'rest_pause', 'amrap')
        THEN s->>'set_type'
      ELSE 'normal'
    END,
    CASE
      WHEN (s->>'duration_seconds') ~ '^\d+$' AND (s->>'duration_seconds')::INT > 0
        THEN (s->>'duration_seconds')::INT
      ELSE NULL
    END,
    -- NUEVOS CAMPOS (opcionales en JSON)
    COALESCE(NULLIF(s->>'block_type', ''), 'strength')::public.workout_block_type,
    COALESCE((s->>'block_index')::INT, 0),
    COALESCE((s->>'round_index')::INT, 0),
    CASE
      WHEN (s->>'target_duration_seconds') ~ '^\d+$' AND (s->>'target_duration_seconds')::INT > 0
        THEN (s->>'target_duration_seconds')::INT
      ELSE NULL
    END,
    CASE
      WHEN (s->>'target_distance_meters') ~ '^\d+$' AND (s->>'target_distance_meters')::INT > 0
        THEN (s->>'target_distance_meters')::INT
      ELSE NULL
    END,
    CASE
      WHEN (s->>'rest_after_seconds') ~ '^\d+$' AND (s->>'rest_after_seconds')::INT >= 0
        THEN (s->>'rest_after_seconds')::INT
      ELSE NULL
    END,
    CASE
      WHEN (s->>'station_order') ~ '^\d+$' AND (s->>'station_order')::INT >= 0
        THEN (s->>'station_order')::INT
      ELSE NULL
    END,
    CASE
      WHEN (s->>'rpe') ~ '^\d+$' AND (s->>'rpe')::INT BETWEEN 5 AND 10
        THEN (s->>'rpe')::SMALLINT
      ELSE NULL
    END
  FROM jsonb_array_elements(p_sets) AS s
  -- Una fila sin nada que medir se descarta aquí en vez de hacer fallar el entreno entero contra el CHECK
  WHERE (s->>'reps') ~ '^\d+$' AND (s->>'reps')::INT > 0
     OR (s->>'duration_seconds') ~ '^\d+$' AND (s->>'duration_seconds')::INT > 0;

  RETURN v_workout_id;
END;
$function$;

REVOKE ALL ON FUNCTION public.save_workout_with_sets(uuid, uuid, timestamptz, timestamptz, jsonb, text, integer, uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.save_workout_with_sets(uuid, uuid, timestamptz, timestamptz, jsonb, text, integer, uuid) TO authenticated;

-- 5. TRIGGER process_new_set: ignorar series sin reps para 1RM/volumen/PRs
-- (ya existe en 20260825125843_timed_sets.sql, pero aseguramos que block_type no rompa)
CREATE OR REPLACE FUNCTION public.process_new_set()
 RETURNS trigger
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
DECLARE
  v_user_id    UUID;
  v_band       SMALLINT;
  v_current_1rm FLOAT;
  v_one_rm     FLOAT;
BEGIN
  SELECT w.user_id INTO v_user_id
  FROM public.workouts w WHERE w.id = NEW.workout_id;

  -- Serie por tiempo O bloque híbrido sin reps: cuenta como serie y nada más
  IF NEW.reps IS NULL THEN
    UPDATE public.workouts
    SET total_sets = COALESCE(total_sets, 0) + 1
    WHERE id = NEW.workout_id;

    RETURN NEW;
  END IF;

  IF NEW.reps >= 1 AND NEW.reps <= 36 THEN
    v_one_rm := ROUND((NEW.weight * (36.0 / (37.0 - NEW.reps)))::NUMERIC, 2);
  ELSE
    v_one_rm := NEW.weight;
  END IF;

  UPDATE public.workout_sets SET one_rm = v_one_rm WHERE id = NEW.id;

  UPDATE public.workouts
  SET total_volume = COALESCE(total_volume, 0) + (NEW.weight * NEW.reps),
      total_sets   = COALESCE(total_sets, 0) + 1
  WHERE id = NEW.workout_id;

  IF v_user_id IS NULL OR NEW.is_warmup = TRUE THEN
    RETURN NEW;
  END IF;

  v_band := public.pr_rep_band(NEW.reps);

  SELECT one_rm INTO v_current_1rm
  FROM public.personal_records
  WHERE user_id = v_user_id AND exercise_id = NEW.exercise_id AND rep_band = v_band;

  IF v_current_1rm IS NULL OR v_one_rm > v_current_1rm THEN
    INSERT INTO public.personal_records
      (user_id, exercise_id, weight, reps, one_rm, workout_set_id, rep_band, achieved_at)
    VALUES (v_user_id, NEW.exercise_id, NEW.weight, NEW.reps, v_one_rm, NEW.id, v_band, NOW())
    ON CONFLICT (user_id, exercise_id, rep_band)
    DO UPDATE SET
      weight         = EXCLUDED.weight,
      reps           = EXCLUDED.reps,
      one_rm         = EXCLUDED.one_rm,
      workout_set_id = EXCLUDED.workout_set_id,
      achieved_at    = NOW();

    UPDATE public.workout_sets SET is_pr = TRUE WHERE id = NEW.id;
  END IF;

  RETURN NEW;
END;
$function$;

-- 6. RPC get_exercises_with_usage: añadir aliases + external_ids
-- ------------------------------------------------------------
DROP FUNCTION IF EXISTS public.get_exercises_with_usage(uuid);
CREATE FUNCTION public.get_exercises_with_usage(p_user_id uuid)
 RETURNS TABLE(
   id uuid,
   name text,
   muscle_group text,
   user_id uuid,
   created_at timestamp with time zone,
   usage_count bigint,
   is_bodyweight boolean,
   load_type text,
   equipment text,
   description text,
   media_url text,
   movement text,
   muscle_detail text,
   is_bilateral boolean,
   is_compound boolean,
   is_public boolean,
   aliases text[],
   external_ids jsonb
 )
 LANGUAGE sql
 STABLE
 SET search_path TO 'public', 'pg_temp'
AS $function$
  SELECT
    e.id,
    e.name,
    e.muscle_group,
    e.user_id,
    e.created_at,
    COALESCE(u.usage_count, 0) AS usage_count,
    e.is_bodyweight,
    e.load_type,
    e.equipment,
    e.description,
    e.media_url,
    e.movement,
    e.muscle_detail,
    e.is_bilateral,
    e.is_compound,
    e.is_public,
    e.aliases,
    e.external_ids
  FROM exercises e
  LEFT JOIN (
    SELECT ws.exercise_id, COUNT(*)::BIGINT AS usage_count
    FROM workout_sets ws
    JOIN workouts w ON w.id = ws.workout_id
    WHERE w.user_id = p_user_id
    GROUP BY ws.exercise_id
  ) u ON u.exercise_id = e.id
  WHERE e.user_id = p_user_id OR e.user_id IS NULL
  ORDER BY COALESCE(u.usage_count, 0) DESC, e.name;
$function$;

REVOKE ALL ON FUNCTION public.get_exercises_with_usage(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_exercises_with_usage(uuid) TO authenticated;

-- 7. NOTIFICAR POSTGREST
-- ------------------------------------------------------------
NOTIFY pgrst, 'reload schema';

COMMIT;