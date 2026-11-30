-- ============================================================
-- ELIMINAR RESTRICCIÓN ÚNICA (user_id, month_key, pose)
-- ============================================================
-- Permite múltiples fotos de la misma pose en el mismo mes.
-- Mantiene unicidad por storage_path para evitar colisiones en Storage.
-- ============================================================

SET local check_function_bodies = off;

-- 1) Eliminar la constraint UNIQUE (user_id, month_key, pose)
-- El nombre exacto es 'progress_photos_user_month_pose_key'
ALTER TABLE public.progress_photos
  DROP CONSTRAINT IF EXISTS progress_photos_user_month_pose_key;

-- 2) Mantener índice para consultas por mes
CREATE INDEX IF NOT EXISTS idx_progress_photos_user_month
  ON public.progress_photos USING btree (user_id, month_key DESC);

-- 3) Mantener índice por fecha
CREATE INDEX IF NOT EXISTS idx_progress_photos_user_date
  ON public.progress_photos USING btree (user_id, photo_date DESC);

-- 4) Notificar a PostgREST para recarga de esquema
NOTIFY pgrst, 'reload schema';