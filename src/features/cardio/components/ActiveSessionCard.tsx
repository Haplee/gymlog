import { useCallback, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { m } from 'framer-motion';
import { useCardioStore, CARDIO_LABELS } from '@features/cardio/stores/cardioStore';
import { CardioTypeIcon } from '@shared/components/CardioIcons';
import { impact, notificationHaptic, ImpactStyle, NotificationType } from '@shared/lib/haptics';
import { formatSeconds } from '@shared/lib/duration';
import { useVisibilityPausedInterval } from '@shared/hooks/useVisibilityPausedInterval';
import { Pause, Play, Stop, Satellite, Loader } from '@shared/components/icons';
import { formatDistanceKm } from '@shared/lib/distance';
import { gpsTracker } from '@features/cardio/services/gpsTracker';

/**
 * Cronómetro gigante con décimas, aislado en su propio componente: el tick de
 * 100 ms solo repinta este nodo de texto, no la pantalla entera. Se detiene
 * en segundo plano vía useVisibilityPausedInterval (batería), y al volver
 * recalcula desde startedAt, así que no se desincroniza.
 */
function RunningClock({ isPaused }: { isPaused: boolean }) {
  const getElapsedMs = useCardioStore((s) => s.getElapsedMs);
  const [tickedMs, setTickedMs] = useState(() => getElapsedMs());

  const tick = useCallback(() => setTickedMs(getElapsedMs()), [getElapsedMs]);
  useVisibilityPausedInterval(tick, 100, !isPaused);

  // En pausa el intervalo se retira sin un último tick, y el estado se quedaría
  // hasta 100 ms por detrás. Leer el store aquí es seguro porque mientras
  // isPaused el valor está congelado por construcción (pausedAt - startedAt).
  const ms = isPaused ? getElapsedMs() : tickedMs;

  const totalSeconds = Math.floor(ms / 1000);
  // Pasada una hora el formato ya es h:mm:ss y las décimas sobran (y no caben).
  const showTenths = totalSeconds < 3600;

  return (
    <div
      className={`mt-1 text-display-huge font-display tabular text-fg ${
        isPaused ? '' : 'timer-pulse'
      }`}
    >
      {formatSeconds(totalSeconds)}
      {showTenths && (
        <span className="text-headline text-accent">.{Math.floor((ms % 1000) / 100)}</span>
      )}
    </div>
  );
}

export function ActiveSessionCard({ userId }: { userId: string | null }) {
  const { t } = useTranslation();
  const isActive = useCardioStore((s) => s.isActive);
  const isPaused = useCardioStore((s) => s.isPaused);
  const activeType = useCardioStore((s) => s.activeType);
  const pauseSession = useCardioStore((s) => s.pauseSession);
  const resumeSession = useCardioStore((s) => s.resumeSession);
  const stopSession = useCardioStore((s) => s.stopSession);
  const discardSession = useCardioStore((s) => s.discardSession);
  const getElapsed = useCardioStore((s) => s.getElapsed);
  // GPS state
  const isGPSTracking = useCardioStore((s) => s.isGPSTracking);
  const gpsDistanceKm = useCardioStore((s) => s.gpsDistanceKm);
  const gpsStatus = useCardioStore((s) => s.gpsStatus);
  const [elapsed, setElapsed] = useState(() => getElapsed());
  const [showFinish, setShowFinish] = useState(false);
  const [distance, setDistance] = useState('');
  const [calories, setCalories] = useState('');
  const [notes, setNotes] = useState('');

  const handleStop = async () => {
    setElapsed(getElapsed());
    setShowFinish(true);
    pauseSession();
    if (isGPSTracking) {
      await gpsTracker.pause();
    }
  };

  const handleSave = async () => {
    const distNum = distance ? parseFloat(distance.replace(',', '.')) : NaN;
    const calNum = calories ? parseInt(calories, 10) : NaN;

    // Determine distance source
    let distance_source: 'gps_app' | 'health_connect' | 'manual' | null = null;
    let finalDistance: number | undefined;

    if (isGPSTracking && gpsDistanceKm > 0) {
      // GPS distance takes priority
      distance_source = 'gps_app';
      finalDistance = gpsDistanceKm;
    } else if (Number.isFinite(distNum) && distNum > 0) {
      // Manual entry
      distance_source = 'manual';
      finalDistance = distNum;
    }
    // If no distance, distance_source stays null (for later Health Connect linking)

    await stopSession(userId, {
      distance: finalDistance,
      calories: Number.isFinite(calNum) ? calNum : undefined,
      notes: notes.trim() || undefined,
      distance_source,
    });

    // Stop GPS tracker and get final distance (in case of any last updates)
    if (isGPSTracking) {
      const finalGpsDistance = await gpsTracker.stop();
      // If we had GPS distance, it should match; if not, use the tracker's final value
      if (finalGpsDistance > 0 && !finalDistance) {
        // This shouldn't happen since we already saved, but just in case
        console.log(
          '[ActiveSessionCard] GPS tracker returned distance after save:',
          finalGpsDistance,
        );
      }
    }

    void notificationHaptic(NotificationType.Success);
    setShowFinish(false);
    setDistance('');
    setCalories('');
    setNotes('');
  };

  const handleDiscard = async () => {
    discardSession();
    if (isGPSTracking) {
      await gpsTracker.stop();
    }
    setShowFinish(false);
  };

  if (!isActive && !showFinish) return null;

  const label = activeType ? CARDIO_LABELS[activeType] : '';

  return (
    <m.div
      initial={{ opacity: 0, y: -10 }}
      animate={{ opacity: 1, y: 0 }}
      className={showFinish ? 'rounded-card p-4 mb-5 bg-surface border border-line' : 'mb-5'}
    >
      {!showFinish ? (
        <>
          <div className="flex items-center gap-2">
            <span
              className={`h-2 w-2 rounded-full bg-accent ${isPaused ? '' : 'pulse-soft'}`}
              aria-hidden="true"
            />
            <span className="label-caps text-accent">
              {isPaused ? t('cardio.paused') : t('cardio.recording')}
            </span>
          </div>

          <RunningClock isPaused={isPaused} />

          {/* GPS Distance & Status */}
          {isGPSTracking && (
            <div className="mt-3 flex items-center gap-2 text-sm">
              <span className="font-display tabular-nums text-fg">
                {formatDistanceKm(gpsDistanceKm)}
              </span>
              <span className="flex items-center gap-1 text-fg-subtle">
                {gpsStatus === 'active' && <Satellite className="w-3.5 h-3.5 text-accent" />}
                {gpsStatus === 'searching' && (
                  <Loader className="w-3.5 h-3.5 animate-spin text-fg-muted" />
                )}
                {gpsStatus === 'unavailable' && (
                  <Satellite className="w-3.5 h-3.5 text-fg-muted opacity-50" />
                )}
                <span className="label-caps">
                  {gpsStatus === 'active' && t('cardio.gps_active')}
                  {gpsStatus === 'searching' && t('cardio.gps_searching')}
                  {gpsStatus === 'unavailable' && t('cardio.gps_unavailable')}
                </span>
              </span>
            </div>
          )}

          <div className="flex gap-3 mt-4">
            <button
              type="button"
              onClick={async () => {
                if (isPaused) {
                  resumeSession();
                  if (isGPSTracking) {
                    await gpsTracker.resume(
                      t('cardio.gps_track_route'),
                      t('cardio.gps_track_route_help'),
                    );
                  }
                } else {
                  pauseSession();
                  if (isGPSTracking) {
                    await gpsTracker.pause();
                  }
                }
                void impact(ImpactStyle.Light);
              }}
              className="flex-1 min-h-12 rounded-sm flex items-center justify-center gap-2 px-4 text-sm font-display font-bold uppercase tracking-[0.1em] bg-accent text-accent-fg transition-transform active:scale-[0.98]"
            >
              {isPaused ? <Play className="w-4 h-4" /> : <Pause className="w-4 h-4" />}
              {isPaused ? t('cardio.resume') : t('cardio.pause')}
            </button>
            <button
              type="button"
              onClick={handleStop}
              className="flex-1 min-h-12 rounded-sm flex items-center justify-center gap-2 px-4 text-sm font-display font-bold uppercase tracking-[0.1em] bg-transparent border-2 border-line-strong text-fg transition-transform active:scale-[0.98]"
            >
              <Stop className="w-4 h-4" />
              {t('cardio.finish')}
            </button>
          </div>
        </>
      ) : (
        <div>
          <div className="flex items-center gap-2 text-sm font-semibold mb-1 text-fg">
            {activeType && <CardioTypeIcon type={activeType} className="w-4 h-4" />}
            {label} · <span className="font-display tabular">{formatSeconds(elapsed)}</span>
          </div>
          <div className="text-xs mb-3 text-fg-subtle">{t('cardio.add_details')}</div>

          {/* GPS Distance info in finish view */}
          {isGPSTracking && gpsDistanceKm > 0 && (
            <div className="mb-3 p-3 rounded-sm bg-surface-2 border border-line">
              <div className="flex items-center gap-2 text-sm">
                <Satellite className="w-4 h-4 text-accent" />
                <span className="label-caps text-fg-subtle">
                  {t('cardio.gps_distance_recorded')}
                </span>
                <span className="font-display tabular-nums text-fg font-semibold ml-auto">
                  {formatDistanceKm(gpsDistanceKm)}
                </span>
              </div>
              <div className="text-xs text-fg-muted mt-1">{t('cardio.gps_distance_note')}</div>
            </div>
          )}

          <div className="grid grid-cols-2 gap-2 mb-2">
            <div>
              <div className="label-caps mb-1 text-fg-subtle">{t('cardio.distance_km')}</div>
              <input
                type="text"
                inputMode="decimal"
                pattern="[0-9]*[.,]?[0-9]*"
                placeholder="0.0"
                value={distance}
                onChange={(e) => setDistance(e.target.value.replace(/[^\d.,]/g, ''))}
                readOnly={isGPSTracking && gpsDistanceKm > 0}
                className="w-full rounded-sm text-sm p-2.5 outline-none text-center font-display tabular bg-surface-2 border border-line text-fg focus:border-accent disabled:opacity-50"
              />
              {isGPSTracking && gpsDistanceKm > 0 && (
                <div className="text-xs text-fg-muted mt-1 text-center">
                  {t('cardio.gps_distance_locked')}
                </div>
              )}
            </div>
            <div>
              <div className="label-caps mb-1 text-fg-subtle">{t('cardio.calories')}</div>
              <input
                type="text"
                inputMode="numeric"
                pattern="[0-9]*"
                placeholder="0"
                value={calories}
                onChange={(e) => setCalories(e.target.value.replace(/[^\d]/g, ''))}
                className="w-full rounded-sm text-sm p-2.5 outline-none text-center font-display tabular bg-surface-2 border border-line text-fg focus:border-accent"
              />
            </div>
          </div>

          <input
            type="text"
            placeholder={t('cardio.notes_placeholder')}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            className="w-full rounded-sm text-sm p-2.5 outline-none mb-3 bg-surface-2 border border-line text-fg focus:border-accent"
          />

          <div className="flex gap-2">
            <button
              type="button"
              onClick={handleDiscard}
              className="flex-1 min-h-11 rounded-sm text-sm border border-line text-fg-subtle"
            >
              {t('cardio.discard')}
            </button>
            <button
              type="button"
              onClick={handleSave}
              className="flex-1 min-h-11 rounded-sm text-sm font-display font-bold uppercase tracking-[0.08em] bg-accent text-accent-fg transition-transform active:scale-[0.98]"
            >
              {t('cardio.save_session')}
            </button>
          </div>
        </div>
      )}
    </m.div>
  );
}
