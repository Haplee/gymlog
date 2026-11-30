-- Elimina posibles duplicados previos conservando el registro más reciente por usuario y fecha
DELETE FROM public.body_measurements a
USING public.body_measurements b
WHERE a.ctid < b.ctid
  AND a.user_id = b.user_id
  AND a.date = b.date;

CREATE UNIQUE INDEX IF NOT EXISTS body_measurements_user_id_date_key
  ON public.body_measurements (user_id, date);