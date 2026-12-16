import { describe, it, expect } from 'vitest';

// Importar las funciones puras del módulo gpsMath (sin dependencias de Capacitor)
import { haversineKm, toRad, isValidGPSPoint } from '@features/cardio/utils/gpsMath';

describe('gpsMath - Haversine & Filters', () => {
  describe('toRad', () => {
    it('convierte grados a radianes', () => {
      expect(toRad(180)).toBeCloseTo(Math.PI);
      expect(toRad(90)).toBeCloseTo(Math.PI / 2);
      expect(toRad(0)).toBe(0);
    });
  });

  describe('haversineKm', () => {
    it('calcula distancia cero para el mismo punto', () => {
      const dist = haversineKm(40.4168, -3.7038, 40.4168, -3.7038);
      expect(dist).toBe(0);
    });

    it('calcula distancia conocida Madrid-Barcelona ~505 km', () => {
      // Madrid: 40.4168, -3.7038
      // Barcelona: 41.3851, 2.1734
      const dist = haversineKm(40.4168, -3.7038, 41.3851, 2.1734);
      expect(dist).toBeCloseTo(505, 0); // ~505 km
    });

    it('calcula distancia corta 100m', () => {
      // 100m aprox = 0.001 grados latitud
      const dist = haversineKm(40.4168, -3.7038, 40.4178, -3.7038);
      expect(dist).toBeCloseTo(0.111, 1); // ~111m por 0.001°
    });

    it('es simétrico', () => {
      const d1 = haversineKm(40.4168, -3.7038, 41.3851, 2.1734);
      const d2 = haversineKm(41.3851, 2.1734, 40.4168, -3.7038);
      expect(d1).toBe(d2);
    });
  });

  describe('Filtros de validación de puntos GPS (isValidGPSPoint)', () => {
    // Constantes de referencia (no usadas directamente en tests, pero documentan los umbrales)
    // const { MIN_ACCURACY, MIN_DISTANCE_M, MAX_SPEED_RUNNING, MAX_SPEED_CYCLING } = GPS_FILTERS;

    it('descarta puntos con accuracy > 20m', () => {
      const point = { accuracy: 25, latitude: 40.4168, longitude: -3.7038, timestamp: Date.now() };
      expect(isValidGPSPoint(point, null, 'running')).toBe(false);
    });

    it('acepta puntos con accuracy <= 20m', () => {
      const point = { accuracy: 15, latitude: 40.4168, longitude: -3.7038, timestamp: Date.now() };
      expect(isValidGPSPoint(point, null, 'running')).toBe(true);
    });

    it('descarta micro-saltos < 3m en parado', () => {
      const previous = {
        latitude: 40.4168,
        longitude: -3.7038,
        accuracy: 5,
        timestamp: Date.now() - 1000,
      };
      // ~2m de distancia
      const point = { accuracy: 5, latitude: 40.416818, longitude: -3.7038, timestamp: Date.now() };
      expect(isValidGPSPoint(point, previous, 'running')).toBe(false);
    });

    it('acepta movimiento real > 3m', () => {
      const previous = {
        latitude: 40.4168,
        longitude: -3.7038,
        accuracy: 5,
        timestamp: Date.now() - 1000,
      };
      // ~10m de distancia
      const point = { accuracy: 5, latitude: 40.4169, longitude: -3.7038, timestamp: Date.now() };
      expect(isValidGPSPoint(point, previous, 'running')).toBe(true);
    });

    it('descarta velocidad imposible running > 12 m/s', () => {
      const previous = {
        latitude: 40.4168,
        longitude: -3.7038,
        accuracy: 5,
        timestamp: Date.now() - 1000,
      };
      const point = {
        accuracy: 5,
        latitude: 40.4175,
        longitude: -3.7038,
        speed: 15,
        timestamp: Date.now(),
      };
      expect(isValidGPSPoint(point, previous, 'running')).toBe(false);
    });

    it('acepta velocidad válida running <= 12 m/s', () => {
      const previous = {
        latitude: 40.4168,
        longitude: -3.7038,
        accuracy: 5,
        timestamp: Date.now() - 1000,
      };
      const point = {
        accuracy: 5,
        latitude: 40.4175,
        longitude: -3.7038,
        speed: 8,
        timestamp: Date.now(),
      };
      expect(isValidGPSPoint(point, previous, 'running')).toBe(true);
    });

    it('permite mayor velocidad en cycling (25 m/s)', () => {
      const previous = {
        latitude: 40.4168,
        longitude: -3.7038,
        accuracy: 5,
        timestamp: Date.now() - 1000,
      };
      const point = {
        accuracy: 5,
        latitude: 40.418,
        longitude: -3.7038,
        speed: 20,
        timestamp: Date.now(),
      };
      expect(isValidGPSPoint(point, previous, 'cycling')).toBe(true);
    });

    it('descarta velocidad imposible en cycling > 25 m/s', () => {
      const previous = {
        latitude: 40.4168,
        longitude: -3.7038,
        accuracy: 5,
        timestamp: Date.now() - 1000,
      };
      const point = {
        accuracy: 5,
        latitude: 40.42,
        longitude: -3.7038,
        speed: 30,
        timestamp: Date.now(),
      };
      expect(isValidGPSPoint(point, previous, 'cycling')).toBe(false);
    });

    it('sin previousPoint no aplica filtro de micro-saltos', () => {
      const point = { accuracy: 5, latitude: 40.416818, longitude: -3.7038, timestamp: Date.now() };
      expect(isValidGPSPoint(point, null, 'running')).toBe(true);
    });
  });
});
