/**
 * Utilidades matemáticas para GPS - funciones puras sin dependencias externas
 * Extraídas de gpsTracker para ser testables independientemente
 */

/**
 * Convierte grados a radianes
 */
export function toRad(deg: number): number {
  return deg * (Math.PI / 180);
}

/**
 * Fórmula de Haversine para calcular distancia entre dos puntos en km
 */
export function haversineKm(lat1: number, lon1: number, lat2: number, lon2: number): number {
  const R = 6371; // Radio de la Tierra en km
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return R * c;
}

/**
 * Verifica si un punto GPS es válido según nuestros filtros
 */
export const GPS_FILTERS = {
  MIN_ACCURACY: 20, // metros - descartar puntos con accuracy > 20m
  MIN_DISTANCE_M: 3, // metros - descartar micro-saltos < 3m en parado
  MAX_SPEED_RUNNING: 12, // m/s - ~43 km/h (carrera/caminata)
  MAX_SPEED_CYCLING: 25, // m/s - ~90 km/h (bici)
} as const;

export interface GPSPoint {
  latitude: number;
  longitude: number;
  accuracy: number;
  speed?: number; // m/s
  timestamp: number; // ms epoch
}

export function isValidGPSPoint(
  point: GPSPoint,
  previousPoint: GPSPoint | null,
  activityType: 'running' | 'cycling' | 'walking' | 'other',
): boolean {
  const { MIN_ACCURACY, MIN_DISTANCE_M, MAX_SPEED_RUNNING, MAX_SPEED_CYCLING } = GPS_FILTERS;

  // Filtro 1: accuracy > 20m
  if (point.accuracy > MIN_ACCURACY) return false;

  // Filtro 2: micro-saltos < 3m en parado
  if (previousPoint) {
    const distM =
      haversineKm(
        previousPoint.latitude,
        previousPoint.longitude,
        point.latitude,
        point.longitude,
      ) * 1000;
    if (distM < MIN_DISTANCE_M) return false;
  }

  // Filtro 3: velocidad imposible
  if (previousPoint && point.speed != null) {
    const maxSpeed = activityType === 'cycling' ? MAX_SPEED_CYCLING : MAX_SPEED_RUNNING;
    if (point.speed > maxSpeed) return false;
  }

  return true;
}
