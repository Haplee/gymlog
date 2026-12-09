-- ============================================================
-- Método Bilbo: series explosivas + ciclos de progresión
-- ============================================================
-- Estado validado en producción (proyecto eoltmipoklizewxdpzfa)
-- Ejecutar en Supabase SQL Editor y luego: NOTIFY pgrst, 'reload schema';
-- ============================================================

-- 0. FUNCIÓN AUXILIAR: set_updated_at (requerida para triggers)
-- ------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.set_updated_at()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
  NEW.updated_at = now();
  RETURN NEW;
END;
$$;

-- 1. EXTENDER workout_block_type enum para incluir 'bilbo'
-- (ALTER TYPE ... ADD VALUE NO puede ejecutarse dentro de una transacción)
-- ------------------------------------------------------------
ALTER TYPE public.workout_block_type ADD VALUE IF NOT EXISTS 'bilbo';

-- 2. EXTENDER set_type CHECK para incluir 'bilbo' + crear tabla bilbo_cycles + funciones
-- ------------------------------------------------------------
BEGIN;

-- 2.1 set_type CHECK en workout_sets
ALTER TABLE public.workout_sets
  DROP CONSTRAINT IF EXISTS workout_sets_set_type_check;

ALTER TABLE public.workout_sets
  ADD CONSTRAINT workout_sets_set_type_check
  CHECK (set_type IN ('normal', 'dropset', 'rest_pause', 'amrap', 'bilbo'));

-- 2.2 TABLA DE CICLOS BILOBO POR USUARIO + EJERCICIO (con columna status)
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.bilbo_cycles (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id         uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  exercise_id     uuid NOT NULL REFERENCES public.exercises(id) ON DELETE CASCADE,
  -- Estado del ciclo actual
  current_weight  numeric NOT NULL,              -- peso actual/sugerido (kg)
  increment_kg    numeric NOT NULL DEFAULT 2.5,  -- incremento por sesión (1.25 / 2.0 / 2.5)
  cycle_reps_max  int     NOT NULL DEFAULT 0,    -- máx reps alcanzadas en ciclo actual
  cycle_started_at timestamptz NOT NULL DEFAULT now(),
  -- Estado del ciclo: 'active' | 'completed'
  status          text     NOT NULL DEFAULT 'active'
    CHECK (status IN ('active', 'completed')),
  -- Historial de récords por carga (para detectar récord Bilbo)
  -- jsonb: [{"weight": 60, "reps": 18, "estimated_1rm": 85.7, "achieved_at": "..."}]
  records_history jsonb NOT NULL DEFAULT '[]'::jsonb,
  -- Metadatos
  created_at      timestamptz NOT NULL DEFAULT now(),
  updated_at      timestamptz NOT NULL DEFAULT now(),
  UNIQUE (user_id, exercise_id)
);

-- Índices
CREATE INDEX IF NOT EXISTS idx_bilbo_cycles_user_exercise ON public.bilbo_cycles (user_id, exercise_id);

-- RLS
ALTER TABLE public.bilbo_cycles ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "bilbo_cycles_select_own" ON public.bilbo_cycles;
CREATE POLICY "bilbo_cycles_select_own" ON public.bilbo_cycles
  FOR SELECT USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "bilbo_cycles_insert_own" ON public.bilbo_cycles;
CREATE POLICY "bilbo_cycles_insert_own" ON public.bilbo_cycles
  FOR INSERT WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "bilbo_cycles_update_own" ON public.bilbo_cycles;
CREATE POLICY "bilbo_cycles_update_own" ON public.bilbo_cycles
  FOR UPDATE USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "bilbo_cycles_delete_own" ON public.bilbo_cycles;
CREATE POLICY "bilbo_cycles_delete_own" ON public.bilbo_cycles
  FOR DELETE USING (auth.uid() = user_id);

-- Trigger updated_at
DROP TRIGGER IF EXISTS set_bilbo_cycles_updated_at ON public.bilbo_cycles;
CREATE TRIGGER set_bilbo_cycles_updated_at
  BEFORE UPDATE ON public.bilbo_cycles
  FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

-- 3. RECREAR save_workout_with_sets PARA SOPORTAR 'bilbo'
-- ------------------------------------------------------------
-- NOTA: NO insertar exercise_id en public.workouts (reside en workout_sets)
-- La versión existente está en 20261206120000_phase1_hybrid_blocks_catalog.sql
-- La volvemos a crear aquí con allowlist extendida y soporte bilbo en el hash

DROP FUNCTION IF EXISTS public.save_workout_with_sets(
  p_user_id uuid,
  p_exercise_id uuid,
  p_started_at timestamp with time zone,
  p_finished_at timestamp with time zone,
  p_sets jsonb,
  p_notes text,
  p_rating integer,
  p_client_id uuid
);

CREATE OR REPLACE FUNCTION public.save_workout_with_sets(
  p_user_id uuid,
  p_exercise_id uuid,
  p_started_at timestamp with time zone,
  p_finished_at timestamp with time zone,
  p_sets jsonb,
  p_notes text DEFAULT NULL,
  p_rating integer DEFAULT NULL,
  p_client_id uuid DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_workout_id uuid;
  v_set_record jsonb;
  v_set_type text;
  v_block_type public.workout_block_type;
  v_is_bilbo boolean;
BEGIN
  -- Guardia de autorización
  IF auth.uid() IS NOT NULL AND p_user_id != auth.uid() THEN
    RAISE EXCEPTION 'Usuario no autorizado';
  END IF;

  -- Validar ejercicio
  IF NOT EXISTS (SELECT 1 FROM public.exercises WHERE id = p_exercise_id) THEN
    RAISE EXCEPTION 'Ejercicio no encontrado';
  END IF;

  -- Insertar workout (SIN exercise_id - reside en workout_sets)
  INSERT INTO public.workouts (user_id, started_at, finished_at, notes, rating)
  VALUES (p_user_id, p_started_at, p_finished_at, p_notes, p_rating)
  RETURNING id INTO v_workout_id;

  -- Procesar cada serie
  FOR v_set_record IN SELECT * FROM jsonb_array_elements(p_sets)
  LOOP
    -- set_type con allowlist extendida
    v_set_type := CASE
      WHEN (v_set_record->>'set_type') IN ('normal', 'dropset', 'rest_pause', 'amrap', 'bilbo')
      THEN v_set_record->>'set_type'
      ELSE 'normal'
    END;

    -- block_type con enum extendido - validación segura contra pg_enum
    v_block_type := CASE
      WHEN (v_set_record->>'block_type') IS NOT NULL
           AND (v_set_record->>'block_type') <> ''
           AND EXISTS (
             SELECT 1 FROM pg_enum
             WHERE enumlabel = (v_set_record->>'block_type')
               AND enumtypid = 'public.workout_block_type'::regtype
           )
      THEN (v_set_record->>'block_type')::public.workout_block_type
      ELSE 'strength'
    END;

    v_is_bilbo := v_set_type = 'bilbo' OR v_block_type = 'bilbo';

    INSERT INTO public.workout_sets (
      workout_id, exercise_id, set_num, reps, weight, is_warmup,
      notes, rpe, rir, set_type, block_type, block_index, round_index,
      target_duration_seconds, target_distance_meters, rest_after_seconds,
      station_order, rpe_smallint, duration_seconds
    ) VALUES (
      v_workout_id,
      p_exercise_id,
      COALESCE((v_set_record->>'set_num')::int, 1),
      COALESCE((v_set_record->>'reps')::int, 0),
      COALESCE((v_set_record->>'weight')::numeric, 0),
      COALESCE((v_set_record->>'is_warmup')::boolean, false),
      v_set_record->>'notes',
      COALESCE((v_set_record->>'rpe')::numeric, NULL),
      COALESCE((v_set_record->>'rir')::int, NULL),
      v_set_type,
      v_block_type,
      COALESCE((v_set_record->>'block_index')::int, 0),
      COALESCE((v_set_record->>'round_index')::int, 0),
      COALESCE((v_set_record->>'target_duration_seconds')::int, NULL),
      COALESCE((v_set_record->>'target_distance_meters')::int, NULL),
      COALESCE((v_set_record->>'rest_after_seconds')::int, NULL),
      COALESCE((v_set_record->>'station_order')::int, NULL),
      COALESCE((v_set_record->>'rpe_smallint')::smallint, NULL),
      COALESCE((v_set_record->>'duration_seconds')::int, NULL)
    );
  END LOOP;

  -- Si hay series bilbo, actualizar/crear ciclo
  IF EXISTS (
    SELECT 1 FROM jsonb_array_elements(p_sets) s
    WHERE (s->>'set_type') = 'bilbo' OR (s->>'block_type') = 'bilbo'
  ) THEN
    PERFORM public.update_bilbo_cycle(p_user_id, p_exercise_id, p_sets);
  END IF;

  RETURN v_workout_id;
END;
$$;

-- 4. FUNCIÓN AUXILIAR: ACTUALIZAR CICLO BILOBO
-- ------------------------------------------------------------
-- Reactiva ciclo (status='active') si recibe serie Bilbo con weight > 0 sobre ciclo 'completed'
CREATE OR REPLACE FUNCTION public.update_bilbo_cycle(
  p_user_id uuid,
  p_exercise_id uuid,
  p_sets jsonb
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_set_record jsonb;
  v_reps int;
  v_weight numeric;
  v_estimated_1rm numeric;
  v_cycle bilbo_cycles%ROWTYPE;
  v_new_record jsonb;
BEGIN
  -- Guardia de autorización
  IF auth.uid() IS NOT NULL AND p_user_id != auth.uid() THEN
    RAISE EXCEPTION 'Usuario no autorizado';
  END IF;

  -- Buscar ciclo existente
  SELECT * INTO v_cycle FROM public.bilbo_cycles
  WHERE user_id = p_user_id AND exercise_id = p_exercise_id;

  -- Procesar cada serie bilbo
  FOR v_set_record IN SELECT * FROM jsonb_array_elements(p_sets)
  LOOP
    IF (v_set_record->>'set_type') = 'bilbo' OR (v_set_record->>'block_type') = 'bilbo' THEN
      v_reps := COALESCE((v_set_record->>'reps')::int, 0);
      v_weight := COALESCE((v_set_record->>'weight')::numeric, 0);

      -- 1RM estimado (Epley: weight * (1 + reps/30))
      v_estimated_1rm := ROUND(v_weight * (1 + v_reps / 30.0), 1);

      -- Preparar registro de récord
      v_new_record := jsonb_build_object(
        'weight', v_weight,
        'reps', v_reps,
        'estimated_1rm', v_estimated_1rm,
        'achieved_at', now()
      );

      IF NOT FOUND THEN
        -- Crear nuevo ciclo con peso inicial = peso usado, status='active'
        INSERT INTO public.bilbo_cycles (user_id, exercise_id, current_weight, records_history, status)
        VALUES (p_user_id, p_exercise_id, v_weight, jsonb_build_array(v_new_record), 'active');
      ELSE
        -- Si el ciclo estaba 'completed' y llega serie con peso > 0, reactivar
        IF v_cycle.status = 'completed' AND v_weight > 0 THEN
          UPDATE public.bilbo_cycles
          SET current_weight = v_weight,
              cycle_reps_max = GREATEST(v_cycle.cycle_reps_max, v_reps),
              records_history = records_history || v_new_record,
              status = 'active',
              cycle_started_at = now(),
              updated_at = now()
          WHERE id = v_cycle.id;
        ELSE
          -- Actualizar máx reps del ciclo
          IF v_reps > v_cycle.cycle_reps_max THEN
            UPDATE public.bilbo_cycles
            SET cycle_reps_max = v_reps,
                records_history = records_history || v_new_record,
                updated_at = now()
            WHERE id = v_cycle.id;
          ELSE
            -- Solo añadir a historial
            UPDATE public.bilbo_cycles
            SET records_history = records_history || v_new_record,
                updated_at = now()
            WHERE id = v_cycle.id;
          END IF;
        END IF;
      END IF;
    END IF;
  END LOOP;
END;
$$;

-- 5. FUNCIÓN: OBTENER/INICIALIZAR CICLO (para UI)
-- ------------------------------------------------------------
-- Devuelve 'status'. Si ciclo nuevo o 'completed', calcula suggested_start_weight desde p_known_1rm (o 20 por defecto)
CREATE OR REPLACE FUNCTION public.get_or_init_bilbo_cycle(
  p_user_id uuid,
  p_exercise_id uuid,
  p_known_1rm numeric DEFAULT NULL,
  p_increment_kg numeric DEFAULT 2.5
)
RETURNS TABLE (
  current_weight numeric,
  increment_kg numeric,
  cycle_reps_max int,
  records_history jsonb,
  suggested_start_weight numeric,
  is_new_cycle boolean,
  status text
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_cycle bilbo_cycles%ROWTYPE;
  v_start_weight numeric;
BEGIN
  -- Guardia de autorización
  IF auth.uid() IS NOT NULL AND p_user_id != auth.uid() THEN
    RAISE EXCEPTION 'Usuario no autorizado';
  END IF;

  SELECT * INTO v_cycle FROM public.bilbo_cycles
  WHERE user_id = p_user_id AND exercise_id = p_exercise_id;

  IF NOT FOUND THEN
    -- Calcular peso inicial sugerido: 45-50% del 1RM conocido
    IF p_known_1rm IS NOT NULL AND p_known_1rm > 0 THEN
      v_start_weight := ROUND(p_known_1rm * 0.475 / p_increment_kg) * p_increment_kg;
      v_start_weight := GREATEST(v_start_weight, p_increment_kg);
    ELSE
      v_start_weight := 20; -- fallback conservador
    END IF;

    RETURN QUERY SELECT
      v_start_weight AS current_weight,
      p_increment_kg AS increment_kg,
      0 AS cycle_reps_max,
      '[]'::jsonb AS records_history,
      v_start_weight AS suggested_start_weight,
      true AS is_new_cycle,
      'active'::text AS status;
  ELSE
    -- Si el ciclo está 'completed', recalcular suggested_start_weight desde p_known_1rm
    IF v_cycle.status = 'completed' THEN
      IF p_known_1rm IS NOT NULL AND p_known_1rm > 0 THEN
        v_start_weight := ROUND(p_known_1rm * 0.475 / p_increment_kg) * p_increment_kg;
        v_start_weight := GREATEST(v_start_weight, p_increment_kg);
      ELSE
        v_start_weight := 20;
      END IF;
      RETURN QUERY SELECT
        v_cycle.current_weight,
        v_cycle.increment_kg,
        v_cycle.cycle_reps_max,
        v_cycle.records_history,
        v_start_weight AS suggested_start_weight,
        false AS is_new_cycle,
        v_cycle.status;
    ELSE
      RETURN QUERY SELECT
        v_cycle.current_weight,
        v_cycle.increment_kg,
        v_cycle.cycle_reps_max,
        v_cycle.records_history,
        v_cycle.current_weight AS suggested_start_weight,
        false AS is_new_cycle,
        v_cycle.status;
    END IF;
  END IF;
END;
$$;

-- 6. FUNCIÓN: PROPONER SIGUIENTE PESO (tras sesión completada)
-- ------------------------------------------------------------
-- Al cerrar ciclo (reps <= 15): actualiza status='completed' MANTENIENDO current_weight
CREATE OR REPLACE FUNCTION public.propose_next_bilbo_weight(
  p_user_id uuid,
  p_exercise_id uuid,
  p_last_bilbo_reps int,
  p_last_bilbo_weight numeric
)
RETURNS TABLE (
  next_weight numeric,
  should_advance boolean,
  cycle_finished boolean,
  message text
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_cycle bilbo_cycles%ROWTYPE;
  v_next_weight numeric;
BEGIN
  -- Guardia de autorización
  IF auth.uid() IS NOT NULL AND p_user_id != auth.uid() THEN
    RAISE EXCEPTION 'Usuario no autorizado';
  END IF;

  SELECT * INTO v_cycle FROM public.bilbo_cycles
  WHERE user_id = p_user_id AND exercise_id = p_exercise_id;

  IF NOT FOUND THEN
    RETURN QUERY SELECT 0, false, false, 'No hay ciclo activo';
  END IF;

  -- Umbral: >15 reps explosivas sin fallo agónico = avanzar
  IF p_last_bilbo_reps > 15 THEN
    v_next_weight := v_cycle.current_weight + v_cycle.increment_kg;
    UPDATE public.bilbo_cycles
    SET current_weight = v_next_weight,
        updated_at = now()
    WHERE id = v_cycle.id;

    RETURN QUERY SELECT
      v_next_weight,
      true,
      false,
      format('Avance: %s kg → %s kg (+%s kg). Reps: %s',
             v_cycle.current_weight, v_next_weight, v_cycle.increment_kg, p_last_bilbo_reps);
  ELSE
    -- Fin de ciclo: ≤15 reps o estancamiento
    -- IMPORTANTE: NO poner current_weight = 0. Marcar status='completed' y mantener peso.
    UPDATE public.bilbo_cycles
    SET status = 'completed',
        updated_at = now()
    WHERE id = v_cycle.id;

    RETURN QUERY SELECT
      0,
      false,
      true,
      format('Ciclo completado (reps: %s ≤ 15). Inicie nuevo ciclo recalculando desde 1RM.', p_last_bilbo_reps);
  END IF;
END;
$$;

-- 7. EXTENDER get_workouts_with_sets PARA DEVOLVER set_type y block_type
-- ------------------------------------------------------------
-- Usa ws.exercise_id (no w.exercise_id) y LEFT JOIN exercises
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
    ws.exercise_id,           -- exercise_id está en workout_sets, no en workouts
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
    ws.rpe,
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
GRANT EXECUTE ON FUNCTION public.save_workout_with_sets(uuid, uuid, timestamptz, timestamptz, jsonb, text, integer, uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.update_bilbo_cycle(uuid, uuid, jsonb) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_or_init_bilbo_cycle(uuid, uuid, numeric, numeric) TO authenticated;
GRANT EXECUTE ON FUNCTION public.propose_next_bilbo_weight(uuid, uuid, integer, numeric) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_workouts_with_sets(uuid, integer, timestamptz) TO authenticated;

COMMIT;

-- ============================================================
-- PASOS MANUALES TRAS APLICAR:
-- 1. Ejecutar este SQL en Supabase SQL Editor
-- 2. NOTIFY pgrst, 'reload schema';
-- 3. Verificar: SELECT * FROM public.bilbo_cycles LIMIT 1;
-- ============================================================