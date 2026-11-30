-- Fix 404/400 errors in Wearables/Health Connect tables
-- This migration ensures all tables exist and PostgREST schema cache is refreshed

-- Ensure health_connect_audit table exists with proper RLS
CREATE TABLE IF NOT EXISTS public.health_connect_audit (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    event_type      text NOT NULL, -- 'permission_granted', 'permission_revoked', 'sync_start', 'sync_complete', 'sync_error', 'disconnect'
    record_types    text[] NOT NULL DEFAULT '{}', -- e.g. ['resting_heart_rate', 'sleep', 'steps', 'exercise']
    record_count    integer NOT NULL DEFAULT 0,
    error_code      text, -- matches HealthConnectError codes: NOT_AVAILABLE, PERMISSION_DENIED, FEATURE_UNAVAILABLE, INVALID_TIME_RANGE, SYNC_INTERRUPTED, READ_FAILED, UNKNOWN_ERROR
    created_at      timestamptz NOT NULL DEFAULT now()
);

COMMENT ON TABLE public.health_connect_audit IS 'Audit trail for Health Connect access; no PHI stored';

ALTER TABLE public.health_connect_audit ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS health_connect_audit_insert ON public.health_connect_audit;
CREATE POLICY health_connect_audit_insert ON public.health_connect_audit
    FOR INSERT TO authenticated
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS health_connect_audit_select ON public.health_connect_audit;
CREATE POLICY health_connect_audit_select ON public.health_connect_audit
    FOR SELECT TO authenticated
    USING (auth.uid() = user_id);

CREATE INDEX IF NOT EXISTS idx_health_connect_audit_user_created ON public.health_connect_audit (user_id, created_at DESC);

-- Ensure health_sessions table exists with proper RLS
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

COMMENT ON TABLE public.health_sessions IS 'Sesiones de gimnasio del agregador de salud: tiempo/kcal/FC sin series ni pesos';

CREATE INDEX IF NOT EXISTS idx_health_sessions_user_started ON public.health_sessions USING btree (user_id, started_at DESC);

ALTER TABLE public.health_sessions ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS health_sessions_own ON public.health_sessions;
CREATE POLICY health_sessions_own ON public.health_sessions
  FOR ALL TO public
  USING (auth.uid() = user_id)
  WITH CHECK (auth.uid() = user_id);

-- Ensure wearable_connections table exists
CREATE TABLE IF NOT EXISTS public.wearable_connections (
  id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id                 uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  provider                text NOT NULL CHECK (provider IN ('fitbit','health_connect','healthkit')),
  status                  text NOT NULL DEFAULT 'connected' CHECK (status IN ('connected','disconnected','error')),
  vault_access_secret_id  uuid,
  vault_refresh_secret_id uuid,
  scopes                  text[] NOT NULL DEFAULT '{}',
  fitbit_user_id          text,
  access_expires_at       timestamptz,
  last_sync_at            timestamptz,
  last_error              text,
  created_at              timestamptz NOT NULL DEFAULT now(),
  updated_at              timestamptz NOT NULL DEFAULT now(),
  UNIQUE (user_id, provider)
);

COMMENT ON TABLE public.wearable_connections IS 'Conexiones a wearables; tokens OAuth en Vault (solo UUID de secreto aquí)';

ALTER TABLE public.wearable_connections ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS wearable_connections_own ON public.wearable_connections;
CREATE POLICY wearable_connections_own ON public.wearable_connections
  FOR ALL TO public USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- Ensure wearable_daily table exists
CREATE TABLE IF NOT EXISTS public.wearable_daily (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id     uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  date        date NOT NULL,
  source      text NOT NULL CHECK (source IN ('fitbit','health_connect','healthkit')),
  steps       integer CHECK (steps IS NULL OR steps >= 0),
  distance_km real    CHECK (distance_km IS NULL OR distance_km >= 0),
  calories    integer CHECK (calories IS NULL OR calories >= 0),
  resting_hr  integer CHECK (resting_hr IS NULL OR (resting_hr BETWEEN 20 AND 250)),
  avg_hr      integer CHECK (avg_hr IS NULL OR (avg_hr BETWEEN 20 AND 250)),
  max_hr      integer CHECK (max_hr IS NULL OR (max_hr BETWEEN 20 AND 250)),
  created_at  timestamptz NOT NULL DEFAULT now(),
  UNIQUE (user_id, date, source)
);

COMMENT ON TABLE public.wearable_daily IS 'Resumen diario agregado por wearable';

CREATE INDEX IF NOT EXISTS idx_wearable_daily_user_date ON public.wearable_daily USING btree (user_id, date DESC);

ALTER TABLE public.wearable_daily ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS wearable_daily_own ON public.wearable_daily;
CREATE POLICY wearable_daily_own ON public.wearable_daily
  FOR ALL TO public USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- Ensure wearable_sleep table exists
CREATE TABLE IF NOT EXISTS public.wearable_sleep (
  id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id        uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  date           date NOT NULL,
  source         text NOT NULL CHECK (source IN ('fitbit','health_connect','healthkit')),
  duration_min   integer CHECK (duration_min IS NULL OR duration_min >= 0),
  deep_min       integer CHECK (deep_min IS NULL OR deep_min >= 0),
  light_min      integer CHECK (light_min IS NULL OR light_min >= 0),
  rem_min        integer CHECK (rem_min IS NULL OR rem_min >= 0),
  awake_min      integer CHECK (awake_min IS NULL OR awake_min >= 0),
  efficiency_pct integer CHECK (efficiency_pct IS NULL OR (efficiency_pct BETWEEN 0 AND 100)),
  created_at     timestamptz NOT NULL DEFAULT now(),
  UNIQUE (user_id, date, source)
);

COMMENT ON TABLE public.wearable_sleep IS 'Sueño por noche importado de wearable';

CREATE INDEX IF NOT EXISTS idx_wearable_sleep_user_date ON public.wearable_sleep USING btree (user_id, date DESC);

ALTER TABLE public.wearable_sleep ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS wearable_sleep_own ON public.wearable_sleep;
CREATE POLICY wearable_sleep_own ON public.wearable_sleep
  FOR ALL TO public USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- Ensure upsert_wearable_daily RPC exists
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

-- Ensure upsert_wearable_sleep RPC exists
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

-- Ensure import_wearable_workouts RPC exists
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

-- Ensure import_health_sessions RPC exists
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

-- Grant execute permissions
REVOKE ALL ON FUNCTION public.upsert_wearable_daily(uuid, jsonb) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.upsert_wearable_sleep(uuid, jsonb) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.import_wearable_workouts(uuid, jsonb) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.import_health_sessions(uuid, jsonb) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.upsert_wearable_daily(uuid, jsonb) TO authenticated;
GRANT EXECUTE ON FUNCTION public.upsert_wearable_sleep(uuid, jsonb) TO authenticated;
GRANT EXECUTE ON FUNCTION public.import_wearable_workouts(uuid, jsonb) TO authenticated;
GRANT EXECUTE ON FUNCTION public.import_health_sessions(uuid, jsonb) TO authenticated;

-- Refresh PostgREST schema cache
NOTIFY pgrst, 'reload schema';