-- AI Coach Phase B: Eliminación completa de funcionalidad AI Coach
-- Esta migración elimina todas las tablas, funciones, columnas y políticas relacionadas con AI Coach.
-- NOTA: Ejecutar SOLO tras confirmar que no hay usuarios activos con ai_coach_enabled = true.

BEGIN;

-- 1. Eliminar funciones (orden inverso a dependencias)
DROP FUNCTION IF EXISTS public.ai_coach_purge();
DROP FUNCTION IF EXISTS public.ai_coach_consume_quota(uuid, text, integer);
DROP FUNCTION IF EXISTS public.ai_coach_add_tokens(uuid, text, integer);
DROP FUNCTION IF EXISTS public.ai_coach_month_tokens();

-- 2. Eliminar tablas (orden inverso a dependencias FK)
DROP TABLE IF EXISTS public.ai_coach_audit;
DROP TABLE IF EXISTS public.ai_coach_usage;
DROP TABLE IF EXISTS public.ai_coach_suggestions;
DROP TABLE IF EXISTS public.ai_coach_messages;
DROP TABLE IF EXISTS public.ai_coach_memory;

-- 3. Eliminar columnas de profiles
ALTER TABLE public.profiles
  DROP COLUMN IF EXISTS ai_coach_consent_version,
  DROP COLUMN IF EXISTS ai_coach_consent_at,
  DROP COLUMN IF EXISTS ai_coach_enabled;

COMMIT;

-- Verificación post-migración:
-- SELECT table_name FROM information_schema.tables WHERE table_schema='public' AND table_name LIKE 'ai_coach%';
-- SELECT column_name FROM information_schema.columns WHERE table_name='profiles' AND column_name LIKE 'ai_coach%';
-- SELECT proname FROM pg_proc WHERE proname LIKE 'ai_coach%';