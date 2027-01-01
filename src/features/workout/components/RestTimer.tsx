import { useState, useCallback, useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { useShallow } from 'zustand/react/shallow';
import { useRestTimerStore } from '../stores/restTimerStore';
import { useSettingsStore } from '@shared/stores/settingsStore';
import {
  impact,
  ImpactStyle,
  timerDone,
  notificationHaptic,
  NotificationType,
} from '@shared/lib/haptics';
import { playTimerComplete, resumeIfRinging } from '@shared/lib/alarm';
import { useVisibilityPausedInterval } from '@shared/hooks/useVisibilityPausedInterval';
import { m } from 'framer-motion';
import { Bookmark, Minus, Pause, Play, Plus, Stop, Timer, X } from '@shared/components/icons';

const CIRCLE_RADIUS = 44; // 88px diameter
const CIRCLE_CIRCUMFERENCE = 2 * Math.PI * CIRCLE_RADIUS; // ~276

export function RestTimer() {
  const { t } = useTranslation();

  const {
    endTime,
    duration,
    isRunning,
    start,
    stop,
    extend,
    remaining,
    alarmRinging,
    dismissAlarm,
    pause,
    resume,
    skip,
    pausedRemainingMs,
    currentExerciseId,
  } = useRestTimerStore(
    useShallow((s) => ({
      endTime: s.endTime,
      duration: s.duration,
      isRunning: s.isRunning,
      start: s.start,
      stop: s.stop,
      extend: s.extend,
      remaining: s.remaining,
      alarmRinging: s.alarmRinging,
      dismissAlarm: s.dismissAlarm,
      pause: s.pause,
      resume: s.resume,
      skip: s.skip,
      pausedRemainingMs: s.pausedRemainingMs,
      currentExerciseId: s.currentExerciseId,
    })),
  );

  const restAutoStart = useSettingsStore((s) => s.restAutoStart);
  const soundEnabled = useSettingsStore((s) => s.sound);
  const setRestDurationForExercise = useSettingsStore(
    (s) =>
      (
        s as unknown as {
          setRestDurationForExercise: (exerciseId: string, duration: number) => void;
        }
      ).setRestDurationForExercise,
  );
  const [display, setDisplay] = useState(() => remaining());

  const tick = useCallback(() => setDisplay(remaining()), [remaining]);
  useVisibilityPausedInterval(tick, 1000, isRunning && !!endTime);

  useEffect(() => {
    if (alarmRinging) resumeIfRinging();
  }, [alarmRinging]);

  useEffect(() => {
    if (!isRunning && !alarmRinging && endTime !== null && display <= 0) {
      void timerDone();
      if (soundEnabled) playTimerComplete();
    }
  }, [display, isRunning, alarmRinging, endTime, soundEnabled]);

  const isPaused = pausedRemainingMs !== null && !isRunning;
  const isActive = isRunning || isPaused;
  const shown = isActive ? display : 0;
  const mins = Math.floor(shown / 60);
  const secs = shown % 60;
  const progress = duration > 0 ? 1 - Math.max(0, shown / duration) : 0;
  const strokeDashoffset = CIRCLE_CIRCUMFERENCE * (1 - progress);
  const urgent = isRunning && shown <= 10 && shown > 0;

  const handleStart = useCallback(
    (seconds: number) => {
      start(seconds);
      setDisplay(useRestTimerStore.getState().remaining());
      void impact(ImpactStyle.Heavy);
    },
    [start],
  );

  const handleExtend = useCallback(
    (seconds: number) => {
      extend(seconds);
      setDisplay(useRestTimerStore.getState().remaining());
      void impact(ImpactStyle.Light);
    },
    [extend],
  );

  const handleStop = useCallback(() => {
    stop();
    void impact(ImpactStyle.Medium);
  }, [stop]);

  const handleDismissAlarm = useCallback(() => {
    dismissAlarm();
    void notificationHaptic(NotificationType.Success);
  }, [dismissAlarm]);

  const handleTogglePause = useCallback(() => {
    if (isPaused) {
      resume();
      setDisplay(useRestTimerStore.getState().remaining());
    } else {
      pause();
      setDisplay(useRestTimerStore.getState().remaining());
    }
    void impact(ImpactStyle.Light);
  }, [isPaused, pause, resume]);

  const handleSkip = useCallback(() => {
    skip();
    void impact(ImpactStyle.Medium);
  }, [skip]);

  /**
   * Aviso de fin de descanso a pantalla entera.
   *
   * Va en el color de aviso y no sobre el lienzo: con el gimnasio ruidoso y el
   * móvil en el bolsillo, un aviso discreto no basta. Toda la superficie cierra
   * la alarma con un solo toque, y si nadie lo toca la alarma se apaga sola
   * (ver `ALARM_AUTO_STOP_MS`).
   */
  if (alarmRinging) {
    return (
      <m.div
        initial={{ opacity: 0 }}
        animate={{ opacity: 1 }}
        exit={{ opacity: 0 }}
        className="fixed inset-0 z-50 bg-warning"
        role="alert"
        aria-live="assertive"
      >
        {/* Toda la pantalla es el botón: un toque la cierra. */}
        <button
          type="button"
          onClick={handleDismissAlarm}
          aria-label={t('workout.stop_alarm')}
          className="flex h-full w-full flex-col items-center justify-center gap-6 bg-warning px-4 text-warning-fg"
        >
          <Timer className="h-20 w-20 animate-pulse" aria-hidden="true" />
          <span className="font-display text-4xl font-black uppercase leading-tight tracking-tight text-center">
            {t('workout.rest_over')}
          </span>
          <span className="label-caps rounded-pill border-2 border-current px-5 py-3 text-sm font-bold">
            {t('workout.stop_alarm')}
          </span>
        </button>
      </m.div>
    );
  }

  if (isActive) {
    const pauseLabel = isPaused ? t('workout.rest_resume') : t('workout.rest_pause');
    return (
      <m.div
        initial={{ opacity: 0, y: 20 }}
        animate={{ opacity: 1, y: 0 }}
        exit={{ opacity: 0, y: 20 }}
        className="fixed left-0 right-0 z-40 pb-2"
        style={{
          bottom:
            'calc(var(--bottom-nav-height) + var(--inset-bottom, env(safe-area-inset-bottom)))',
        }}
        role="timer"
        aria-label={isPaused ? t('workout.rest_paused') : t('workout.rest_timer_running')}
        aria-valuemin={0}
        aria-valuemax={duration}
        aria-valuenow={shown}
      >
        <div className="mx-auto max-w-[360px] glass-3 rounded-xl border border-glass-edge p-3 shadow-lg">
          <div className="flex items-center gap-3">
            <div className="relative w-20 h-20 shrink-0" aria-hidden="true">
              <svg className="w-full h-full -rotate-90" viewBox="0 0 100 100">
                <circle
                  cx="50"
                  cy="50"
                  r={CIRCLE_RADIUS}
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="3"
                  className="text-surface-3"
                />
                <circle
                  cx="50"
                  cy="50"
                  r={CIRCLE_RADIUS}
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="3"
                  strokeLinecap="round"
                  strokeDasharray={CIRCLE_CIRCUMFERENCE}
                  strokeDashoffset={strokeDashoffset}
                  className={`transition-all duration-300 ease-linear ${urgent ? 'text-error' : 'text-accent'}`}
                />
              </svg>
              <span
                className={`absolute inset-0 flex items-center justify-center font-display font-bold tabular text-xl ${urgent ? 'text-error' : 'text-fg'}`}
              >
                {String(mins).padStart(2, '0')}:{String(secs).padStart(2, '0')}
              </span>
            </div>

            <div className="min-w-0 flex-1">
              <p className="text-xs font-semibold uppercase tracking-widest text-fg-subtle">
                {isPaused ? t('workout.rest_paused') : t('workout.rest_remaining')}
              </p>
              <div className="mt-2 grid grid-cols-4 gap-1.5">
                {[60, 90, 120, 180].map((s) => (
                  <button
                    key={s}
                    type="button"
                    onClick={() => handleStart(s)}
                    className={`min-h-11 rounded-pill text-xs font-bold transition-all active:scale-95 ${
                      s === duration
                        ? 'bg-accent text-accent-fg shadow-glow'
                        : 'bg-surface-2 text-fg-muted border border-line'
                    }`}
                  >
                    {`${s}s`}
                  </button>
                ))}
              </div>
            </div>
          </div>

          <div className="mt-3 grid grid-cols-2 gap-2">
            <button
              type="button"
              onClick={handleTogglePause}
              aria-label={pauseLabel}
              className="min-h-11 rounded-pill bg-accent px-3 text-sm font-bold text-accent-fg active:scale-95 flex items-center justify-center gap-2"
            >
              {isPaused ? <Play className="h-4 w-4" /> : <Pause className="h-4 w-4" />}
              <span>
                {isPaused ? t('workout.rest_resume_short') : t('workout.rest_pause_short')}
              </span>
            </button>
            <button
              type="button"
              onClick={handleSkip}
              aria-label={t('workout.rest_skip')}
              className="min-h-11 rounded-pill bg-surface-2 border border-line px-3 text-sm font-bold text-fg active:scale-95 flex items-center justify-center gap-2"
            >
              <Stop className="h-4 w-4" />
              <span>{t('workout.rest_skip_short')}</span>
            </button>
          </div>

          <div className="mt-2 flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => handleExtend(-30)}
                disabled={shown <= 30}
                className="tap-44 flex h-11 w-11 items-center justify-center rounded-pill bg-surface-2 text-fg-subtle disabled:opacity-40 disabled:cursor-not-allowed active:bg-surface-3"
                aria-label={t('workout.rest_adjust_minus', { seconds: 30 })}
              >
                <Minus className="h-4 w-4" />
              </button>
              <span className="label-caps text-xs text-fg-subtle min-w-12 text-center">
                {t('workout.rest_adjust_label')}
              </span>
              <button
                type="button"
                onClick={() => handleExtend(30)}
                className="tap-44 flex h-11 w-11 items-center justify-center rounded-pill bg-surface-2 text-fg-subtle active:bg-surface-3"
                aria-label={t('workout.rest_adjust_plus', { seconds: 30 })}
              >
                <Plus className="h-4 w-4" />
              </button>
            </div>

            <div className="flex items-center gap-1">
              {currentExerciseId && (
                <button
                  type="button"
                  onClick={() => {
                    setRestDurationForExercise(currentExerciseId, duration);
                    void impact(ImpactStyle.Light);
                  }}
                  aria-label={t('workout.rest_save_as_default')}
                  className="tap-44 flex h-11 w-11 items-center justify-center rounded-pill bg-surface-2 text-fg-muted active:bg-surface-3 transition-colors"
                >
                  <Bookmark className="h-5 w-5" />
                </button>
              )}
              <button
                type="button"
                onClick={handleStop}
                aria-label={t('common.close')}
                className="tap-44 flex h-11 w-11 items-center justify-center rounded-pill text-fg-subtle active:bg-surface-3"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
          </div>
        </div>
      </m.div>
    );
  }

  return (
    <div className="rounded-lg p-3 bg-surface border border-line shadow-card">
      <div className="flex items-center justify-between mb-3">
        <div className="text-xs font-semibold uppercase flex items-center gap-1.5 tracking-widest text-fg-subtle">
          <Timer className="w-3.5 h-3.5" />
          {t('workout.rest')}
        </div>
        <button
          type="button"
          onClick={() => {
            useSettingsStore.getState().setRestAutoStart(!restAutoStart);
            void impact(ImpactStyle.Light);
          }}
          className={`flex items-center gap-1.5 px-2.5 py-1 rounded-pill text-2xs font-bold uppercase tracking-wider transition-colors border ${
            restAutoStart
              ? 'bg-accent/10 text-accent border-line-accent'
              : 'bg-surface-2 text-fg-subtle border-line'
          }`}
          aria-pressed={restAutoStart}
          title={t(restAutoStart ? 'workout.rest_auto_on' : 'workout.rest_auto_off')}
        >
          <span
            className={`w-1.5 h-1.5 rounded-full ${restAutoStart ? 'bg-accent' : 'bg-fg-subtle'}`}
          />
          {t(restAutoStart ? 'workout.rest_auto_on' : 'workout.rest_auto_off')}
        </button>
      </div>

      <div className="space-y-3">
        <div className="grid grid-cols-4 gap-1.5">
          {[60, 90, 120, 180].map((s) => (
            <button
              key={s}
              type="button"
              onClick={() => handleStart(s)}
              className={`min-h-11 py-2.5 rounded-pill text-sm font-bold transition-all active:scale-95 ${
                s === duration
                  ? 'bg-accent text-accent-fg shadow-glow'
                  : 'bg-surface-2 text-fg-muted border border-line'
              }`}
            >
              {`${s}s`}
            </button>
          ))}
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => handleStart(Math.max(10, duration - 15))}
            className="tap-44 w-11 h-11 rounded-full flex items-center justify-center flex-shrink-0 bg-surface-2 text-fg-muted active:bg-surface-3"
            aria-label={t('workout.rest_adjust_minus', { seconds: 15 })}
          >
            <Minus className="w-3.5 h-3.5" />
          </button>
          <button
            type="button"
            onClick={() => handleStart(duration)}
            className="flex-1 min-h-11 rounded-pill text-sm font-bold transition-all active:scale-95 bg-accent text-accent-fg shadow-glow"
          >
            {`${duration}s`}
          </button>
          <button
            type="button"
            onClick={() => handleStart(Math.min(600, duration + 15))}
            className="tap-44 w-11 h-11 rounded-full flex items-center justify-center flex-shrink-0 bg-surface-2 text-fg-muted active:bg-surface-3"
            aria-label={t('workout.rest_adjust_plus', { seconds: 15 })}
          >
            <Plus className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>
    </div>
  );
}
