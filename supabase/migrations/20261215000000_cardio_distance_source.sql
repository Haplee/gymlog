-- Add distance_source column to cardio_sessions for deduplication
-- Tracks the origin of distance: 'gps_app', 'health_connect', 'manual', or null

ALTER TABLE public.cardio_sessions
  ADD COLUMN IF NOT EXISTS distance_source text
    CHECK (distance_source IS NULL OR distance_source IN ('gps_app','health_connect','manual'));

COMMENT ON COLUMN public.cardio_sessions.distance_source IS
  'Origen de la distancia: gps_app (nativo), health_connect (wearable), manual (usuario), null (sin distancia)';

-- Índice parcial para consultar sesiones sin distancia que podrían recibirla de wearables
CREATE INDEX IF NOT EXISTS idx_cardio_sessions_awaiting_distance
  ON public.cardio_sessions (user_id, started_at DESC)
  WHERE distance IS NULL OR distance = 0;