import { enUS, es, type Locale } from 'date-fns/locale';

/** Parte base del idioma normalizada a los dos que publica la app. */
export function resolveDateLocaleTag(language?: string | null): 'es' | 'en' {
  const base = (language ?? '').trim().toLowerCase().split('-')[0];
  return base === 'en' ? 'en' : 'es';
}

/**
 * Traduce el idioma de la app (i18next) al locale de date-fns.
 *
 * La app solo publica `es` y `en` (ver `resources.ts`), pero `i18n.language`
 * puede llegar como `en-US`, `es-ES` o incluso un valor antiguo de
 * localStorage. Se compara solo la parte base y, ante cualquier cosa que no
 * reconozcamos, se cae a `es`, que es el idioma por defecto de la app.
 */
export function resolveDateLocale(language?: string | null): Locale {
  return resolveDateLocaleTag(language) === 'en' ? enUS : es;
}
