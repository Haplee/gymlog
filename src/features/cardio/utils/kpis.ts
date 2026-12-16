import type { CardioSession } from '../stores/cardioStore';

/** Suma de `duration` de las sesiones de cardio. `duration` está en segundos. */
export function totalCardioDurationSeconds(sessions: Pick<CardioSession, 'duration'>[]): number {
  return sessions.reduce((sum, session) => sum + session.duration, 0);
}

/** Suma de distancias de cardio. `distance` está en kilómetros. */
export function totalCardioDistanceKm(sessions: Pick<CardioSession, 'distance'>[]): number {
  return sessions.reduce((sum, session) => sum + (session.distance ?? 0), 0);
}
