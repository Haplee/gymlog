import { useCallback, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useHybridTimerStore } from '../stores/hybridTimerStore';
import {
  blockProgress,
  currentStep,
  elapsedMsForOpenStep,
  formatClockMs,
  remainingMsForBlock,
  type HybridBlockRuntime,
} from '../lib/hybridBlocks';
import { useVisibilityPausedInterval } from '@shared/hooks/useVisibilityPausedInterval';
import { impact, ImpactStyle } from '@shared/lib/haptics';
import { ArrowRight, Check, Pause, Play, Stop } from '@shared/components/icons';

function clock() {
  return { now: Date.now(), mono: performance.now() };
}

interface Props {
  block: HybridBlockRuntime;
}

/**
 * Tarjeta del bloque en curso: fase, cuenta atrás (o tiempo acumulado si la
 * fase es abierta) y controles. El avance real lo lleva el motor global; aquí
 * solo se lee el estado y se refresca la cifra cada medio segundo.
 */
export function HybridBlockTimer({ block }: Props) {
  const { t } = useTranslation();
  const [now, setNow] = useState(() => Date.now());
  const refresh = useCallback(() => setNow(Date.now()), []);

  const step = currentStep(block);
  const running = block.status === 'running';
  const paused = block.status === 'paused';
  const open = step != null && step.durationMs == null;
  const active = running || paused;

  useVisibilityPausedInterval(refresh, 500, active);

  if (!step) return null;

  const remaining = remainingMsForBlock(block, now);
  const elapsed = elapsedMsForOpenStep(block, now);
  const display = open ? elapsed : (remaining ?? 0);
  const label = step.labelIsKey ? t(step.label) : step.label;
  const progress = blockProgress(block);
  const phaseLabel = t(`workout.hybrid.phase_${step.phase}`);

  const stop = () => {
    void impact(ImpactStyle.Light);
  };

  return (
    <section
      aria-label={t('workout.hybrid.section_title')}
      className="rounded-card border border-line bg-surface-2 p-4"
    >
      <header className="flex items-baseline justify-between gap-2">
        <span className="label-caps text-fg-subtle">{phaseLabel}</span>
        {step.round > 0 && (
          <span className="label-caps tabular text-accent">
            {t('workout.hybrid.round')} {step.round}
          </span>
        )}
      </header>

      <p className="mt-1 truncate font-display text-base font-bold text-fg">{label}</p>

      <p
        className="mt-2 font-display text-4xl font-bold tabular leading-none text-fg"
        aria-live="polite"
        aria-atomic="true"
      >
        {formatClockMs(display)}
      </p>

      <div className="mt-3 h-1 w-full overflow-hidden rounded-pill bg-surface-3">
        <div
          className="h-full rounded-pill bg-accent transition-[width] duration-300 ease-linear"
          style={{ width: `${Math.round(progress * 100)}%` }}
        />
      </div>

      <div className="mt-4 flex flex-wrap gap-2">
        {running && (
          <button
            type="button"
            onClick={() => {
              stop();
              useHybridTimerStore.getState().pauseBlock(block.id, clock());
            }}
            className="flex min-h-11 items-center gap-2 rounded-pill bg-surface-3 px-4 text-sm font-semibold text-fg active:scale-95"
          >
            <Pause className="h-4 w-4" />
            {t('workout.hybrid.pause')}
          </button>
        )}

        {paused && (
          <button
            type="button"
            onClick={() => {
              stop();
              useHybridTimerStore.getState().resumeBlock(block.id, clock());
            }}
            className="flex min-h-11 items-center gap-2 rounded-pill bg-accent px-4 text-sm font-bold text-accent-fg active:scale-95"
          >
            <Play className="h-4 w-4" />
            {t('workout.hybrid.resume')}
          </button>
        )}

        {running && open && (
          <button
            type="button"
            onClick={() => {
              stop();
              useHybridTimerStore.getState().completePhase(block.id, clock());
            }}
            className="flex min-h-11 items-center gap-2 rounded-pill bg-accent px-4 text-sm font-bold text-accent-fg active:scale-95"
          >
            <Check className="h-4 w-4" />
            {t('workout.hybrid.complete')}
          </button>
        )}

        {active && (
          <button
            type="button"
            onClick={() => useHybridTimerStore.getState().skipPhase(block.id, clock())}
            className="flex min-h-11 items-center gap-2 rounded-pill bg-surface-3 px-4 text-sm font-semibold text-fg-muted active:scale-95"
          >
            <ArrowRight className="h-4 w-4" />
            {t('workout.hybrid.skip')}
          </button>
        )}

        {active && (
          <button
            type="button"
            onClick={() => useHybridTimerStore.getState().abortBlock(block.id)}
            className="flex min-h-11 items-center gap-2 rounded-pill px-4 text-sm font-semibold text-error active:scale-95"
          >
            <Stop className="h-4 w-4" />
            {t('workout.hybrid.abort')}
          </button>
        )}
      </div>
    </section>
  );
}
