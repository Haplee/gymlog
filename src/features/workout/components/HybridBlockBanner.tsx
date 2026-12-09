import { useTranslation } from 'react-i18next';
import { useHybridTimerStore } from '../stores/hybridTimerStore';
import type { HybridBlockRuntime } from '../lib/hybridBlocks';
import { AlertTriangle, Play, Stop } from '@shared/components/icons';

function clock() {
  return { now: Date.now(), mono: performance.now() };
}

interface Props {
  block: HybridBlockRuntime;
}

/**
 * Aviso de que el reloj dio un salto raro (cambio de hora, app dormida, reloj
 * del sistema movido). El motor pausa y pide al usuario que confirme antes de
 * seguir: continuar con un tiempo que no cuadra sería guardar un dato falso.
 */
export function HybridBlockBanner({ block }: Props) {
  const { t } = useTranslation();
  if (!block.needsAttention) return null;

  const reason = block.attentionReason ?? 'clock-jump';
  const message = t(`workout.hybrid.attention_${reason}`);

  return (
    <div
      role="alert"
      className="flex flex-col gap-2 rounded-card border border-error/40 bg-error/10 p-3"
    >
      <div className="flex items-start gap-2">
        <AlertTriangle className="mt-0.5 h-4 w-4 flex-shrink-0 text-error" />
        <div className="min-w-0">
          <p className="text-sm font-semibold text-fg">{t('workout.hybrid.needs_attention')}</p>
          <p className="text-xs text-fg-muted">{message}</p>
        </div>
      </div>
      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          onClick={() => useHybridTimerStore.getState().resumeBlock(block.id, clock())}
          className="flex min-h-11 items-center gap-2 rounded-pill bg-accent px-4 text-sm font-bold text-accent-fg active:scale-95"
        >
          <Play className="h-4 w-4" />
          {t('workout.hybrid.resume')}
        </button>
        <button
          type="button"
          onClick={() => useHybridTimerStore.getState().abortBlock(block.id)}
          className="flex min-h-11 items-center gap-2 rounded-pill px-4 text-sm font-semibold text-error active:scale-95"
        >
          <Stop className="h-4 w-4" />
          {t('workout.hybrid.abort')}
        </button>
      </div>
    </div>
  );
}
