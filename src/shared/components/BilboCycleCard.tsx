import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { resolveDateLocaleTag } from '@shared/lib/dateLocale';
import { Button } from '@shared/components/ui/Button';
import { Modal } from '@shared/components/ui/Modal';
import { BilboBadge } from './BilboBadge';
import { useBilboCycle } from '@shared/hooks/useBilboCycle';
import { BILBO_DEFAULTS } from '@shared/lib/bilbo';
import type { BilboRecord } from '@shared/lib/types';

interface BilboCycleCardProps {
  exerciseId: string;
  exerciseName: string;
  known1RM: number | null;
  /** Callback cuando se propone siguiente peso (para UI feedback) */
  onProposeNext?: (proposal: { next_weight: number; message: string }) => void;
}

/**
 * Tarjeta de ciclo Bilbo para la vista de entreno.
 * Muestra peso actual, incremento, récord del ciclo y permite proponer siguiente peso.
 */
export function BilboCycleCard({
  exerciseId,
  exerciseName,
  known1RM,
  onProposeNext,
}: BilboCycleCardProps) {
  const { t, i18n } = useTranslation();

  const {
    isLoading,
    currentWeight,
    incrementKg,
    cycleRepsMax,
    recordsHistory,
    proposeNextWeight,
    setIncrement,
    resetCycle,
    setStatus,
    isProposing,
    isSettingIncrement,
    isResetting,
    isSettingStatus,
    isCompleted,
  } = useBilboCycle(exerciseId, known1RM);

  const [showGuide, setShowGuide] = useState(false);
  const [lastBilboReps, setLastBilboReps] = useState('');
  const [proposalResult, setProposalResult] = useState<{
    next_weight: number;
    message: string;
  } | null>(null);

  const handleProposeNext = async () => {
    const reps = parseInt(lastBilboReps, 10);
    if (isNaN(reps) || reps <= 0) return;

    const result = await proposeNextWeight({ reps, weight: currentWeight });
    if (result) {
      setProposalResult({ next_weight: result.next_weight, message: result.message });
      onProposeNext?.({ next_weight: result.next_weight, message: result.message });
      setLastBilboReps('');
    }
  };

  const bestRecord = recordsHistory.reduce<BilboRecord | null>((best, r) => {
    if (!best) return r;
    if (r.estimated_1rm > best.estimated_1rm) return r;
    if (r.estimated_1rm === best.estimated_1rm && r.reps > best.reps) return r;
    return best;
  }, null);

  if (isLoading) {
    return (
      <div className="bilbo-cycle-card animate-pulse" aria-busy="true">
        <div className="h-6 bg-surface-200 dark:bg-surface-700 rounded w-3/4 mb-2" />
        <div className="h-4 bg-surface-200 dark:bg-surface-700 rounded w-1/2" />
      </div>
    );
  }

  return (
    <div className="bilbo-cycle-card relative p-4 rounded-xl border bg-surface dark:bg-surface-dark border-border/50 mb-6">
      {/* Header */}
      <div className="flex items-center justify-between mb-3">
        <div className="flex items-center gap-2">
          <BilboBadge size="md" />
          <h3 className="text-fg font-medium">
            {t('bilbo.cycle_title', { exercise: exerciseName })}
          </h3>
        </div>
        <Button
          variant="ghost"
          size="sm"
          onClick={() => setShowGuide(true)}
          aria-label={t('bilbo.guide_aria')}
        >
          ❓
        </Button>
      </div>

      {/* Peso actual y controles principales */}
      <div className="grid grid-cols-2 gap-3 mb-3">
        <div className="col-span-2 sm:col-span-1">
          <label className="block text-fg-subtle text-xs mb-1">{t('bilbo.current_weight')}</label>
          <div className="flex items-baseline gap-2">
            <span className="text-2xl font-mono font-bold text-fg">{currentWeight.toFixed(1)}</span>
            <span className="text-fg-subtle self-end pb-1">kg</span>
          </div>
        </div>
        <div>
          <label className="block text-fg-subtle text-xs mb-1">{t('bilbo.increment')}</label>
          <div className="flex items-center gap-2">
            <select
              value={incrementKg}
              onChange={(e) => setIncrement(Number(e.target.value))}
              disabled={isSettingIncrement}
              className="flex-1 px-2 py-1.5 text-sm bg-surface-200 dark:bg-surface-700 border border-border/30 rounded-lg text-fg focus:outline-none focus:ring-2 focus:ring-primary"
            >
              {BILBO_DEFAULTS.ALLOWED_INCREMENTS.map((inc) => (
                <option key={inc} value={inc}>
                  +{inc} kg
                </option>
              ))}
            </select>
          </div>
        </div>
      </div>

      {/* Input de reps para proponer siguiente */}
      <div className="flex items-center gap-2 mb-3">
        <label htmlFor="bilbo-reps" className="text-fg-subtle text-xs flex-1">
          {t('bilbo.last_bilbo_reps_label')}
        </label>
        <input
          id="bilbo-reps"
          type="number"
          min="1"
          max="50"
          value={lastBilboReps}
          onChange={(e) => setLastBilboReps(e.target.value)}
          onKeyDown={(e) => e.key === 'Enter' && handleProposeNext()}
          className="w-20 px-2 py-1.5 text-sm bg-surface-200 dark:bg-surface-700 border border-border/30 rounded-lg text-fg focus:outline-none focus:ring-2 focus:ring-primary"
          placeholder={t('bilbo.reps_placeholder')}
          aria-label={t('bilbo.reps_aria')}
        />
        <Button
          onClick={handleProposeNext}
          disabled={isProposing || !lastBilboReps.trim()}
          size="sm"
          className="flex-1 sm:flex-none"
        >
          {isProposing ? t('common.loading') : t('bilbo.propose_next')}
        </Button>
      </div>

      {/* Resultado de la propuesta */}
      {proposalResult && (
        <div
          className={`
            mb-3 p-3 rounded-lg text-sm
            ${
              proposalResult.next_weight > 0
                ? 'bg-success/10 border border-success/30 text-success'
                : 'bg-warning/10 border border-warning/30 text-warning'
            }
          `}
          role="alert"
          aria-live="polite"
        >
          {proposalResult.message}
        </div>
      )}

      {/* Estado del ciclo */}
      <div className="mb-3 flex items-center gap-2">
        <span
          className={`label-caps px-2 py-0.5 rounded-full text-[10px] font-bold ${
            isCompleted
              ? 'bg-warning/20 text-warning border border-warning/30'
              : 'bg-success/20 text-success border border-success/30'
          }`}
        >
          {isCompleted ? t('bilbo.status_completed') : t('bilbo.status_active')}
        </span>
        {isCompleted && (
          <Button
            variant="ghost"
            size="sm"
            onClick={() => setStatus('active')}
            disabled={isSettingStatus}
            className="flex-1"
          >
            {isSettingStatus ? t('common.loading') : t('bilbo.reactivate_cycle')}
          </Button>
        )}
      </div>

      {/* Estadísticas del ciclo */}
      <div className="grid grid-cols-3 gap-2 mb-3 text-center">
        <div className="p-2 rounded-lg bg-surface-200 dark:bg-surface-700">
          <div className="text-fg-subtle text-xs">{t('bilbo.cycle_max_reps')}</div>
          <div className="font-mono font-bold text-fg">{cycleRepsMax}</div>
        </div>
        <div className="p-2 rounded-lg bg-surface-200 dark:bg-surface-700">
          <div className="text-fg-subtle text-xs">{t('bilbo.best_1rm')}</div>
          <div className="font-mono font-bold text-fg">
            {bestRecord ? `${bestRecord.estimated_1rm.toFixed(1)} kg` : '—'}
          </div>
        </div>
        <div className="p-2 rounded-lg bg-surface-200 dark:bg-surface-700">
          <div className="text-fg-subtle text-xs">{t('bilbo.sessions_count')}</div>
          <div className="font-mono font-bold text-fg">{recordsHistory.length}</div>
        </div>
      </div>

      {/* Historial de récords */}
      {recordsHistory.length > 0 && (
        <details className="mb-3">
          <summary className="text-fg-subtle text-xs cursor-pointer select-none">
            {t('bilbo.records_history', { count: recordsHistory.length })}
          </summary>
          <ul className="mt-2 space-y-1 text-xs text-fg-subtle">
            {recordsHistory
              .slice(-5)
              .reverse()
              .map((r, i) => (
                <li key={i} className="flex items-center gap-2">
                  <span className="font-mono">
                    {r.weight} kg × {r.reps}
                  </span>
                  <span className="text-primary">≈ {r.estimated_1rm} kg 1RM</span>
                  <time className="text-fg-muted ml-auto" dateTime={r.achieved_at}>
                    {new Date(r.achieved_at).toLocaleDateString(
                      resolveDateLocaleTag(i18n.language),
                    )}
                  </time>
                </li>
              ))}
          </ul>
        </details>
      )}

      {/* Botones de acción */}
      <div className="space-y-2">
        {isCompleted ? (
          <>
            <Button
              variant="primary"
              size="sm"
              onClick={() => setStatus('active')}
              disabled={isSettingStatus}
              className="w-full"
            >
              {isSettingStatus ? t('common.loading') : t('bilbo.reactivate_cycle')}
            </Button>
            <Button
              variant="secondary"
              size="sm"
              onClick={() => {
                if (confirm(t('bilbo.reset_confirm'))) resetCycle();
              }}
              disabled={isResetting}
              className="w-full"
            >
              {isResetting ? t('common.loading') : t('bilbo.reset_cycle')}
            </Button>
          </>
        ) : (
          <Button
            variant="secondary"
            size="sm"
            onClick={() => {
              if (confirm(t('bilbo.reset_confirm'))) resetCycle();
            }}
            disabled={isResetting}
            className="w-full"
          >
            {isResetting ? t('common.loading') : t('bilbo.reset_cycle')}
          </Button>
        )}
      </div>

      {/* Modal guía */}
      <BilboGuideModal open={showGuide} onClose={() => setShowGuide(false)} />
    </div>
  );
}

/** Modal con la guía rápida del Método Bilbo */
function BilboGuideModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { t } = useTranslation();

  if (!open) return null;

  const steps = [
    'bilbo.guide_step1',
    'bilbo.guide_step2',
    'bilbo.guide_step3',
    'bilbo.guide_step4',
    'bilbo.guide_step5',
    'bilbo.guide_step6',
  ];

  return (
    <Modal open={open} onClose={onClose} title={t('bilbo.guide_title')} size="md" showCloseButton>
      <div className="space-y-3 text-sm">
        {steps.map((step, i) => (
          <div key={i} className="flex gap-3 p-3 rounded-lg bg-surface-200 dark:bg-surface-700">
            <span className="flex-shrink-0 w-6 h-6 rounded-full bg-primary/20 text-primary text-xs flex items-center justify-center font-bold">
              {i + 1}
            </span>
            <p className="text-fg pt-0.5">{t(step)}</p>
          </div>
        ))}
        <div className="pt-2 text-center">
          <Button variant="primary" onClick={onClose} size="sm">
            {t('bilbo.got_it')}
          </Button>
        </div>
      </div>
    </Modal>
  );
}
