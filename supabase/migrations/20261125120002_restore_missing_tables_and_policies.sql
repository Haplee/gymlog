-- ============================================================
-- RESTAURACIÓN DE TABLAS Y POLÍTICAS ELIMINADAS POR ERROR
-- ============================================================
-- La migración 20261118092956_add_training_preferences_table.sql
-- eliminó (DROP TABLE) todas las tablas de la BD.
-- La migración 20261120130000_restore_exercises_table.sql solo restauró
-- exercises, exercise_muscles, exercise_favorites.
-- Esta migración restaura las tablas faltantes y sus políticas RLS.
-- Idempotente: CREATE TABLE IF NOT EXISTS / DROP POLICY IF EXISTS + CREATE POLICY
-- ============================================================

SET local check_function_bodies = off;

-- ============================================================
-- 1) TABLA PUBLIC.PROFILES (usuarios)
-- ============================================================
CREATE TABLE IF NOT EXISTS public.profiles (
  id                  uuid PRIMARY KEY REFERENCES auth.users (id) ON DELETE CASCADE,
  full_name           text,
  avatar_url          text,
  email               text,
  username            text,
  bio                 text,
  birth_year          integer,
  sex                 text,
  height_cm           numeric,
  weight_kg           numeric,
  weight_unit         text DEFAULT 'kg',
  goal                text,
  days_per_week       integer,
  equipment_available text[],
  notifications_enabled boolean DEFAULT true,
  onboarding_completed boolean DEFAULT false,
  ai_coach_enabled    boolean DEFAULT false,
  ai_coach_consent_at timestamptz,
  ai_coach_consent_version integer DEFAULT 0,
  updated_at          timestamptz DEFAULT now()
);

ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS profiles_select ON public.profiles;
CREATE POLICY profiles_select ON public.profiles
  FOR SELECT TO public USING (auth.uid() = id);

DROP POLICY IF EXISTS profiles_insert ON public.profiles;
CREATE POLICY profiles_insert ON public.profiles
  FOR INSERT TO public WITH CHECK (auth.uid() = id);

DROP POLICY IF EXISTS profiles_update ON public.profiles;
CREATE POLICY profiles_update ON public.profiles
  FOR UPDATE TO public USING (auth.uid() = id) WITH CHECK (auth.uid() = id);

-- ============================================================
-- 2) TABLA PUBLIC.WEARABLE_CONNECTIONS
-- ============================================================
CREATE TABLE IF NOT EXISTS public.wearable_connections (
  id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id                 uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  provider                text NOT NULL CHECK (provider IN ('health_connect','healthkit')),
  status                  text NOT NULL DEFAULT 'connected' CHECK (status IN ('connected','disconnected','error')),
  last_sync_at            timestamptz,
  last_error              text,
  created_at              timestamptz NOT NULL DEFAULT now(),
  updated_at              timestamptz NOT NULL DEFAULT now(),
  UNIQUE (user_id, provider)
);

ALTER TABLE public.wearable_connections ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS wearable_connections_own ON public.wearable_connections;
CREATE POLICY wearable_connections_own ON public.wearable_connections
  FOR ALL TO public USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- ============================================================
-- 3) TABLA PUBLIC.WEARABLE_DAILY
-- ============================================================
CREATE TABLE IF NOT EXISTS public.wearable_daily (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id     uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  date        date NOT NULL,
  source      text NOT NULL CHECK (source IN ('health_connect','healthkit')),
  steps       integer CHECK (steps IS NULL OR steps >= 0),
  distance_km real    CHECK (distance_km IS NULL OR distance_km >= 0),
  calories    integer CHECK (calories IS NULL OR calories >= 0),
  resting_hr  integer CHECK (resting_hr IS NULL OR (resting_hr BETWEEN 20 AND 250)),
  avg_hr      integer CHECK (avg_hr IS NULL OR (avg_hr BETWEEN 20 AND 250)),
  max_hr      integer CHECK (max_hr IS NULL OR (max_hr BETWEEN 20 AND 250)),
  created_at  timestamptz NOT NULL DEFAULT now(),
  UNIQUE (user_id, date, source)
);

ALTER TABLE public.wearable_daily ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS wearable_daily_own ON public.wearable_daily;
CREATE POLICY wearable_daily_own ON public.wearable_daily
  FOR ALL TO public USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- ============================================================
-- 4) TABLA PUBLIC.WEARABLE_SLEEP
-- ============================================================
CREATE TABLE IF NOT EXISTS public.wearable_sleep (
  id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id       uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  date          date NOT NULL,
  source        text NOT NULL CHECK (source IN ('health_connect','healthkit')),
  duration_min  integer CHECK (duration_min IS NULL OR duration_min >= 0),
  deep_min      integer CHECK (deep_min IS NULL OR deep_min >= 0),
  light_min     integer CHECK (light_min IS NULL OR light_min >= 0),
  rem_min       integer CHECK (rem_min IS NULL OR rem_min >= 0),
  awake_min     integer CHECK (awake_min IS NULL OR awake_min >= 0),
  efficiency_pct integer CHECK (efficiency_pct IS NULL OR (efficiency_pct BETWEEN 0 AND 100)),
  created_at    timestamptz NOT NULL DEFAULT now(),
  UNIQUE (user_id, date, source)
);

ALTER TABLE public.wearable_sleep ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS wearable_sleep_own ON public.wearable_sleep;
CREATE POLICY wearable_sleep_own ON public.wearable_sleep
  FOR ALL TO public USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- ============================================================
-- 5) TABLA PUBLIC.HEALTH_SESSIONS
-- ============================================================
CREATE TABLE IF NOT EXISTS public.health_sessions (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id     uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  source      text NOT NULL CHECK (source IN ('health_connect','healthkit')),
  external_id text NOT NULL,
  type        text NOT NULL DEFAULT 'strength' CHECK (type IN ('strength')),
  title       text CHECK (title IS NULL OR char_length(title) <= 200),
  started_at  timestamptz NOT NULL,
  ended_at    timestamptz,
  duration    integer NOT NULL CHECK (duration >= 0),
  calories    integer CHECK (calories IS NULL OR calories >= 0),
  avg_hr      integer CHECK (avg_hr IS NULL OR (avg_hr BETWEEN 20 AND 250)),
  max_hr      integer CHECK (max_hr IS NULL OR (max_hr BETWEEN 20 AND 250)),
  created_at  timestamptz NOT NULL DEFAULT now(),
  UNIQUE (user_id, external_id)
);

ALTER TABLE public.health_sessions ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS health_sessions_own ON public.health_sessions;
CREATE POLICY health_sessions_own ON public.health_sessions
  FOR ALL TO public USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- ============================================================
-- 6) TABLA PUBLIC.CARDIO_SESSIONS
-- ============================================================
CREATE TABLE IF NOT EXISTS public.cardio_sessions (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id         uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  type            text NOT NULL,
  started_at      timestamptz NOT NULL,
  duration        integer NOT NULL CHECK (duration >= 0),
  distance        real CHECK (distance IS NULL OR distance >= 0),
  calories        integer CHECK (calories IS NULL OR calories >= 0),
  avg_hr          integer CHECK (avg_hr IS NULL OR (avg_hr BETWEEN 20 AND 250)),
  max_hr          integer CHECK (max_hr IS NULL OR (max_hr BETWEEN 20 AND 250)),
  source          text NOT NULL DEFAULT 'manual' CHECK (source IN ('manual','health_connect','healthkit')),
  external_id     text,
  client_id       text,
  idempotency_hash text,
  created_at      timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_cardio_sessions_user_started ON public.cardio_sessions USING btree (user_id, started_at DESC);
CREATE UNIQUE INDEX IF NOT EXISTS cardio_sessions_user_external_uniq ON public.cardio_sessions (user_id, external_id) WHERE external_id IS NOT NULL;

ALTER TABLE public.cardio_sessions ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS cardio_sessions_own ON public.cardio_sessions;
CREATE POLICY cardio_sessions_own ON public.cardio_sessions
  FOR ALL TO public USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- ============================================================
-- 7) TABLA PUBLIC.WORKOUTS
-- ============================================================
CREATE TABLE IF NOT EXISTS public.workouts (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id         uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  name            text,
  started_at      timestamptz,
  finished_at     timestamptz,
  duration_min    integer,
  duration_seconds integer,
  total_volume    numeric,
  total_volume_kg numeric,
  total_sets      integer,
  notes           text,
  rating          integer,
  status          text,
  client_id       text,
  created_at      timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.workouts ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS workouts_own ON public.workouts;
CREATE POLICY workouts_own ON public.workouts
  FOR ALL TO public USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- ============================================================
-- 8) TABLA PUBLIC.WORKOUT_SETS
-- ============================================================
CREATE TABLE IF NOT EXISTS public.workout_sets (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  workout_id      uuid NOT NULL REFERENCES public.workouts (id) ON DELETE CASCADE,
  exercise_id     uuid NOT NULL REFERENCES public.exercises (id) ON DELETE CASCADE,
  set_num         integer NOT NULL,
  weight          numeric NOT NULL,
  reps            integer,
  duration_seconds integer,
  rpe             numeric,
  rir             numeric,
  is_warmup       boolean NOT NULL DEFAULT false,
  set_type        text DEFAULT 'normal',
  is_pr           boolean,
  one_rm          numeric,
  notes           text,
  created_at      timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.workout_sets ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS workout_sets_own ON public.workout_sets;
CREATE POLICY workout_sets_own ON public.workout_sets
  FOR ALL TO public USING (
    EXISTS (SELECT 1 FROM public.workouts w WHERE w.id = workout_id AND w.user_id = auth.uid())
  ) WITH CHECK (
    EXISTS (SELECT 1 FROM public.workouts w WHERE w.id = workout_id AND w.user_id = auth.uid())
  );

-- ============================================================
-- 9) RPCs PARA WEARABLES
-- ============================================================

-- Upsert de resumen diario
DROP FUNCTION IF EXISTS public.upsert_wearable_daily(uuid, jsonb);
CREATE OR REPLACE FUNCTION public.upsert_wearable_daily(p_user_id uuid, p_rows jsonb)
 RETURNS integer
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
DECLARE
  v_count integer;
BEGIN
  IF p_user_id IS NULL OR p_user_id <> auth.uid() THEN
    RAISE EXCEPTION 'unauthorized';
  END IF;

  INSERT INTO public.wearable_daily
    (user_id, date, source, steps, distance_km, calories, resting_hr, avg_hr, max_hr)
  SELECT
    p_user_id,
    (r->>'date')::date,
    r->>'source',
    NULLIF(r->>'steps','')::integer,
    NULLIF(r->>'distance_km','')::real,
    NULLIF(r->>'calories','')::integer,
    NULLIF(r->>'resting_hr','')::integer,
    NULLIF(r->>'avg_hr','')::integer,
    NULLIF(r->>'max_hr','')::integer
  FROM jsonb_array_elements(p_rows) AS r
  ON CONFLICT (user_id, date, source) DO UPDATE SET
    steps       = COALESCE(EXCLUDED.steps, public.wearable_daily.steps),
    distance_km = COALESCE(EXCLUDED.distance_km, public.wearable_daily.distance_km),
    calories    = COALESCE(EXCLUDED.calories, public.wearable_daily.calories),
    resting_hr  = COALESCE(EXCLUDED.resting_hr, public.wearable_daily.resting_hr),
    avg_hr      = COALESCE(EXCLUDED.avg_hr, public.wearable_daily.avg_hr),
    max_hr      = COALESCE(EXCLUDED.max_hr, public.wearable_daily.max_hr);

  GET DIAGNOSTICS v_count = ROW_COUNT;
  RETURN v_count;
END;
$function$;

-- Upsert de sueño
DROP FUNCTION IF EXISTS public.upsert_wearable_sleep(uuid, jsonb);
CREATE OR REPLACE FUNCTION public.upsert_wearable_sleep(p_user_id uuid, p_rows jsonb)
 RETURNS integer
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
DECLARE
  v_count integer;
BEGIN
  IF p_user_id IS NULL OR p_user_id <> auth.uid() THEN
    RAISE EXCEPTION 'unauthorized';
  END IF;

  INSERT INTO public.wearable_sleep
    (user_id, date, source, duration_min, deep_min, light_min, rem_min, awake_min, efficiency_pct)
  SELECT
    p_user_id,
    (r->>'date')::date,
    r->>'source',
    NULLIF(r->>'duration_min','')::integer,
    NULLIF(r->>'deep_min','')::integer,
    NULLIF(r->>'light_min','')::integer,
    NULLIF(r->>'rem_min','')::integer,
    NULLIF(r->>'awake_min','')::integer,
    NULLIF(r->>'efficiency_pct','')::integer
  FROM jsonb_array_elements(p_rows) AS r
  ON CONFLICT (user_id, date, source) DO UPDATE SET
    duration_min   = COALESCE(EXCLUDED.duration_min, public.wearable_sleep.duration_min),
    deep_min       = COALESCE(EXCLUDED.deep_min, public.wearable_sleep.deep_min),
    light_min      = COALESCE(EXCLUDED.light_min, public.wearable_sleep.light_min),
    rem_min        = COALESCE(EXCLUDED.rem_min, public.wearable_sleep.rem_min),
    awake_min      = COALESCE(EXCLUDED.awake_min, public.wearable_sleep.awake_min),
    efficiency_pct = COALESCE(EXCLUDED.efficiency_pct, public.wearable_sleep.efficiency_pct);

  GET DIAGNOSTICS v_count = ROW_COUNT;
  RETURN v_count;
END;
$function$;

-- Importar workouts detectados (cardio)
DROP FUNCTION IF EXISTS public.import_wearable_workouts(uuid, jsonb);
CREATE OR REPLACE FUNCTION public.import_wearable_workouts(p_user_id uuid, p_rows jsonb)
 RETURNS integer
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
DECLARE
  v_count integer;
BEGIN
  IF p_user_id IS NULL OR p_user_id <> auth.uid() THEN
    RAISE EXCEPTION 'unauthorized';
  END IF;

  INSERT INTO public.cardio_sessions
    (user_id, type, started_at, duration, distance, calories, avg_hr, max_hr, source, external_id, notes)
  SELECT
    p_user_id,
    COALESCE(r->>'type','other'),
    (r->>'started_at')::timestamptz,
    COALESCE(NULLIF(r->>'duration','')::integer, 0),
    NULLIF(r->>'distance','')::real,
    NULLIF(r->>'calories','')::integer,
    NULLIF(r->>'avg_hr','')::integer,
    NULLIF(r->>'max_hr','')::integer,
    r->>'source',
    r->>'external_id',
    NULLIF(left(r->>'title', 500), '')
  FROM jsonb_array_elements(p_rows) AS r
  WHERE r->>'external_id' IS NOT NULL
  ON CONFLICT (user_id, external_id) WHERE external_id IS NOT NULL DO UPDATE SET
    type     = EXCLUDED.type,
    duration = EXCLUDED.duration,
    distance = COALESCE(EXCLUDED.distance, public.cardio_sessions.distance),
    calories = COALESCE(EXCLUDED.calories, public.cardio_sessions.calories),
    avg_hr   = COALESCE(EXCLUDED.avg_hr, public.cardio_sessions.avg_hr),
    max_hr   = COALESCE(EXCLUDED.max_hr, public.cardio_sessions.max_hr),
    notes    = COALESCE(EXCLUDED.notes, public.cardio_sessions.notes);

  GET DIAGNOSTICS v_count = ROW_COUNT;
  RETURN v_count;
END;
$function$;

-- Importar sesiones de gimnasio (fuerza)
DROP FUNCTION IF EXISTS public.import_health_sessions(uuid, jsonb);
CREATE OR REPLACE FUNCTION public.import_health_sessions(p_user_id uuid, p_rows jsonb)
 RETURNS integer
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
DECLARE
  v_count integer;
BEGIN
  IF p_user_id IS NULL OR p_user_id <> auth.uid() THEN
    RAISE EXCEPTION 'unauthorized';
  END IF;

  INSERT INTO public.health_sessions
    (user_id, source, external_id, type, title, started_at, ended_at, duration, calories, avg_hr, max_hr)
  SELECT
    p_user_id,
    r->>'source',
    r->>'external_id',
    COALESCE(NULLIF(r->>'type',''), 'strength'),
    NULLIF(r->>'title',''),
    (r->>'started_at')::timestamptz,
    NULLIF(r->>'ended_at','')::timestamptz,
    COALESCE(NULLIF(r->>'duration','')::integer, 0),
    NULLIF(r->>'calories','')::integer,
    NULLIF(r->>'avg_hr','')::integer,
    NULLIF(r->>'max_hr','')::integer
  FROM jsonb_array_elements(p_rows) AS r
  WHERE r->>'external_id' IS NOT NULL
    AND r->>'started_at' IS NOT NULL
  ON CONFLICT (user_id, external_id) DO UPDATE SET
    duration = EXCLUDED.duration,
    ended_at = COALESCE(EXCLUDED.ended_at, public.health_sessions.ended_at),
    title    = COALESCE(EXCLUDED.title, public.health_sessions.title),
    calories = COALESCE(EXCLUDED.calories, public.health_sessions.calories),
    avg_hr   = COALESCE(EXCLUDED.avg_hr, public.health_sessions.avg_hr),
    max_hr   = COALESCE(EXCLUDED.max_hr, public.health_sessions.max_hr);

  GET DIAGNOSTICS v_count = ROW_COUNT;
  RETURN v_count;
END;
$function$;

-- Permisos en RPCs
REVOKE ALL ON FUNCTION public.upsert_wearable_daily(uuid, jsonb) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.upsert_wearable_sleep(uuid, jsonb) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.import_wearable_workouts(uuid, jsonb) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.import_health_sessions(uuid, jsonb) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.upsert_wearable_daily(uuid, jsonb) TO authenticated;
GRANT EXECUTE ON FUNCTION public.upsert_wearable_sleep(uuid, jsonb) TO authenticated;
GRANT EXECUTE ON FUNCTION public.import_wearable_workouts(uuid, jsonb) TO authenticated;
GRANT EXECUTE ON FUNCTION public.import_health_sessions(uuid, jsonb) TO authenticated;

-- ============================================================
-- 10) POLÍTICAS DE STORAGE PARA AVATARS
-- ============================================================
INSERT INTO storage.buckets (id, name, public)
VALUES ('avatars', 'avatars', true)
ON CONFLICT (id) DO NOTHING;

DROP POLICY IF EXISTS "Avatar images are publicly accessible" ON storage.objects;
CREATE POLICY "Avatar images are publicly accessible"
  ON storage.objects FOR SELECT
  USING (bucket_id = 'avatars');

DROP POLICY IF EXISTS "Users can upload their own avatar" ON storage.objects;
CREATE POLICY "Users can upload their own avatar"
  ON storage.objects FOR INSERT
  WITH CHECK (
    bucket_id = 'avatars'
    AND auth.uid()::text = (storage.foldername(name))[1]
  );

DROP POLICY IF EXISTS "Users can update their own avatar" ON storage.objects;
CREATE POLICY "Users can update their own avatar"
  ON storage.objects FOR UPDATE
  USING (
    bucket_id = 'avatars'
    AND auth.uid()::text = (storage.foldername(name))[1]
  );

DROP POLICY IF EXISTS "Users can delete their own avatar" ON storage.objects;
CREATE POLICY "Users can delete their own avatar"
  ON storage.objects FOR DELETE
  USING (
    bucket_id = 'avatars'
    AND auth.uid()::text = (storage.foldername(name))[1]
  );

-- ============================================================
-- 11) NOTIFICAR A POSTGREST PARA RECARGA DE ESQUEMA
-- ============================================================
NOTIFY pgrst, 'reload schema';