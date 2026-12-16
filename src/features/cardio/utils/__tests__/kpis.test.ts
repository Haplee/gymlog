import { describe, it, expect } from 'vitest';
import { formatDuration } from '@shared/lib/duration';
import { totalCardioDistanceKm, totalCardioDurationSeconds } from '../kpis';

describe('KPIs de cardio', () => {
  it('agrega duración en segundos y la formatea como tiempo compartido', () => {
    const sessions = [{ duration: 1800 }, { duration: 1800 }];
    expect(totalCardioDurationSeconds(sessions)).toBe(3600);
    expect(formatDuration(totalCardioDurationSeconds(sessions))).toBe('1h 0m');
  });

  it('agrega distancia en kilómetros ignorando sesiones sin distancia', () => {
    const sessions = [{ distance: 1.2 }, { distance: undefined }, { distance: 0.8 }];
    expect(totalCardioDistanceKm(sessions)).toBeCloseTo(2);
  });
});
