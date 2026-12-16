import { describe, it, expect } from 'vitest';
import { formatDistanceKm } from '../distance';

describe('formatDistanceKm', () => {
  it('muestra metros redondeados por debajo de 1 km', () => {
    expect(formatDistanceKm(0)).toBe('0 m');
    expect(formatDistanceKm(0.7)).toBe('700 m');
    expect(formatDistanceKm(0.999)).toBe('999 m');
    expect(formatDistanceKm(0.9994)).toBe('999 m');
  });

  it('muestra kilómetros desde 1000 m', () => {
    expect(formatDistanceKm(1)).toBe('1 km');
    expect(formatDistanceKm(1.3)).toBe('1.3 km');
    expect(formatDistanceKm(2.25)).toBe('2.3 km');
    expect(formatDistanceKm(10)).toBe('10 km');
  });

  it('no pinta NaN ni unidades cuando no hay dato', () => {
    expect(formatDistanceKm(null)).toBe('—');
    expect(formatDistanceKm(undefined)).toBe('—');
    expect(formatDistanceKm(Number.NaN)).toBe('—');
  });
});
