/**
 * Formatea una distancia guardada en KILÓMETROS (ver `CardioSession.distance`
 * y el input `cardio.distance_km`).
 *
 * - Por debajo de 1 km se muestra en metros redondeados: `700 m`, `999 m`.
 * - A partir de 1 km se muestra en km con un decimal como máximo y sin el
 *   `.0` sobrante: `1 km`, `1.3 km`, `2.3 km`.
 * - `null`/`undefined`/`NaN` se representan como `—` para no pintar `NaN`.
 */
export function formatDistanceKm(km: number | null | undefined): string {
  if (km == null || !Number.isFinite(km)) return '—';

  const meters = km * 1000;
  const roundedMeters = Math.round(meters);
  if (roundedMeters < 1000) return `${roundedMeters} m`;

  return `${km.toFixed(1).replace(/\.0$/, '')} km`;
}
