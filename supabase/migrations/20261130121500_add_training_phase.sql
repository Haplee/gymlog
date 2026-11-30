-- Añade la fase actual del mesociclo ('overload', 'maintenance', 'deload') a profiles
ALTER TABLE public.profiles
  ADD COLUMN IF NOT EXISTS training_phase text NOT NULL DEFAULT 'overload';

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1
    FROM pg_constraint
    WHERE conname = 'profiles_training_phase_check'
  ) THEN
    ALTER TABLE public.profiles
      ADD CONSTRAINT profiles_training_phase_check
      CHECK (training_phase IN ('overload', 'maintenance', 'deload'));
  END IF;
END $$;

COMMENT ON COLUMN public.profiles.training_phase IS
  'Fase actual del mesociclo: overload (Superación), maintenance (Mantenimiento), deload (Descarga)';

-- Recarga la caché de esquema de PostgREST
NOTIFY pgrst, 'reload schema';
