import { useCallback, useEffect, useRef } from 'react';
import { useTranslation } from 'react-i18next';
import {
  cancelPersistedHybridNotifications,
  requestHybridNotificationSync,
  syncHybridBlockNotifications,
} from '@features/workout/lib/hybridNotificationSync';
import { useVisibilityPausedInterval } from '@shared/hooks/useVisibilityPausedInterval';
import { playTimerComplete } from '@shared/lib/alarm';
import { impact, ImpactStyle } from '@shared/lib/haptics';
import { useHybridTimerStore } from '@features/workout/stores/hybridTimerStore';
import { cancelHybridNotifications } from '@shared/lib/notifications';
import type { HybridClock } from '@features/workout/lib/hybridBlocks';
import type { HybridChime } from '@features/workout/stores/hybridTimerStore';
import { useSettingsStore } from '@shared/stores/settingsStore';
import { hybridNotificationId } from '@features/workout/lib/hybridBlocks';

/**
 * Motor global de los bloques híbridos. Se monta **una sola vez** en `Layout`
 * para que los cronómetros sigan corriendo al cambiar de pestaña.
 *
 * Reparto de responsabilidades:
 *  · El store aplica transiciones puras y solo llama a `set` cuando algo cambia.
 *  · Este hook late cada ~500 ms, pide un tick y suena el aviso in-app.
 *  · Los avisos nativos se sincronizan con una **suscripción al store**, no con
 *    el tick: pausar, reanudar, saltar o abortar desde la UI reprograma aunque
 *    el intervalo esté apagado.
 *
 * `now` y `remaining` no viven en el store: se derivan de marcas absolutas. Un
 * contador que se incrementa perdería justo los segundos en que el WebView
 * congela los intervalos.
 */

function nowClock(): HybridClock {
  return { now: Date.now(), mono: performance.now() };
}

export function useHybridTimerEngine(): void {
  const { t } = useTranslation();

  // --- Refs ---
  // signatures inicializada en {} al montar (FIX 1 paso 1)
  const signatures = useRef<Record<string, string>>({});

  // hasRunning desde el store: controla el intervalo visual 500 ms.
  // La subscripción FIX 2 es independiente y funciona aunque hayaRunning sea false.
  const hasRunning = useHybridTimerStore((state) =>
    Object.values(state.blocks).some((block) => block.status === 'running'),
  );

  // --- Callbacks ---

  /**
   * onChime — FIX 3: conserva el cancelExact nativo del paso.
   * No se añaden campos muertos (notifiedStepKey, foregroundCancelledStep).
   */
  const onChime = useCallback(
    (chime: HybridChime) => {
      playTimerComplete();
      void impact(ImpactStyle.Medium);
      // Cancela el ID nativo exacto de este paso: híbrido + foreground
      void cancelHybridNotifications([hybridNotificationId(chime.blockId, chime.stepIndex)]);
      useSettingsStore
        .getState()
        .add(
          chime.phase === 'rest' ? t('workout.hybrid.rest_over') : t('workout.hybrid.step_over'),
          '',
        );
    },
    [t],
  );

  const runTick = useCallback(() => {
    const result = useHybridTimerStore.getState().tick(nowClock());
    for (const chime of result.chimes) onChime(chime);
  }, [onChime]);

  // --- useVisibilityPausedInterval ---
  // Lanza runTick cada ~500 ms cuando el bloque está running.
  // FIX 2: la subscripción al store es independiente y trabaja aunque el
  // intervalo esté apagado (sin hasRunning).
  useVisibilityPausedInterval(runTick, 500, hasRunning);

  // --- useEffect de montaje ---
  useEffect(() => {
    let disposed = false;
    let unsubscribe: (() => void) | null = null;

    const start = async (): Promise<void> => {
      // ── FIX 1 — Montaje: reprogramar avisos de bloques running ──────
      // Step 1: reset de firmas
      signatures.current = {};

      // Step 2: cancelar avisos persistidos de la sesión anterior
      const persisted = useHybridTimerStore.getState().blocks;
      await cancelPersistedHybridNotifications(persisted);
      if (disposed) return;

      // Step 3: rehidratar runtimes de los bloques
      useHybridTimerStore.getState().rehydrate(nowClock());
      if (disposed) return;

      // Step 4: para cada bloque rehidratado con status === 'running',
      //    llamar a syncHybridBlockNotifications con _force=true y guardar IDs
      const currentBlocks = useHybridTimerStore.getState().blocks;
      for (const [id, block] of Object.entries(currentBlocks)) {
        if (block.status === 'running') {
          // _force=true ignora firma previa y siempre programa para el estado actual
          const getter = () => useHybridTimerStore.getState().blocks[id];
          const newIds = await syncHybridBlockNotifications(block, Date.now(), getter, true);
          useHybridTimerStore.getState().setNotificationIds(id, newIds, {
            status: block.status,
            stepIndex: block.stepIndex,
            stepEndsAt: block.stepEndsAt,
          });
        } else if (block.notificationIds.length > 0) {
          // Step 5: bloques paused/finished/aborted con IDs → cancelar sus IDs persistidos
          void cancelHybridNotifications(block.notificationIds);
        }
      }
      // Step 6: NO llamar reconcile — la subscripción FIX 2 se encargará

      // ── FIX 2 — Suscripción persistente al store (fuera del intervalo) ─
      // Esta subscripción debe funcionar aunque el intervalo esté apagado
      // (sin hasRunning). Reacciona a cambios de status, stepIndex, phase y
      // notificationIds por bloque.
      // Usamos .then() chains en lugar de await para evitar TS1308 en callbacks no async.
      // Importante: el callback maneja `prev` indefinido (bloques nuevos o removidos).
      unsubscribe = useHybridTimerStore.subscribe(
        (state, prevState) => {
          // Detectar bloques con cambios relevantes
          const changedBlocks: string[] = [];
          for (const [id, block] of Object.entries(state.blocks)) {
            const prev = prevState.blocks[id];
            if (
              prev &&
              prev.status === block.status &&
              prev.stepIndex === block.stepIndex &&
              // Comparar phase usando el paso actual de la timeline
              prev.timeline[prev.stepIndex]?.phase === block.timeline[block.stepIndex]?.phase &&
              JSON.stringify(prev.notificationIds) === JSON.stringify(block.notificationIds)
            ) {
              continue; // Ningún cambio relevante en este bloque
            }
            changedBlocks.push(id);
          }

          for (const id of changedBlocks) {
            const block = state.blocks[id];
            const prev = prevState.blocks[id];

            if (!block) continue;

            // Transiciones de status (prev puede ser undefined para bloques nuevos)
            if (prev?.status !== block.status) {
              if (block.status === 'paused' && prev?.status === 'running') {
                // paused ← running → cancelar IDs exactos del bloque
                if (block.notificationIds.length > 0) {
                  void cancelHybridNotifications(block.notificationIds);
                }
              } else if (block.status === 'running' && prev?.status === 'paused') {
                // running ← paused → forceSyncRunningBlockIds + setNotificationIds
                requestHybridNotificationSync(block, Date.now(), undefined).then((newIds) => {
                  useHybridTimerStore.getState().setNotificationIds(block.id, newIds, {
                    status: block.status,
                    stepIndex: block.stepIndex,
                    stepEndsAt: block.stepEndsAt,
                  });
                });
              } else if (block.status === 'finished' || block.status === 'aborted') {
                // abortBlock / removeBlock → cancelar todos sus IDs
                if (block.notificationIds.length > 0) {
                  void cancelHybridNotifications(block.notificationIds);
                }
              }
            }

            // running → running con cambio de stepIndex o phase (skip/complete phase)
            if (
              block.status === 'running' &&
              prev?.status === 'running' &&
              (block.stepIndex !== prev?.stepIndex ||
                block.timeline[block.stepIndex]?.phase !== prev?.timeline[prev.stepIndex]?.phase)
            ) {
              // Cancelar el ID nativo exacto del paso anterior usando hybridNotificationId
              if (prev?.stepIndex != null && prev.notificationIds.length > 0) {
                void cancelHybridNotifications([hybridNotificationId(prev.id, prev.stepIndex)]);
              }
              // Reprogramar para el nuevo estado
              requestHybridNotificationSync(block, Date.now(), undefined).then((newIds) => {
                useHybridTimerStore.getState().setNotificationIds(block.id, newIds, {
                  status: block.status,
                  stepIndex: block.stepIndex,
                  stepEndsAt: block.stepEndsAt,
                });
              });
            }

            // removeBlock (el bloque desaparece) → cancelar sus IDs de prevState
            if (!state.blocks[id] && prev?.notificationIds.length > 0) {
              void cancelHybridNotifications(prev.notificationIds);
            }
          }
          // FIX 2: no llamar reconcile — todo se maneja en la subscripción
        },
        // Nota: esta subscripción es persistente e independiente del intervalo.
        // Funciona aunque hasRunning sea false.
      );
    };

    void start();

    return () => {
      disposed = true;
      if (unsubscribe) unsubscribe();
    };
    // Depósito vacío: start es idempotente y gestiona su propio cleanup
  }, []);
}
