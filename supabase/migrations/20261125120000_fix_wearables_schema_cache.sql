-- Fix PostgREST schema cache for wearable and health tables
-- These tables were created in earlier migrations without NOTIFY pgrst, 'reload schema'
-- causing 404 errors on first access via PostgREST.

NOTIFY pgrst, 'reload schema';