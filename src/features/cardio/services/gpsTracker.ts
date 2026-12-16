import { Capacitor, registerPlugin } from '@capacitor/core';
import type { Location, WatcherOptions } from '@capacitor-community/background-geolocation';
import { haversineKm, isValidGPSPoint, type GPSPoint } from '@features/cardio/utils/gpsMath';

// Registrar el plugin de background geolocation (auto-registrado por Capacitor en nativo)
const BackgroundGeolocation = registerPlugin<{
  addWatcher: (
    options: WatcherOptions,
    callback: (position?: Location, error?: { code?: string; message?: string }) => void,
  ) => Promise<string>;
  removeWatcher: (options: { id: string }) => Promise<void>;
  openSettings: () => Promise<void>;
}>('BackgroundGeolocation', {
  web: () => ({
    addWatcher: async () => 'web-watcher-id',
    removeWatcher: async () => {},
    openSettings: async () => {},
  }),
});

/**
 * GPS Tracker Service para Cardio
 * - Usa @capacitor-community/background-geolocation (compatible con Capacitor 8)
 * - Fórmula Haversine en km + filtros anti-ruido (en gpsMath.ts)
 * - Persiste estado en localStorage para sobrevivir suspensión WebView/background
 * - Nunca rompe el cronómetro ni el guardado si falla el GPS o se deniegan permisos
 */

export interface GPSSessionState {
  isActive: boolean;
  points: GPSPoint[];
  totalDistanceKm: number;
  lastValidPoint: GPSPoint | null;
  startedAt: string; // ISO
  lastUpdateAt: string; // ISO
}

const STORAGE_KEY = 'gymlog_gps_session';
// Constantes usadas internamente por isValidGPSPoint
// const { MIN_ACCURACY, MIN_DISTANCE_M, MAX_SPEED_RUNNING, MAX_SPEED_CYCLING } = GPS_FILTERS;

class GPSTracker {
  private watcherId: string | null = null;
  private isInitialized = false;
  private listeners: Set<(state: GPSSessionState) => void> = new Set();
  private currentState: GPSSessionState = this.getInitialState();
  private _activityType: string = 'running';

  private getInitialState(): GPSSessionState {
    return {
      isActive: false,
      points: [],
      totalDistanceKm: 0,
      lastValidPoint: null,
      startedAt: '',
      lastUpdateAt: '',
    };
  }

  /**
   * Inicializa el plugin de geolocalización en background
   */
  async initialize(): Promise<boolean> {
    if (this.isInitialized) return true;
    if (!Capacitor.isNativePlatform()) {
      // En web/PWA no hay background geolocation nativo
      return false;
    }

    try {
      // El plugin se registra automáticamente con Capacitor
      this.isInitialized = true;

      // Restaurar sesión persistida si existe
      this.restorePersistedSession();

      return true;
    } catch (error) {
      console.error('[GPSTracker] Error inicializando:', error);
      return false;
    }
  }

  /**
   * Inicia el rastreo GPS para una sesión
   * @param activityType Tipo de actividad para filtro de velocidad
   * @param backgroundTitle Título de la notificación foreground service (traducido)
   * @param backgroundMessage Mensaje de la notificación foreground service (traducido)
   */
  async start(
    activityType: string,
    backgroundTitle: string = 'GymLog - Rastreo GPS',
    backgroundMessage: string = 'Registrando tu ruta de cardio',
  ): Promise<boolean> {
    if (!Capacitor.isNativePlatform()) return false;
    if (!this.isInitialized) {
      const initialized = await this.initialize();
      if (!initialized) return false;
    }

    try {
      this.setActivityType(activityType);

      this.currentState = {
        isActive: true,
        points: [],
        totalDistanceKm: 0,
        lastValidPoint: null,
        startedAt: new Date().toISOString(),
        lastUpdateAt: new Date().toISOString(),
      };

      const options: WatcherOptions = {
        backgroundTitle,
        backgroundMessage,
        distanceFilter: 5, // metros
        stale: false,
        requestPermissions: true,
      };

      this.watcherId = await BackgroundGeolocation.addWatcher(options, this.onLocation.bind(this));

      this.persistSession();
      this.notifyListeners();
      return true;
    } catch (error) {
      console.error('[GPSTracker] Error iniciando:', error);
      this.currentState.isActive = false;
      this.notifyListeners();
      return false;
    }
  }

  /**
   * Maneja actualizaciones de ubicación del plugin nativo
   */
  private onLocation(position?: Location, error?: { code?: string; message?: string }): void {
    if (error) {
      console.error('[GPSTracker] Error de ubicación:', error.message);
      if (error.code === 'PERMISSION_DENIED') {
        this.updateGPSStatus('unavailable');
      }
      return;
    }

    if (!position || !this.currentState.isActive) return;

    const point: GPSPoint = {
      latitude: position.latitude,
      longitude: position.longitude,
      accuracy: position.accuracy ?? 999,
      speed: position.speed ?? undefined,
      timestamp: position.time ?? Date.now(),
    };

    const activityType = this.inferActivityType();

    if (isValidGPSPoint(point, this.currentState.lastValidPoint, activityType)) {
      let incrementalKm = 0;
      if (this.currentState.lastValidPoint) {
        incrementalKm = haversineKm(
          this.currentState.lastValidPoint.latitude,
          this.currentState.lastValidPoint.longitude,
          point.latitude,
          point.longitude,
        );
      }

      this.currentState.points.push(point);
      this.currentState.totalDistanceKm += incrementalKm;
      this.currentState.lastValidPoint = point;
      this.currentState.lastUpdateAt = new Date().toISOString();

      this.persistSession();
      this.notifyListeners();
    }
  }

  /**
   * Infiere el tipo de actividad para filtro de velocidad
   */
  private inferActivityType(): 'running' | 'cycling' | 'walking' | 'other' {
    const type = this.getActivityType();
    if (type === 'cycling') return 'cycling';
    if (type === 'walking') return 'walking';
    return 'running';
  }

  setActivityType(type: string): void {
    this._activityType = type;
  }

  private getActivityType(): string {
    return this._activityType ?? 'running';
  }

  /**
   * Pausa el rastreo GPS (mantiene distancia acumulada)
   */
  async pause(): Promise<void> {
    if (!this.currentState.isActive || !this.watcherId) return;

    try {
      await BackgroundGeolocation.removeWatcher({ id: this.watcherId });
      this.watcherId = null;
      this.currentState.isActive = false;
      this.currentState.lastUpdateAt = new Date().toISOString();
      this.persistSession();
      this.notifyListeners();
    } catch (error) {
      console.error('[GPSTracker] Error pausando:', error);
    }
  }

  /**
   * Reanuda el rastreo GPS
   */
  async resume(
    backgroundTitle: string = 'GymLog - Rastreo GPS',
    backgroundMessage: string = 'Registrando tu ruta de cardio',
  ): Promise<boolean> {
    if (this.currentState.isActive) return true;

    try {
      const options: WatcherOptions = {
        backgroundTitle,
        backgroundMessage,
        distanceFilter: 5,
        stale: false,
        requestPermissions: true,
      };

      this.watcherId = await BackgroundGeolocation.addWatcher(options, this.onLocation.bind(this));
      this.currentState.isActive = true;
      this.currentState.lastUpdateAt = new Date().toISOString();
      this.persistSession();
      this.notifyListeners();
      return true;
    } catch (error) {
      console.error('[GPSTracker] Error reanudando:', error);
      return false;
    }
  }

  /**
   * Detiene el rastreo GPS y devuelve la distancia total en km
   */
  async stop(): Promise<number> {
    const distance = this.currentState.totalDistanceKm;

    try {
      if (this.watcherId) {
        await BackgroundGeolocation.removeWatcher({ id: this.watcherId });
        this.watcherId = null;
      }
    } catch (error) {
      console.error('[GPSTracker] Error deteniendo:', error);
    }

    this.currentState = this.getInitialState();
    this.clearPersistedSession();
    this.notifyListeners();

    return distance;
  }

  /**
   * Obtiene el estado actual del rastreo
   */
  getState(): GPSSessionState {
    return { ...this.currentState };
  }

  /**
   * Suscribe a cambios de estado
   */
  subscribe(listener: (state: GPSSessionState) => void): () => void {
    this.listeners.add(listener);
    return () => this.listeners.delete(listener);
  }

  private notifyListeners(): void {
    const state = this.getState();
    this.listeners.forEach((listener) => listener(state));
  }

  /**
   * Persiste la sesión en localStorage para sobrevivir suspensión
   */
  private persistSession(): void {
    try {
      const data = {
        ...this.currentState,
        points: this.currentState.points.slice(-100),
      };
      localStorage.setItem(STORAGE_KEY, JSON.stringify(data));
    } catch (error) {
      console.error('[GPSTracker] Error persistiendo:', error);
    }
  }

  /**
   * Restaura la sesión persistida
   */
  private restorePersistedSession(): void {
    try {
      const stored = localStorage.getItem(STORAGE_KEY);
      if (!stored) return;

      const data = JSON.parse(stored) as GPSSessionState;

      const startedAt = new Date(data.startedAt).getTime();
      const now = Date.now();
      if (now - startedAt > 24 * 60 * 60 * 1000) {
        this.clearPersistedSession();
        return;
      }

      if (data.isActive && data.points.length > 0) {
        this.currentState = {
          ...data,
          isActive: false,
          lastUpdateAt: new Date().toISOString(),
        };
        this.notifyListeners();
      }
    } catch (error) {
      console.error('[GPSTracker] Error restaurando:', error);
      this.clearPersistedSession();
    }
  }

  /**
   * Limpia la sesión persistida
   */
  private clearPersistedSession(): void {
    try {
      localStorage.removeItem(STORAGE_KEY);
    } catch (error) {
      console.error('[GPSTracker] Error limpiando:', error);
    }
  }

  /**
   * Verifica si hay una sesión GPS recuperable (para UI)
   */
  hasRecoverableSession(): boolean {
    try {
      const stored = localStorage.getItem(STORAGE_KEY);
      if (!stored) return false;
      const data = JSON.parse(stored) as GPSSessionState;
      return data.isActive && data.points.length > 0 && data.totalDistanceKm > 0;
    } catch {
      return false;
    }
  }

  /**
   * Limpia todo (para logout, etc.)
   */
  destroy(): void {
    this.listeners.clear();
    this.clearPersistedSession();
    this.currentState = this.getInitialState();
  }

  // Helper para actualizar estado GPS desde CardioPage
  updateGPSStatus(_status: 'active' | 'searching' | 'unavailable' | 'idle'): void {
    // El estado se maneja en CardioPage via store
  }
}

// Singleton
export const gpsTracker = new GPSTracker();
