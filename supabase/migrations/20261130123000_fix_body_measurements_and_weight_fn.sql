-- Asegura que public.body_measurements exista con la columna date esperada por el esquema y get_latest_user_weight
CREATE TABLE IF NOT EXISTS public.body_measurements (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  date date NOT NULL DEFAULT CURRENT_DATE,
  weight_kg numeric(5,2) CHECK (weight_kg > 0 AND weight_kg < 500),
  body_fat_pct numeric(4,1) CHECK (body_fat_pct >= 0 AND body_fat_pct <= 100),
  muscle_mass_kg numeric(5,2) CHECK (muscle_mass_kg >= 0),
  notes text CHECK (char_length(notes) <= 1000),
  created_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE (user_id, date)
);

ALTER TABLE public.body_measurements
  ADD COLUMN IF NOT EXISTS date date NOT NULL DEFAULT CURRENT_DATE;

ALTER TABLE public.body_measurements ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS body_measurements_own ON public.body_measurements;
CREATE POLICY body_measurements_own ON public.body_measurements
  FOR ALL TO public
  USING (auth.uid() = user_id)
  WITH CHECK (auth.uid() = user_id);

CREATE OR REPLACE FUNCTION public.get_latest_user_weight(p_user_id uuid)
RETURNS numeric
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public', 'pg_temp'
AS $$
DECLARE
  v_weight numeric;
BEGIN
  IF p_user_id IS NULL OR p_user_id <> auth.uid() THEN
    RAISE EXCEPTION 'unauthorized';
  END IF;

  SELECT weight_kg INTO v_weight
  FROM public.body_measurements
  WHERE user_id = p_user_id
    AND weight_kg IS NOT NULL
  ORDER BY date DESC, created_at DESC
  LIMIT 1;

  RETURN v_weight;
END;
$$;

REVOKE ALL ON FUNCTION public.get_latest_user_weight(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_latest_user_weight(uuid) TO authenticated;

NOTIFY pgrst, 'reload schema';