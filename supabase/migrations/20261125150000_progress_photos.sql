-- ============================================================
-- TABLA DE FOTOS DE PROGRESO FÍSICO MENSUAL
-- ============================================================
-- Almacena fotos de progreso físico (front, side, back, other) con
-- fecha, peso opcional y notas. Una foto por mes por pose por usuario.
-- El bucket de storage es PRIVADO (public = false) y se accede vía
-- signed URLs de 1 hora.
-- Idempotente: CREATE TABLE IF NOT EXISTS / DROP POLICY IF EXISTS + CREATE POLICY
-- ============================================================

SET local check_function_bodies = off;

-- ============================================================
-- 1) TABLA PUBLIC.PROGRESS_PHOTOS
-- ============================================================
CREATE TABLE IF NOT EXISTS public.progress_photos (
  id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id             uuid NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
  photo_date          date NOT NULL DEFAULT CURRENT_DATE,
  month_key           text NOT NULL, -- formato YYYY-MM, indexado junto a user_id
  pose                text NOT NULL CHECK (pose IN ('front', 'side', 'back', 'other')) DEFAULT 'front',
  storage_path        text NOT NULL,
  weight_kg           numeric(5,2), -- opcional, autocompletable desde último peso
  notes               text CHECK (char_length(notes) <= 500),
  created_at          timestamptz NOT NULL DEFAULT now(),
  UNIQUE (user_id, month_key, pose) -- una foto por mes por pose
);


-- Evolución segura si existía una tabla previa sin todas las columnas
ALTER TABLE public.progress_photos
  ADD COLUMN IF NOT EXISTS photo_date date NOT NULL DEFAULT CURRENT_DATE,
  ADD COLUMN IF NOT EXISTS month_key text,
  ADD COLUMN IF NOT EXISTS pose text NOT NULL DEFAULT 'front',
  ADD COLUMN IF NOT EXISTS storage_path text,
  ADD COLUMN IF NOT EXISTS weight_kg numeric(5,2),
  ADD COLUMN IF NOT EXISTS notes text;

UPDATE public.progress_photos
SET month_key = to_char(COALESCE(photo_date, created_at::date, CURRENT_DATE), 'YYYY-MM')
WHERE month_key IS NULL;

ALTER TABLE public.progress_photos
  ALTER COLUMN month_key SET NOT NULL;

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint
    WHERE conname = 'progress_photos_user_month_pose_key'
      AND conrelid = 'public.progress_photos'::regclass
  ) THEN
    ALTER TABLE public.progress_photos
      ADD CONSTRAINT progress_photos_user_month_pose_key UNIQUE (user_id, month_key, pose);
  END IF;
END $$;
-- Índices para consultas frecuentes
CREATE INDEX IF NOT EXISTS idx_progress_photos_user_month
  ON public.progress_photos USING btree (user_id, month_key DESC);
CREATE INDEX IF NOT EXISTS idx_progress_photos_user_date
  ON public.progress_photos USING btree (user_id, photo_date DESC);

ALTER TABLE public.progress_photos ENABLE ROW LEVEL SECURITY;

-- Políticas RLS estrictas: solo el propietario puede ver/gestionar sus fotos
DROP POLICY IF EXISTS progress_photos_select ON public.progress_photos;
CREATE POLICY progress_photos_select ON public.progress_photos
  FOR SELECT TO public USING (auth.uid() = user_id);

DROP POLICY IF EXISTS progress_photos_insert ON public.progress_photos;
CREATE POLICY progress_photos_insert ON public.progress_photos
  FOR INSERT TO public WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS progress_photos_update ON public.progress_photos;
CREATE POLICY progress_photos_update ON public.progress_photos
  FOR UPDATE TO public USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS progress_photos_delete ON public.progress_photos;
CREATE POLICY progress_photos_delete ON public.progress_photos
  FOR DELETE TO public USING (auth.uid() = user_id);

-- ============================================================
-- 2) BUCKET DE STORAGE PRIVADO: progress-photos
-- ============================================================
-- Bucket privado (public = false) para fotos de progreso
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES (
  'progress-photos',
  'progress-photos',
  false, -- PRIVADO: nunca URLs públicas
  5242880, -- 5MB límite por archivo
  ARRAY['image/jpeg', 'image/png', 'image/webp', 'image/heic', 'image/heif']
)
ON CONFLICT (id) DO UPDATE SET
  public = false,
  file_size_limit = 5242880,
  allowed_mime_types = ARRAY['image/jpeg', 'image/png', 'image/webp', 'image/heic', 'image/heif'];

-- Políticas RLS en storage.objects para el bucket progress-photos
-- Carpeta por usuario: <user_id>/<month_key>/<pose>.<ext>

-- SELECT: solo archivos de la carpeta del usuario autenticado
DROP POLICY IF EXISTS "Progress photos: users can view own photos" ON storage.objects;
CREATE POLICY "Progress photos: users can view own photos"
  ON storage.objects FOR SELECT
  USING (
    bucket_id = 'progress-photos'
    AND auth.uid()::text = (storage.foldername(name))[1]
  );

-- INSERT: solo en la propia carpeta del usuario
DROP POLICY IF EXISTS "Progress photos: users can upload own photos" ON storage.objects;
CREATE POLICY "Progress photos: users can upload own photos"
  ON storage.objects FOR INSERT
  WITH CHECK (
    bucket_id = 'progress-photos'
    AND auth.uid()::text = (storage.foldername(name))[1]
  );

-- UPDATE: solo en la propia carpeta del usuario
DROP POLICY IF EXISTS "Progress photos: users can update own photos" ON storage.objects;
CREATE POLICY "Progress photos: users can update own photos"
  ON storage.objects FOR UPDATE
  USING (
    bucket_id = 'progress-photos'
    AND auth.uid()::text = (storage.foldername(name))[1]
  )
  WITH CHECK (
    bucket_id = 'progress-photos'
    AND auth.uid()::text = (storage.foldername(name))[1]
  );

-- DELETE: solo en la propia carpeta del usuario
DROP POLICY IF EXISTS "Progress photos: users can delete own photos" ON storage.objects;
CREATE POLICY "Progress photos: users can delete own photos"
  ON storage.objects FOR DELETE
  USING (
    bucket_id = 'progress-photos'
    AND auth.uid()::text = (storage.foldername(name))[1]
  );

-- ============================================================
-- 3) FUNCIÓN RPC PARA OBTENER ÚLTIMO PESO REGISTRADO
-- ============================================================
-- Se usa para autocompletar weight_kg al subir una foto de progreso
DROP FUNCTION IF EXISTS public.get_latest_user_weight(uuid);
CREATE OR REPLACE FUNCTION public.get_latest_user_weight(p_user_id uuid)
RETURNS numeric
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public', 'pg_temp'
AS $function$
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
  ORDER BY date DESC
  LIMIT 1;

  RETURN v_weight;
END;
$function$;

REVOKE ALL ON FUNCTION public.get_latest_user_weight(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_latest_user_weight(uuid) TO authenticated;

-- ============================================================
-- 4) NOTIFICAR A POSTGREST PARA RECARGA DE ESQUEMA
-- ============================================================
NOTIFY pgrst, 'reload schema';

