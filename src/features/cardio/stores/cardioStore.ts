import { create } from 'zustand';
import { persist, createJSONStorage } from 'zustand/middleware';
import { createThrottledLocalStorage } from '@shared/lib/throttledStorage';
import { supabase } from '@shared/lib/supabase';
import { devError, devWarn } from '@shared/lib/devtools';

export type CardioType =
  'running' | 'cycling' | 'rowing' | 'swimming' | 'elliptical' | 'walking' | 'jump_rope' | 'other';

/**
 * Etiquetas cortas para la fila de tipos: con los nombres largos, «BICICLETA»,
 * «CAMINATA» y «NATACIÓN» se tocaban entre sí bajo baldosas de 56 px (visto en
 * el emulador). El nombre completo se sigue usando en el historial.
 */
export const CARDIO_SHORT_LABELS: Record<CardioType, string> = {
  running: 'Correr',
  cycling: 'Bici',
  rowing: 'Remo',
  swimming: 'Nadar',
  elliptical: 'Elípt.',
  walking: 'Andar',
  jump_rope: 'Cuerda',
  other: 'Otro',
};

export const CARDIO_LABELS: Record<CardioType, string> = {
  running: 'Correr',
  cycling: 'Bicicleta',
  rowing: 'Remo',
  swimming: 'Natación',
  elliptical: 'Elíptica',
  walking: 'Caminata',
  jump_rope: 'Cuerda',
  other: 'Otro',
};

/**
 * Normaliza un timestamp ISO a milisegundos. Postgres (`timestamptz`) suele
 * devolver `+00:00` mientras que el resto de la app serializa con `Z`; comparar
 * las cadenas crudas trata el mismo instante como dos sesiones distintas.
 * Devuelve 0 si el valor no es parseable para no romper el orden.
 */
export function normalizeTimestampToMs(ts: string): number {
  const ms = Date.parse(ts);
  return Number.isNaN(ms) ? 0 : ms;
}

export interface CardioSession {
  id: string;
  type: CardioType;
  startedAt: string;
  duration: number;
  distance?: number;
  calories?: number;
  notes?: string;
  pendingSync?: boolean;
  // Importado de wearables (Health Connect / HealthKit)
  avgHr?: number;
  maxHr?: number;
  source?: string;
  // Origen de la distancia: 'gps_app' (nativo), 'health_connect' (wearable), 'manual' (usuario), null (sin distancia)
  distance_source?: 'gps_app' | 'health_connect' | 'manual' | null;
}

interface CardioState {
  isActive: boolean;
  isPaused: boolean;
  activeType: CardioType | null;
  startedAt: string | null;
  pausedAt: string | null;
  pausedDuration: number;
  sessions: CardioSession[];
  /**
   * IDs de sesiones borradas en local cuyo DELETE remoto aún no se confirmó.
   * Sobreviven al reinicio y se reintentan en `syncFromRemote`; mientras
   * estén aquí, la fila remota no puede resucitar en el merge.
   */
  pendingDeletes: string[];

  // GPS Tracking state
  isGPSTracking: boolean;
  gpsDistanceKm: number;
  gpsStatus: 'active' | 'searching' | 'unavailable' | 'idle';

  startSession: (type: CardioType) => void;
  pauseSession: () => void;
  resumeSession: () => void;
  stopSession: (
    userId: string | null | undefined,
    extras?: {
      distance?: number;
      calories?: number;
      notes?: string;
      distance_source?: 'gps_app' | 'health_connect' | 'manual' | null;
    },
  ) => Promise<CardioSession | null>;
  discardSession: () => void;
  deleteSession: (id: string, userId?: string | null) => Promise<void>;
  syncFromRemote: (userId: string) => Promise<void>;
  /** Vacía sesiones y sesión en curso sin tocar el servidor. */
  clearLocal: () => void;
  getElapsed: () => number;
  /** Igual que getElapsed pero en ms, para el cronómetro con décimas. */
  getElapsedMs: () => number;
  // GPS actions
  setGPSTracking: (enabled: boolean) => void;
  updateGPSDistance: (distanceKm: number) => void;
  updateGPSStatus: (status: 'active' | 'searching' | 'unavailable' | 'idle') => void;
  resetGPS: () => void;
}

/**
 * Estado persistido. Las versiones intermedias guardaban el tombstone dentro
 * de la sesión (`pendingDelete`), así que se admite al leer.
 */
type PersistedCardioState = Omit<Partial<CardioState>, 'sessions'> & {
  sessions?: (CardioSession & { pendingDelete?: boolean })[];
};

// Evita pushes duplicados si syncFromRemote se invoca concurrentemente
// (p.ej. doble navegación rápida): sin este guard, ambas llamadas leen las
// mismas sesiones pendientes y las insertan dos veces en Supabase.
let syncInFlight = false;

export const useCardioStore = create<CardioState>()(
  persist(
    (set, get) => ({
      isActive: false,
      isPaused: false,
      activeType: null,
      startedAt: null,
      pausedAt: null,
      pausedDuration: 0,
      sessions: [],
      pendingDeletes: [],
      // GPS state
      isGPSTracking: false,
      gpsDistanceKm: 0,
      gpsStatus: 'idle',

      startSession: (type) => {
        set({
          isActive: true,
          isPaused: false,
          activeType: type,
          startedAt: new Date().toISOString(),
          pausedAt: null,
          pausedDuration: 0,
        });
      },

      pauseSession: () => {
        if (!get().isActive || get().isPaused) return;
        set({ isPaused: true, pausedAt: new Date().toISOString() });
      },

      resumeSession: () => {
        const { isPaused, pausedAt, pausedDuration } = get();
        if (!isPaused || !pausedAt) return;
        const extra = Math.floor((Date.now() - new Date(pausedAt).getTime()) / 1000);
        set({ isPaused: false, pausedAt: null, pausedDuration: pausedDuration + extra });
      },

      stopSession: async (userId, extras = {}) => {
        const { isActive, activeType, startedAt } = get();
        if (!isActive || !activeType || !startedAt) return null;

        const elapsed = get().getElapsed();
        if (elapsed < 5) {
          get().discardSession();
          return null;
        }

        const session: CardioSession = {
          id: crypto.randomUUID(),
          type: activeType,
          startedAt,
          duration: elapsed,
          ...extras,
        };

        if (userId) {
          const { data, error } = await supabase
            .from('cardio_sessions')
            .upsert(
              {
                user_id: userId,
                type: session.type,
                started_at: session.startedAt,
                duration: session.duration,
                distance: session.distance ?? null,
                calories: session.calories ?? null,
                notes: session.notes ?? null,
                distance_source: session.distance_source ?? null,
              },
              { onConflict: 'user_id,started_at' },
            )
            .select('id')
            .single();
          if (!error && data?.id) {
            session.id = data.id;
            session.pendingSync = false;
          } else {
            session.pendingSync = true;
            if (error) devError('[CardioStore] insert failed:', error.message);
          }
        } else {
          session.pendingSync = true;
        }

        set((state) => ({
          sessions: [session, ...state.sessions].slice(0, 100),
          isActive: false,
          isPaused: false,
          activeType: null,
          startedAt: null,
          pausedAt: null,
          pausedDuration: 0,
        }));

        return session;
      },

      discardSession: () => {
        set({
          isActive: false,
          isPaused: false,
          activeType: null,
          startedAt: null,
          pausedAt: null,
          pausedDuration: 0,
        });
      },

      clearLocal: () => {
        set({
          isActive: false,
          isPaused: false,
          activeType: null,
          startedAt: null,
          pausedAt: null,
          pausedDuration: 0,
          sessions: [],
          pendingDeletes: [],
        });
      },

      deleteSession: async (id, userId) => {
        // Fuera de `sessions` en el acto: la UI y las estadísticas no deben
        // ver una sesión borrada, aunque el DELETE remoto falle.
        set((state) => ({
          sessions: state.sessions.filter((s) => s.id !== id),
          pendingDeletes: state.pendingDeletes.includes(id)
            ? state.pendingDeletes
            : [...state.pendingDeletes, id],
        }));

        // Sin usuario no se puede borrar en remoto ahora, pero el tombstone se
        // queda: la próxima sync lo reintenta con la sesión ya iniciada.
        if (!userId) return;

        const { error } = await supabase.from('cardio_sessions').delete().eq('id', id);
        if (error) {
          // El tombstone se conserva para reintentar; si se descartara, la
          // fila remota volvería a entrar en el siguiente merge.
          devError('[CardioStore] delete failed:', error.message);
          return;
        }
        set((state) => ({ pendingDeletes: state.pendingDeletes.filter((p) => p !== id) }));
      },

      syncFromRemote: async (userId) => {
        if (syncInFlight) return;
        syncInFlight = true;
        try {
          // Reintenta los borrados que quedaron pendientes. Si se descartara el
          // tombstone sin reintentar, la fila seguiría en el servidor y el
          // merge de abajo la devolvería a la lista.
          const tombstones = get().pendingDeletes;
          if (tombstones.length > 0) {
            const failed: string[] = [];
            for (const id of tombstones) {
              const { error: delError } = await supabase
                .from('cardio_sessions')
                .delete()
                .eq('id', id);
              if (delError) {
                devError('[CardioStore] retry delete failed:', delError.message);
                failed.push(id);
              }
            }
            set((state) => ({
              // Conserva los que fallaron y los añadidos durante la sync.
              pendingDeletes: state.pendingDeletes.filter(
                (id) => !tombstones.includes(id) || failed.includes(id),
              ),
            }));
          }

          const { data, error } = await supabase
            .from('cardio_sessions')
            .select(
              'id, type, started_at, duration, distance, calories, notes, avg_hr, max_hr, source, distance_source',
            )
            .eq('user_id', userId)
            .order('started_at', { ascending: false })
            .limit(200);
          if (error) {
            devError('[CardioStore] syncFromRemote failed:', error.message);
            return;
          }
          const remote: CardioSession[] = (data || []).map((r) => ({
            id: r.id,
            type: r.type as CardioType,
            startedAt: r.started_at,
            duration: r.duration,
            distance: r.distance ?? undefined,
            calories: r.calories ?? undefined,
            notes: r.notes ?? undefined,
            avgHr: r.avg_hr ?? undefined,
            maxHr: r.max_hr ?? undefined,
            source: r.source ?? undefined,
            distance_source: r.distance_source ?? undefined,
            pendingSync: false,
          }));

          // Sube SOLO lo que nunca llegó al servidor.
          //
          // Antes también se subía cualquier sesión local ausente del remoto, y
          // eso resucita los borrados: una sesión eliminada en Supabase (o en
          // otro dispositivo) volvía a insertarse en la siguiente sync, encima
          // como 'manual' porque el upsert de abajo no manda source ni
          // external_id. Pasó de verdad con una sesión de gimnasio
          // reclasificada: reaparecía en el historial como cardio "otro"
          // duplicado, una y otra vez.
          //
          // `pendingSync` distingue los dos casos sin ambigüedad: stopSession lo
          // pone a false solo cuando Supabase devolvió el id. Una sesión con
          // false que ya no está en remoto se borró allí, y lo correcto es
          // dejarla morir — el merge de abajo la quita del estado local.
          const pending = get().sessions.filter((s) => s.pendingSync === true);
          const stillPending: CardioSession[] = [];
          if (pending.length > 0) {
            const { data: inserted, error: pushErr } = await supabase
              .from('cardio_sessions')
              .upsert(
                pending.map((s) => ({
                  user_id: userId,
                  type: s.type,
                  started_at: s.startedAt,
                  duration: s.duration,
                  distance: s.distance ?? null,
                  calories: s.calories ?? null,
                  notes: s.notes ?? null,
                  distance_source: s.distance_source ?? null,
                })),
                { onConflict: 'user_id,started_at' },
              )
              .select('id, type, started_at, duration, distance, calories, notes');
            if (!pushErr && inserted && inserted.length > 0) {
              inserted.forEach((r) =>
                remote.unshift({
                  id: r.id,
                  type: r.type as CardioType,
                  startedAt: r.started_at,
                  duration: r.duration,
                  distance: r.distance ?? undefined,
                  calories: r.calories ?? undefined,
                  notes: r.notes ?? undefined,
                  pendingSync: false,
                }),
              );
            } else {
              // Keep pending sessions for next retry
              pending.forEach((p) => stillPending.push({ ...p, pendingSync: true }));
              if (pushErr) devError('[CardioStore] push pending failed:', pushErr.message);
              else if (!inserted || inserted.length === 0)
                devWarn('[CardioStore] push returned no rows — keeping sessions as pending');
            }
          }

          // Un tombstone que sigue pendiente no puede volver desde el remoto,
          // ni siquiera si el reintento de borrado falló otra vez. El borrado se
          // identifica por id (UUID): el formato del timestamp no interviene.
          const tombstoned = new Set([...tombstones, ...get().pendingDeletes]);
          const visibleRemote = remote.filter((s) => !tombstoned.has(s.id));

          // Deduplica por instante, no por cadena: un push cuya respuesta se
          // perdió deja la copia local y la remota con el mismo `started_at`
          // pero distinto offset (`Z` vs `+00:00`). La remota gana.
          const remoteInstants = new Set(
            visibleRemote.map((s) => normalizeTimestampToMs(s.startedAt)),
          );
          const pendingUnique = stillPending.filter(
            (s) => !remoteInstants.has(normalizeTimestampToMs(s.startedAt)),
          );
          const seenInstants = new Set<number>();
          const merged = [...pendingUnique, ...visibleRemote]
            .filter((s) => {
              const instant = normalizeTimestampToMs(s.startedAt);
              if (seenInstants.has(instant)) return false;
              seenInstants.add(instant);
              return true;
            })
            .sort(
              (a, b) => normalizeTimestampToMs(b.startedAt) - normalizeTimestampToMs(a.startedAt),
            );
          set({ sessions: merged });
        } finally {
          syncInFlight = false;
        }
      },

      // GPS Actions
      setGPSTracking: (enabled: boolean) => {
        set({ isGPSTracking: enabled });
        if (!enabled) {
          set({ gpsStatus: 'idle' });
        }
      },

      updateGPSDistance: (distanceKm: number) => {
        set({ gpsDistanceKm: distanceKm });
      },

      updateGPSStatus: (status: 'active' | 'searching' | 'unavailable' | 'idle') => {
        set({ gpsStatus: status });
      },

      resetGPS: () => {
        set({ isGPSTracking: false, gpsDistanceKm: 0, gpsStatus: 'idle' });
      },

      getElapsed: () => Math.floor(get().getElapsedMs() / 1000),

      // `pausedDuration` se guarda en segundos enteros (ver resumeSession), de
      // ahí el * 1000 al restarlo de un total en milisegundos.
      getElapsedMs: () => {
        const { startedAt, pausedAt, pausedDuration, isPaused } = get();
        if (!startedAt) return 0;
        const total = Date.now() - new Date(startedAt).getTime();
        const paused =
          isPaused && pausedAt
            ? pausedDuration * 1000 + (Date.now() - new Date(pausedAt).getTime())
            : pausedDuration * 1000;
        return Math.max(0, total - paused);
      },
    }),
    {
      name: 'gymlog-cardio',
      // Agrupado: el payload persistido llega a 100 sesiones, y `syncFromRemote`
      // lo reescribe entero en cada merge.
      storage: createJSONStorage(() => createThrottledLocalStorage()),
      partialize: (s) => ({
        isActive: s.isActive,
        isPaused: s.isPaused,
        activeType: s.activeType,
        startedAt: s.startedAt,
        pausedAt: s.pausedAt,
        pausedDuration: s.pausedDuration,
        sessions: s.sessions,
        pendingDeletes: s.pendingDeletes,
      }),
      /**
       * Versiones intermedias guardaban el tombstone dentro de la sesión
       * (`pendingDelete`). Al rehidratar se mueve a `pendingDeletes` para que
       * la sesión desaparezca de la UI y el borrado se reintente.
       */
      merge: (persisted, current) => {
        // `Omit` de `sessions` evita que la intersección colapse al tipo
        // `CardioSession[]` y pierda el campo legacy `pendingDelete`.
        const saved = (persisted ?? {}) as PersistedCardioState;
        const sessions = saved.sessions ?? [];
        const legacy = sessions.filter((s) => s.pendingDelete).map((s) => s.id);
        return {
          ...current,
          ...saved,
          sessions: sessions.filter((s) => !s.pendingDelete),
          pendingDeletes: [...new Set([...(saved.pendingDeletes ?? []), ...legacy])],
        };
      },
    },
  ),
);
