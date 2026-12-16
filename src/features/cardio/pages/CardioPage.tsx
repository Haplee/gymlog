import { useEffect, useCallback, useMemo, useState } from 'react';
import { useNavigate } from 'react-router';
import { useTranslation } from 'react-i18next';
import { m } from 'framer-motion';
import { useAuthStore } from '@features/auth/stores/authStore';
import { Layout } from '@app/components/Layout';
import {
  useCardioStore,
  CARDIO_LABELS,
  CARDIO_SHORT_LABELS,
  type CardioType,
} from '@features/cardio/stores/cardioStore';
import { CardioTypeIcon } from '@shared/components/CardioIcons';
import { impact, ImpactStyle } from '@shared/lib/haptics';
import { SectionHeader, Skeleton } from '@shared/components/ui';
import { formatDuration } from '@shared/lib/duration';
import { formatDistanceKm } from '@shared/lib/distance';
import { totalCardioDurationSeconds } from '@features/cardio/utils/kpis';
import { devError } from '@shared/lib/devtools';
import { ActiveSessionCard } from '@features/cardio/components/ActiveSessionCard';
import { SessionHistoryItem } from '@features/cardio/components/SessionHistoryItem';
import { gpsTracker } from '@features/cardio/services/gpsTracker';
import { Satellite } from '@shared/components/icons';
import { useWearableDaily } from '@features/wearables/hooks/useWearableConnections';
import { startOfDay, endOfDay, isWithinInterval } from 'date-fns';

const MAIN_CARDIO_TYPES: CardioType[] = ['running', 'cycling', 'swimming', 'other', 'jump_rope'];

export function CardioPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const user = useAuthStore((s) => s.user);
  const isActive = useCardioStore((s) => s.isActive);
  const activeType = useCardioStore((s) => s.activeType);
  const startedAt = useCardioStore((s) => s.startedAt);
  const sessions = useCardioStore((s) => s.sessions);
  const startSession = useCardioStore((s) => s.startSession);
  const deleteSession = useCardioStore((s) => s.deleteSession);
  const syncFromRemote = useCardioStore((s) => s.syncFromRemote);
  // GPS state & actions
  const isGPSTracking = useCardioStore((s) => s.isGPSTracking);
  const setGPSTracking = useCardioStore((s) => s.setGPSTracking);
  const updateGPSDistance = useCardioStore((s) => s.updateGPSDistance);
  const updateGPSStatus = useCardioStore((s) => s.updateGPSStatus);

  // Wearable daily data for KPI distance (max of cardio sessions + wearable)
  const { data: wearableDaily } = useWearableDaily(7);

  const [isLoading, setIsLoading] = useState(true);
  const [gpsInitialized, setGpsInitialized] = useState(false);

  useEffect(() => {
    if (!user) {
      navigate('/login');
      return;
    }
    let cancelled = false;
    void syncFromRemote(user.id)
      .catch((error: unknown) => {
        devError('[CardioPage] sync error:', error);
      })
      .finally(() => {
        if (!cancelled) setIsLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [user, navigate, syncFromRemote]);

  // Initialize GPS tracker on mount
  useEffect(() => {
    let cancelled = false;
    const initGPS = async () => {
      const initialized = await gpsTracker.initialize();
      if (!cancelled && initialized) {
        setGpsInitialized(true);
        // Subscribe to GPS updates
        const unsubscribe = gpsTracker.subscribe((state) => {
          updateGPSDistance(state.totalDistanceKm);
          if (state.isActive) {
            updateGPSStatus(state.lastValidPoint ? 'active' : 'searching');
          } else if (state.totalDistanceKm > 0) {
            updateGPSStatus('unavailable');
          }
        });
        return unsubscribe;
      }
      if (!cancelled) {
        setGpsInitialized(true);
      }
    };
    const unsubscribePromise = initGPS();
    return () => {
      cancelled = true;
      unsubscribePromise.then((unsub) => unsub?.());
    };
  }, [updateGPSDistance, updateGPSStatus]);

  // Sync GPS state with store when session starts/stops
  // No reacciona a isGPSTracking (toggle GPS) para evitar que el efecto
  // apague el GPS al activar el toggle sin sesión (bug B4).
  // El arranque de GPS lo maneja handleStart; la limpieza al terminar,
  // ActiveSessionCard.handleSave.
  useEffect(() => {
    if (isActive && activeType && gpsInitialized) {
      // Session started - GPS start delegated to handleStart based on isGPSTracking
    }
  }, [isActive, activeType, gpsInitialized]);

  const handleStart = useCallback(
    (type: CardioType) => {
      if (isActive) return;
      startSession(type);
      void impact(ImpactStyle.Medium);

      // If GPS tracking is enabled, start GPS tracker with translated strings for foreground service
      if (isGPSTracking) {
        gpsTracker
          .start(
            type,
            t('cardio.gps_track_route'), // backgroundTitle
            t('cardio.gps_track_route_help'), // backgroundMessage
          )
          .then((started) => {
            if (!started) {
              // GPS failed to start, update status
              updateGPSStatus('unavailable');
              setGPSTracking(false);
            } else {
              updateGPSStatus('searching');
              updateGPSDistance(0);
            }
          });
      }
    },
    [isActive, startSession, isGPSTracking, updateGPSDistance, updateGPSStatus, setGPSTracking, t],
  );

  // KPI time: use useState + useEffect with interval to avoid impure Date.now() in render
  const [currentTime, setCurrentTime] = useState(() => {
    if (!isActive || !startedAt) return 0;
    return Date.now() - new Date(startedAt).getTime();
  });

  useEffect(() => {
    if (!isActive || !startedAt) {
      return;
    }
    const start = new Date(startedAt).getTime();
    const update = () => setCurrentTime(Date.now() - start);
    const id = setInterval(update, 1000);
    update(); // initial sync
    return () => clearInterval(id);
  }, [isActive, startedAt]);

  const currentTimeFormatted = useMemo(() => {
    if (currentTime === 0) return '0:00';
    const total = currentTime;
    const mins = Math.floor(total / 60000);
    const secs = Math.floor((total % 60000) / 1000);
    return `${mins}:${secs.toString().padStart(2, '0')}`;
  }, [currentTime]);

  // KPI Distance: max of today's cardio sessions distance and wearable daily distance
  const today = new Date();
  const todayStart = startOfDay(today);
  const todayEnd = endOfDay(today);

  const todaysCardioDistanceKm = useMemo(() => {
    return sessions
      .filter((s) => isWithinInterval(new Date(s.startedAt), { start: todayStart, end: todayEnd }))
      .reduce((sum, s) => sum + (s.distance ?? 0), 0);
  }, [sessions]);

  const todaysWearableDistanceKm = useMemo(() => {
    if (!wearableDaily) return 0;
    const todayStr = todayStart.toISOString().split('T')[0];
    const todayEntry = wearableDaily.find((d) => d.date === todayStr);
    return todayEntry?.distance_km ?? 0;
  }, [wearableDaily]);

  const kpiDistanceKm = Math.max(todaysCardioDistanceKm, todaysWearableDistanceKm);

  return (
    <Layout>
      {/* Fila KPI: SESIONES / TIEMPO / DISTANCIA sin tarjeta */}
      <div className="mb-4 grid grid-cols-3 gap-2 text-center">
        <div className="flex flex-col items-center gap-1 px-2 py-2 rounded-md bg-surface border border-line">
          <span className="label-caps text-[10px] text-fg-subtle">{t('cardio.kpi_sessions')}</span>
          <span className="font-display font-bold text-lg text-fg tabular-nums">
            {sessions.length}
          </span>
        </div>
        <div className="flex flex-col items-center gap-1 px-2 py-2 rounded-md bg-surface border border-line">
          <span className="label-caps text-[10px] text-fg-subtle">{t('cardio.kpi_time')}</span>
          <span className="font-display font-bold text-lg text-fg tabular-nums">
            {isActive ? currentTimeFormatted : formatDuration(totalCardioDurationSeconds(sessions))}
          </span>
        </div>
        <div className="flex flex-col items-center gap-1 px-2 py-2 rounded-md bg-surface border border-line">
          <span className="label-caps text-[10px] text-fg-subtle">{t('cardio.kpi_distance')}</span>
          <span className="font-display font-bold text-lg text-fg tabular-nums">
            {formatDistanceKm(kpiDistanceKm)}
          </span>
        </div>
      </div>

      {/* 5 tipos principales en fila (mockup): CORRER·BICI·NADAR·MONTAÑA·HIIT */}
      <m.div initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} className="mb-6">
        <SectionHeader
          title={isActive ? t('cardio.recording') : t('cardio.pick_activity')}
          subtitle={
            isActive && activeType ? CARDIO_LABELS[activeType] : t('cardio.pick_activity_help')
          }
        />

        {/* GPS Toggle - solo cuando no hay sesión activa */}
        {!isActive && gpsInitialized && (
          <div className="mb-4 flex items-center gap-3 p-3 rounded-card bg-surface border border-line">
            <div className="flex-1 min-w-0">
              <div className="label-caps text-fg">{t('cardio.gps_track_route')}</div>
              <div className="text-xs text-fg-subtle">{t('cardio.gps_track_route_help')}</div>
            </div>
            <button
              type="button"
              onClick={() => {
                const newValue = !isGPSTracking;
                setGPSTracking(newValue);
                if (!newValue) {
                  // Si se apaga, resetear distancia GPS
                  updateGPSDistance(0);
                  updateGPSStatus('idle');
                }
                void impact(ImpactStyle.Light);
              }}
              disabled={isActive}
              aria-pressed={isGPSTracking}
              aria-label={t('cardio.gps_track_route')}
              className={`relative flex h-8 w-14 items-center rounded-full border-2 transition-colors ${
                isGPSTracking ? 'border-accent bg-accent' : 'border-line bg-surface-2'
              } disabled:opacity-50`}
            >
              <span
                className={`absolute left-1 top-1/2 -translate-y-1/2 h-6 w-6 rounded-full bg-white shadow transition-transform ${
                  isGPSTracking ? 'translate-x-6' : 'translate-x-0'
                }`}
              >
                {isGPSTracking ? (
                  <Satellite className="w-4 h-4 text-accent" />
                ) : (
                  <Satellite className="w-4 h-4 text-fg-muted opacity-50" />
                )}
              </span>
            </button>
          </div>
        )}

        <div className="grid grid-cols-5 gap-x-2 gap-y-4">
          {MAIN_CARDIO_TYPES.map((type) => {
            const selected = isActive && activeType === type;
            return (
              <button
                type="button"
                key={type}
                onClick={() => handleStart(type)}
                disabled={isActive && !selected}
                aria-label={t('cardio.start_type', { type: CARDIO_LABELS[type] })}
                aria-pressed={selected}
                className="flex min-w-0 flex-col items-center gap-2 disabled:opacity-40 transition-transform active:scale-95"
              >
                <span
                  className={`flex h-14 w-14 items-center justify-center rounded-md border transition-colors ${
                    selected
                      ? 'border-accent bg-transparent text-accent'
                      : 'border-transparent bg-surface-2 text-fg-muted'
                  }`}
                >
                  <CardioTypeIcon type={type} className="w-7 h-7" />
                </span>
                <span
                  className={`label-caps w-full text-center leading-tight ${
                    selected ? 'text-accent' : 'text-fg-subtle'
                  }`}
                >
                  {CARDIO_SHORT_LABELS[type]}
                </span>
              </button>
            );
          })}
        </div>
      </m.div>

      <ActiveSessionCard userId={user?.id ?? null} />

      {sessions.length > 0 && (
        <m.div initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }}>
          <SectionHeader title={t('cardio.recent_activity')} />
          <div>
            {sessions.slice(0, 20).map((session) => (
              <SessionHistoryItem
                key={session.id}
                session={session}
                onDelete={() => void deleteSession(session.id, user?.id ?? null)}
              />
            ))}
          </div>
        </m.div>
      )}

      {isLoading && sessions.length === 0 && (
        <div className="space-y-2" aria-busy="true" aria-label={t('common.loading')}>
          <Skeleton lines={3} />
        </div>
      )}

      {!isLoading && sessions.length === 0 && !isActive && (
        <div className="text-center py-12 text-sm text-fg-subtle">{t('cardio.first_session')}</div>
      )}
    </Layout>
  );
}
