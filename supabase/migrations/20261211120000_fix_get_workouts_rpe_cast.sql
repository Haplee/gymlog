-- Fix: get_workouts_with_sets - castear rpe a numeric para coincidir con RETURNS TABLE
--
-- La tabla `workout_sets` tiene `rpe smallint` pero la RPC declara `rpe numeric`
-- en RETURNS TABLE (línea 471 de 20261210120000_bilbo_method.sql). El SELECT
-- directo provocaba PostgreSQL error 42804: "Returned type smallint does not
-- match expected type numeric in column 15".
--
-- Solución: castear `ws.rpe::numeric` en el SELECT. Igual para `rpe_smallint`
-- que ya es numeric en la tabla pero se declara smallint en RETURNS.

-- Idempotente: DROP + CREATE OR REPLACE
DROP FUNCTION IF EXISTS public.get_workouts_with_sets(
  p_user_id uuid,
  p_limit integer,
  p_cursor timestamp with time zone
);

CREATE OR REPLACE FUNCTION public.get_workouts_with_sets(
  p_user_id uuid,
  p_limit integer DEFAULT 200,
  p_cursor timestamp with time zone DEFAULT NULL
)
RETURNS TABLE (
  workout_id uuid,
  exercise_id uuid,
  exercise_name text,
  muscle_group text,
  started_at timestamp with time zone,
  finished_at timestamp with time zone,
  notes text,
  rating integer,
  set_id uuid,
  set_num integer,
  reps integer,
  weight numeric,
  is_warmup boolean,
  set_notes text,
  rpe numeric,
  rir integer,
  set_type text,
  block_type public.workout_block_type,
  block_index integer,
  round_index integer,
  target_duration_seconds integer,
  target_distance_meters integer,
  rest_after_seconds integer,
  station_order integer,
  rpe_smallint smallint,
  duration_seconds integer
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
  -- Guardia de autorización
  IF auth.uid() IS NOT NULL AND p_user_id != auth.uid() THEN
    RAISE EXCEPTION 'Usuario no autorizado';
  END IF;

  RETURN QUERY
  SELECT
    w.id,
    ws.exercise_id,
    e.name,
    e.muscle_group,
    w.started_at,
    w.finished_at,
    w.notes,
    w.rating,
    ws.id,
    ws.set_num,
    ws.reps,
    ws.weight,
    ws.is_warmup,
    ws.notes,
    ws.rpe::numeric,              -- FIX: castear smallint -> numeric
    ws.rir,
    ws.set_type,
    ws.block_type,
    ws.block_index,
    ws.round_index,
    ws.target_duration_seconds,
    ws.target_distance_meters,
    ws.rest_after_seconds,
    ws.station_order,
    ws.rpe_smallint,
    ws.duration_seconds
  FROM public.workouts w
  JOIN public.workout_sets ws ON ws.workout_id = w.id
  LEFT JOIN public.exercises e ON e.id = ws.exercise_id
  WHERE w.user_id = p_user_id
    AND (p_cursor IS NULL OR w.started_at < p_cursor)
  ORDER BY w.started_at DESC, ws.set_num
  LIMIT p_limit;
END;
$$;

-- Permisos
REVOKE ALL ON FUNCTION public.get_workouts_with_sets(uuid, integer, timestamptz) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_workouts_with_sets(uuid, integer, timestamptz) TO authenticated;

-- Recargar esquema PostgREST
NOTIFY pgrst, 'reload schema';

-- ============================================================
-- VERIFICACIÓN:
-- SELECT * FROM public.get_workouts_with_sets(auth.uid(), 1);
-- ============================================================