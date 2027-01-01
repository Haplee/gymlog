-- ============================================================
-- NOMBRE DE ENTRENAMIENTO + COLUMNAS DE PULL
-- ------------------------------------------------------------
-- Problema (issue #126, punto Historial):
--   1) save_workout_with_sets no tenía parámetro de nombre: el
--      remoto guardaba name = NULL en los 100 entrenos del usuario
--      y el historial mostraba «Entreno» en todas las filas.
--   2) get_workouts_with_sets (forma plana) no devolvía name,
--      client_id, duración ni volumen: la app no podía deduplicar
--      por client_id los entrenos guardados en el dispositivo
--      (id local ≠ id servidor) y cada pull creaba sesiones
--      fantasma duplicadas sin título.
--
-- Solución:
--   * save_workout_with_sets gana p_name text DEFAULT NULL y lo
--      escribe en workouts.name (idempotencia intacta).
--   * get_workouts_with_sets añade al final: workout_name,
--      client_id, duration_minutes, total_volume, status,
--      workout_type y workout_date. Añadir columnas al final es
--      retrocompatible: los consumidores leen por nombre.
--   * Los nombres de los entrenos ya guardados no se pueden
--      recuperar (el dato nunca existió en el remoto); el fix
--      aplica a partir de este guardado. Ver nota en el issue.
-- ============================================================

CREATE OR REPLACE FUNCTION public.save_workout_with_sets(
  p_user_id uuid,
  p_exercise_id uuid,
  p_started_at timestamp with time zone,
  p_finished_at timestamp with time zone,
  p_sets jsonb,
  p_notes text DEFAULT NULL::text,
  p_rating integer DEFAULT NULL::integer,
  p_client_id uuid DEFAULT NULL::uuid,
  p_name text DEFAULT NULL::text
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public'
AS $function$
declare
  v_id uuid;
  r record;
begin
  if p_user_id is distinct from auth.uid() then
    raise exception 'Usuario no autorizado';
  end if;

  if exists (
    select 1 from jsonb_array_elements(p_sets) s
    where not exists (
      select 1 from exercises e
      where e.id = coalesce(nullif(s->>'exercise_id','')::uuid, p_exercise_id)
        and (e.user_id is null or e.user_id = p_user_id)
    )
  ) then
    raise exception 'Ejercicio no encontrado';
  end if;

  insert into workouts (user_id, started_at, finished_at, duration_seconds,
                        notes, rating, client_id, has_hybrid_blocks, session_type, name)
  select p_user_id, p_started_at, p_finished_at,
         greatest(0, extract(epoch from p_finished_at - p_started_at))::int,
         nullif(btrim(p_notes), ''),
         case when p_rating between 1 and 5 then p_rating end,
         p_client_id, h.hybrid,
         case when h.hybrid then 'hybrid' else 'strength' end,
         nullif(btrim(p_name), '')
  from (select exists (
          select 1 from jsonb_array_elements(p_sets) s
          where coalesce(nullif(s->>'block_type',''),'strength')
                not in ('strength','bilbo')) as hybrid) h
  on conflict (user_id, client_id) where client_id is not null do nothing
  returning id into v_id;

  if v_id is null then  -- reintento: devuelve el entreno ya guardado
    select id into v_id from workouts
    where user_id = p_user_id and client_id = p_client_id;
    return v_id;
  end if;

  insert into workout_sets (workout_id, exercise_id, set_num, reps, weight,
                            is_warmup, notes, rpe, rir, set_type, block_type, block_index,
                            round_index, target_duration_seconds, target_distance_meters,
                            rest_after_seconds, station_order, rpe_smallint, duration_seconds)
  select v_id,
         coalesce(nullif(s->>'exercise_id','')::uuid, p_exercise_id),
         coalesce(nullif(s->>'set_num','')::int, n::int),
         nullif(substring(s->>'reps' from '^\d+$')::int, 0),
         coalesce(substring(s->>'weight' from '^\d+(?:\.\d+)?$')::numeric, 0),
         coalesce(nullif(s->>'is_warmup','')::boolean, false),
         nullif(s->>'notes',''),
         case when substring(s->>'rpe' from '^\d+$')::int between 1 and 10
              then (s->>'rpe')::smallint end,
         case when substring(s->>'rir' from '^\d+$')::int between 0 and 5
              then (s->>'rir')::int end,
         case when s->>'set_type' in ('normal','dropset','rest_pause','amrap','bilbo')
              then s->>'set_type' else 'normal' end,
         case when s->>'block_type' = any (enum_range(null::workout_block_type)::text[])
              then (s->>'block_type')::workout_block_type else 'strength' end,
         coalesce(nullif(s->>'block_index','')::int, 0),
         coalesce(nullif(s->>'round_index','')::int, 0),
         nullif(s->>'target_duration_seconds','')::int,
         nullif(s->>'target_distance_meters','')::int,
         nullif(s->>'rest_after_seconds','')::int,
         nullif(s->>'station_order','')::int,
         case when substring(coalesce(nullif(s->>'rpe_smallint',''), s->>'rpe') from '^\d+$')::int
                   between 5 and 10
              then coalesce(nullif(s->>'rpe_smallint',''), s->>'rpe')::smallint end,
         nullif(s->>'duration_seconds','')::int
  from jsonb_array_elements(p_sets) with ordinality as t(s, n)
  where substring(s->>'reps' from '^\d+$')::int > 0
     or substring(s->>'duration_seconds' from '^\d+$')::int > 0;

  for r in
    select coalesce(nullif(s->>'exercise_id','')::uuid, p_exercise_id) as ex,
           jsonb_agg(s) as sets
    from jsonb_array_elements(p_sets) s
    where s->>'set_type' = 'bilbo' or s->>'block_type' = 'bilbo'
    group by 1
  loop
    perform update_bilbo_cycle(p_user_id, r.ex, r.sets);
  end loop;

  return v_id;
end;
$function$;

-- CREATE OR REPLACE con un parámetro nuevo no reemplaza la función: crea una
-- sobrecarga (mismo nombre, distinta lista de argumentos). Eliminar la versión
-- antigua de 8 parámetros para que todas las llamadas —con o sin p_name—
-- resuelvan a la nueva (p_name DEFAULT NULL mantiene la compatibilidad), y
-- alinear los grants con el patrón estable.
DROP FUNCTION IF EXISTS public.save_workout_with_sets(
  uuid, uuid, timestamp with time zone, timestamp with time zone, jsonb, text, integer, uuid
);

REVOKE EXECUTE ON FUNCTION public.save_workout_with_sets(uuid, uuid, timestamp with time zone, timestamp with time zone, jsonb, text, integer, uuid, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.save_workout_with_sets(uuid, uuid, timestamp with time zone, timestamp with time zone, jsonb, text, integer, uuid, text) TO authenticated;

-- ------------------------------------------------------------
-- get_workouts_with_sets: mismas columnas + metadatos del entreno
-- al final (retrocompatible: se consume por nombre de columna).
-- CREATE OR REPLACE no permite cambiar el tipo de retorno (el
-- RETURNS TABLE gana 7 columnas), así que hay que dropping la
-- firma existente antes, como ya hizo 20261118092956.
-- ------------------------------------------------------------
DROP FUNCTION IF EXISTS public.get_workouts_with_sets(uuid, integer, timestamp with time zone);

CREATE OR REPLACE FUNCTION public.get_workouts_with_sets(
  p_user_id uuid,
  p_limit integer DEFAULT 200,
  p_cursor timestamp with time zone DEFAULT NULL::timestamp with time zone
)
RETURNS TABLE(
  workout_id uuid, exercise_id uuid, exercise_name text, muscle_group text,
  started_at timestamp with time zone, finished_at timestamp with time zone,
  notes text, rating integer, set_id uuid, set_num integer, reps integer,
  weight numeric, is_warmup boolean, set_notes text, rpe numeric, rir integer,
  set_type text, block_type workout_block_type, block_index integer,
  round_index integer, target_duration_seconds integer, target_distance_meters integer,
  rest_after_seconds integer, station_order integer, rpe_smallint smallint,
  duration_seconds integer,
  workout_name text, client_id uuid, duration_minutes integer,
  total_volume numeric, status text, workout_type text, workout_date date
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public'
AS $function$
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
    w.rating::integer,
    ws.id,
    ws.set_num,
    ws.reps,
    ws.weight,
    ws.is_warmup,
    ws.notes,
    ws.rpe::numeric,
    ws.rir::integer,
    ws.set_type,
    ws.block_type,
    ws.block_index,
    ws.round_index,
    ws.target_duration_seconds,
    ws.target_distance_meters,
    ws.rest_after_seconds,
    ws.station_order,
    ws.rpe_smallint,
    ws.duration_seconds,
    -- Metadatos del entreno (nuevos): título, idempotencia y resumen.
    w.name,
    w.client_id,
    greatest(0, (extract(epoch from (w.finished_at - w.started_at)) / 60)::int),
    coalesce(w.total_volume_kg, w.total_volume),
    w.status::text,
    w.session_type::text,
    w.started_at::date
  FROM public.workouts w
  JOIN public.workout_sets ws ON ws.workout_id = w.id
  LEFT JOIN public.exercises e ON e.id = ws.exercise_id
  WHERE w.user_id = p_user_id
    AND (p_cursor IS NULL OR w.started_at < p_cursor)
  ORDER BY w.started_at DESC, ws.set_num
  LIMIT p_limit;
END;
$function$;

-- El DROP previo borra los privileges de la función: restaurar los
-- grants del patrón estable (solo authenticated, nunca anon/PUBLIC).
REVOKE EXECUTE ON FUNCTION public.get_workouts_with_sets(uuid, integer, timestamptz) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_workouts_with_sets(uuid, integer, timestamptz) TO authenticated;

NOTIFY pgrst, 'reload schema';