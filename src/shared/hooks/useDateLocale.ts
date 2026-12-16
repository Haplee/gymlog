import { useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import { resolveDateLocale } from '@shared/lib/dateLocale';

/**
 * Locale de date-fns que corresponde al idioma activo de la app.
 * Se recalcula solo cuando cambia `i18n.language`.
 */
export function useDateLocale() {
  const { i18n } = useTranslation();
  return useMemo(() => resolveDateLocale(i18n.language), [i18n.language]);
}
