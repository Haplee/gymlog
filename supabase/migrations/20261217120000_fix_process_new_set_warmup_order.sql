-- Fix: process_new_set debe comprobar is_warmup ANTES de calcular 1RM y volumen
-- Actualmente calcula one_rm y actualiza volume ANTES del check de warmup,
-- lo que hace que las series de calentamiento afecten temporalmente al volumen
-- y puedan crear PRs incorrectos antes de que sync_workout_volume corrija el volumen.

DROP FUNCTION IF EXISTS public.process_new_set();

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
  -- Obtener user_id del workout
  SELECT w.user_id INTO v_user_id
  FROM public.workouts w WHERE w.id = NEW.workout_id;

  -- SALIDA TEMPRANA: si no hay usuario o es serie de calentamiento, no hacer nada
  -- (pero sí permitir que sync_workout_volume maneje el volumen correctamente)
  IF v_user_id IS NULL OR NEW.is_warmup = TRUE THEN
    RETURN NEW;
  END IF;

  -- Calcular 1RM estimado (fórmula Brzycki: weight * 36 / (37 - reps))
  IF NEW.reps >= 1 AND NEW.reps <= 36 THEN
    v_one_rm := ROUND((NEW.weight * (36.0 / (37.0 - NEW.reps)))::NUMERIC, 2);
  ELSE
    v_one_rm := NEW.weight;
  END IF;

  -- Guardar 1RM estimado en la serie
  UPDATE public.workout_sets SET one_rm = v_one_rm WHERE id = NEW.id;

  -- Actualizar totales del workout (solo series no-warmup)
  UPDATE public.workouts
  SET total_volume = total_volume + (NEW.weight * NEW.reps),
      total_sets   = total_sets + 1
  WHERE id = NEW.workout_id;

  -- Determinar banda de reps
  v_band := public.pr_rep_band(NEW.reps);

  -- Obtener PR actual para esta banda
  SELECT one_rm INTO v_current_1rm
  FROM public.personal_records
  WHERE user_id = v_user_id
    AND exercise_id = NEW.exercise_id
    AND rep_band = v_band;

  -- Actualizar PR si es nuevo o supera el actual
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

REVOKE ALL ON FUNCTION public.process_new_set() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.process_new_set() TO authenticated;