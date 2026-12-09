import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useHybridTimerStore } from '../stores/hybridTimerStore';
import { useWorkoutStore } from '../stores/workoutStore';
import { blockResultsToSets, type HybridBlockRuntime } from '../lib/hybridBlocks';
import { HybridBlockTimer } from './HybridBlockTimer';
import { HybridBlockBanner } from './HybridBlockBanner';
import { HybridBlockEditor } from './HybridBlockEditor';
import { Check, Plus, Trash2 } from '@shared/components/icons';

function clock() {
  return { now: Date.now(), mono: performance.now() };
}

function workResults(block: HybridBlockRuntime): number {
  return block.results.filter((result) => result.phase === 'work').length;
}

function statusKey(block: HybridBlockRuntime): string {
  switch (block.status) {
    case 'running':
      return 'workout.hybrid.running';
    case 'paused':
      return 'workout.hybrid.paused';
    case 'finished':
      return 'workout.hybrid.finished';
    case 'aborted':
      return 'workout.hybrid.aborted';
  }
}

/**
 * Punto de entrada de los bloques híbridos en la pantalla de entrenamiento.
 *
 * Recoge el editor, el bloque en curso y la lista de bloques terminados para
 * volcar sus resultados al entreno. El motor corre en `Layout`, así que este
 * componente puede desmontarse (cambio de pestaña) sin parar los cronómetros.
 */
export function HybridBlocksSection() {
  const { t } = useTranslation();
  const blocks = useHybridTimerStore((state) => state.blocks);
  const activeBlockId = useHybridTimerStore((state) => state.activeBlockId);
  const [editorOpen, setEditorOpen] = useState(false);

  const active = activeBlockId ? blocks[activeBlockId] : null;
  const others = Object.values(blocks).filter((block) => block.id !== active?.id);

  const saveResults = (block: HybridBlockRuntime) => {
    // El índice lo lleva el bloque (`config.blockIndex`), no su posición en la
    // lista: borrar otro bloque no puede renumerar las series ya guardadas.
    const rows = blockResultsToSets(block);
    if (rows.length === 0) return;
    useWorkoutStore.getState().appendSets(rows);
    useHybridTimerStore.getState().markResultsSaved(block.id);
  };

  return (
    <section aria-label={t('workout.hybrid.section_title')} className="mt-3 space-y-3">
      <header className="flex items-center justify-between gap-2">
        <h2 className="label-caps text-fg-subtle">{t('workout.hybrid.section_title')}</h2>
        <button
          type="button"
          onClick={() => setEditorOpen((open) => !open)}
          aria-expanded={editorOpen}
          className="flex min-h-11 items-center gap-2 rounded-pill bg-surface-2 px-3 text-sm font-semibold text-fg-muted active:scale-95"
        >
          <Plus className="h-4 w-4 text-accent" />
          {t('workout.hybrid.new_block')}
        </button>
      </header>

      {editorOpen && (
        <HybridBlockEditor
          onStart={(config) => {
            useHybridTimerStore.getState().startBlock(config, { clock: clock() });
            setEditorOpen(false);
          }}
        />
      )}

      {active && (
        <div className="space-y-2">
          <HybridBlockTimer block={active} />
          <HybridBlockBanner block={active} />
        </div>
      )}

      {others.length > 0 && (
        <ul className="space-y-2">
          {others.map((block) => {
            const results = workResults(block);
            const saved = block.resultsSavedAt != null;
            return (
              <li key={block.id} className="rounded-card bg-surface-2 p-3">
                <div className="flex items-center justify-between gap-2">
                  <div className="min-w-0">
                    <p className="truncate text-sm font-semibold text-fg">
                      {t(`workout.hybrid.type_${block.config.type}`)}
                    </p>
                    <p className="label-caps text-fg-subtle">{t(statusKey(block))}</p>
                  </div>
                  <button
                    type="button"
                    onClick={() => useHybridTimerStore.getState().removeBlock(block.id)}
                    aria-label={t('workout.hybrid.remove')}
                    className="flex h-11 w-11 items-center justify-center rounded-pill text-fg-subtle active:bg-hover"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>

                {block.status === 'finished' && results === 0 && (
                  <p className="mt-1 text-xs text-fg-muted">{t('workout.hybrid.no_results')}</p>
                )}

                {results > 0 && (
                  <div className="mt-2 flex items-center gap-2">
                    {saved ? (
                      <span className="flex items-center gap-1.5 text-xs font-semibold text-success">
                        <Check className="h-4 w-4" />
                        {t('workout.hybrid.saved')}
                      </span>
                    ) : (
                      <button
                        type="button"
                        onClick={() => saveResults(block)}
                        className="flex min-h-11 items-center gap-2 rounded-pill bg-accent px-3 text-sm font-bold text-accent-fg active:scale-95"
                      >
                        <Check className="h-4 w-4" />
                        {t('workout.hybrid.save_sets', { count: results })}
                      </button>
                    )}
                  </div>
                )}
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}
