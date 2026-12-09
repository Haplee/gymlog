import { create } from 'zustand';
import { persist, createJSONStorage } from 'zustand/middleware';
import {
  advanceBlockRuntime,
  buildTimeline,
  completeOpenPhase,
  createBlockRuntime,
  pauseBlockRuntime,
  rehydrateBlockRuntime,
  resumeBlockRuntime,
  skipStepRuntime,
  type HybridBlockConfig,
  type HybridBlockRuntime,
  type HybridBlockStatus,
  type HybridClock,
  type HybridPhase,
} from '@features/workout/lib/hybridBlocks';
import { useRestTimerStore } from './restTimerStore';

/**
 * Estado de los bloques híbridos (AMRAP, circuito, intervalos y test por
 * tiempo).
 *
 * Deliberadamente **separado** de `workoutStore`: aquí vive el reloj y allí las
 * series. Mezclarlos habría hecho que cada tick del motor reescribiera la
 * sesión entera en `localStorage` —`workoutStore` se persiste en cada tecla— y
 * que borrar el borrador de entrenamiento se llevara por delante cronómetros en
 * marcha.
 *
 * Todo el estado es JSON-safe a propósito (objetos y arrays, ningún `Map`,
 * `Set`, `Date` ni función): es lo que permite persisitirlo y rehidratarlo sin
 * sorpresas. Las transiciones de tiempo viven en `lib/hybridBlocks.ts`; este
 * store solo las aplica y decide qué bloque está activo.
 */

/** Aviso de paso completado que el motor debe sonar en foreground. */
export interface HybridChime {
  blockId: string;
  stepIndex: number;
  key: string;
  phase: HybridPhase;
  round: number;
}

export interface HybridTickResult {
  /** `true` si algún bloque cambió de estado; sin cambios no se re-renderiza. */
  changed: boolean;
  chimes: HybridChime[];
  /** Bloques cuyo paso o estado cambió: el motor re-sincroniza sus avisos. */
  resyncBlockIds: string[];
  finishedBlockIds: string[];
}

export interface StartBlockOptions {
  /** Id explícito (tests, reanudar un bloque concreto). */
  id?: string;
  clock: HybridClock;
}

/** Estado con el que se calcularon unos ids: si cambió, no se aplican. */
export interface NotificationSnapshot {
  status: HybridBlockStatus;
  stepIndex: number;
  stepEndsAt: number | null;
}

interface HybridTimerState {
  blocks: Record<string, HybridBlockRuntime>;
  /** Bloque que la UI enfoca. Solo uno puede estar `running` a la vez. */
  activeBlockId: string | null;
  /**
   * Siguiente índice estable de bloque. Se persiste para que borrar un bloque
   * no haga que el siguiente reutilice su `blockIndex` (las series guardadas de
   * ambos quedarían mezcladas).
   */
  nextBlockIndex: number;

  /**
   * Crea y arranca un bloque. Pausa cualquier otro que estuviera corriendo y
   * para el descanso legacy: un bloque híbrido es el dueño único del descanso.
   */
  startBlock: (config: HybridBlockConfig, opts: StartBlockOptions) => HybridBlockRuntime;
  pauseBlock: (id: string, clock: HybridClock) => void;
  resumeBlock: (id: string, clock: HybridClock) => void;
  /** Cierra a mano la fase abierta actual (test sin tope, intervalo por distancia). */
  completePhase: (id: string, clock: HybridClock) => void;
  skipPhase: (id: string, clock: HybridClock) => void;
  /** Aborta el bloque sin guardar lo que faltaba. */
  abortBlock: (id: string) => void;
  removeBlock: (id: string) => void;

  /** Un tick del motor. No toca nada si no hay transiciones reales. */
  tick: (clock: HybridClock) => HybridTickResult;
  /** Recomputa índices y pausas al abrir la app. Limpia los ids de avisos. */
  rehydrate: (clock: HybridClock) => void;

  setNotificationIds: (id: string, ids: number[], expected?: NotificationSnapshot) => void;
  /** Marca que los resultados del bloque ya se volcaron al entreno. */
  markResultsSaved: (id: string) => void;

  clearPersistedState: () => void;
}

function resolveActiveId(
  blocks: Record<string, HybridBlockRuntime>,
  current: string | null,
): string | null {
  if (current) {
    const block = blocks[current];
    if (block && (block.status === 'running' || block.status === 'paused')) return current;
  }
  const running = Object.values(blocks).find((block) => block.status === 'running');
  if (running) return running.id;
  const paused = Object.values(blocks).find((block) => block.status === 'paused');
  return paused?.id ?? null;
}

const EMPTY_BLOCKS: Record<string, HybridBlockRuntime> = {};

export const useHybridTimerStore = create<HybridTimerState>()(
  persist(
    (set, get) => ({
      blocks: EMPTY_BLOCKS,
      activeBlockId: null,
      nextBlockIndex: 0,

      startBlock: (config, { id, clock }) => {
        // La timeline es la fuente de verdad y valida la configuración: si el
        // AMRAP no tiene tope o el circuito no tiene estaciones, esto lanza y
        // no se persiste un bloque roto.
        const timeline = buildTimeline(config);
        const blockId = id ?? crypto.randomUUID();
        // El índice se asigna una sola vez y viaja con el bloque: la posición
        // en la lista de la UI no sirve (cambia al borrar otros bloques).
        const blockIndex = config.blockIndex ?? get().nextBlockIndex;
        const nextBlockIndex = Math.max(get().nextBlockIndex, blockIndex + 1);

        const blocks = { ...get().blocks };
        // Un solo dueño del reloj: iniciar otro bloque pausa el que corría en
        // vez de dejar dos contando a la vez.
        for (const [otherId, other] of Object.entries(blocks)) {
          if (otherId !== blockId && other.status === 'running') {
            blocks[otherId] = pauseBlockRuntime(other, clock);
          }
        }

        const runtime = createBlockRuntime(blockId, { ...config, blockIndex }, timeline, clock);
        blocks[blockId] = runtime;

        // El descanso legacy deja de sonar: a partir de aquí el descanso lo
        // marcan los pasos `rest` del bloque.
        useRestTimerStore.getState().stop();

        set({ blocks, activeBlockId: blockId, nextBlockIndex });
        return runtime;
      },

      pauseBlock: (id, clock) => {
        const blocks = get().blocks;
        const block = blocks[id];
        if (!block || block.status !== 'running') return;
        set({ blocks: { ...blocks, [id]: pauseBlockRuntime(block, clock) } });
      },

      resumeBlock: (id, clock) => {
        const blocks = get().blocks;
        const block = blocks[id];
        if (!block || block.status !== 'paused') return;

        const nextBlocks = { ...blocks };
        // Reanudar uno pausa cualquier otro que estuviera corriendo: sigue
        // habiendo un único bloque activo.
        for (const [otherId, other] of Object.entries(nextBlocks)) {
          if (otherId !== id && other.status === 'running') {
            nextBlocks[otherId] = pauseBlockRuntime(other, clock);
          }
        }
        nextBlocks[id] = resumeBlockRuntime(block, clock);
        set({ blocks: nextBlocks, activeBlockId: id });
      },

      completePhase: (id, clock) => {
        const blocks = get().blocks;
        const block = blocks[id];
        if (!block) return;
        const { block: next } = completeOpenPhase(block, clock);
        set({
          blocks: { ...blocks, [id]: next },
          activeBlockId: resolveActiveId({ ...blocks, [id]: next }, get().activeBlockId),
        });
      },

      skipPhase: (id, clock) => {
        const blocks = get().blocks;
        const block = blocks[id];
        if (!block) return;
        const next = skipStepRuntime(block, clock);
        set({
          blocks: { ...blocks, [id]: next },
          activeBlockId: resolveActiveId({ ...blocks, [id]: next }, get().activeBlockId),
        });
      },

      abortBlock: (id) => {
        const blocks = get().blocks;
        const block = blocks[id];
        if (!block) return;
        const next: HybridBlockRuntime = {
          ...block,
          status: 'aborted',
          stepStartedAt: null,
          stepEndsAt: null,
          pausedRemainingMs: null,
        };
        const nextBlocks = { ...blocks, [id]: next };
        set({
          blocks: nextBlocks,
          activeBlockId: resolveActiveId(nextBlocks, get().activeBlockId),
        });
      },

      removeBlock: (id) => {
        const blocks = get().blocks;
        if (!blocks[id]) return;
        const next = { ...blocks };
        delete next[id];
        set({ blocks: next, activeBlockId: resolveActiveId(next, get().activeBlockId) });
      },

      tick: (clock) => {
        const current = get().blocks;
        let nextBlocks: Record<string, HybridBlockRuntime> | null = null;
        const chimes: HybridChime[] = [];
        const resyncBlockIds: string[] = [];
        const finishedBlockIds: string[] = [];

        for (const [id, block] of Object.entries(current)) {
          if (block.status !== 'running') continue;
          const outcome = advanceBlockRuntime(block, clock);
          if (!outcome.changed) continue;

          if (!nextBlocks) nextBlocks = { ...current };
          nextBlocks[id] = outcome.block;
          resyncBlockIds.push(id);
          if (outcome.finished) finishedBlockIds.push(id);

          if (outcome.chimeKey) {
            const step = block.timeline[block.stepIndex];
            chimes.push({
              blockId: id,
              stepIndex: block.stepIndex,
              key: outcome.chimeKey,
              phase: step?.phase ?? 'work',
              round: step?.round ?? 1,
            });
          }
        }

        if (!nextBlocks) {
          return { changed: false, chimes, resyncBlockIds, finishedBlockIds };
        }

        set({
          blocks: nextBlocks,
          activeBlockId: resolveActiveId(nextBlocks, get().activeBlockId),
        });

        return { changed: true, chimes, resyncBlockIds, finishedBlockIds };
      },

      rehydrate: (clock) => {
        const current = get().blocks;
        const next: Record<string, HybridBlockRuntime> = {};
        for (const [id, block] of Object.entries(current)) {
          next[id] = rehydrateBlockRuntime(block, clock);
        }
        set({ blocks: next, activeBlockId: resolveActiveId(next, get().activeBlockId) });
      },

      setNotificationIds: (id, ids, expected) => {
        const blocks = get().blocks;
        const block = blocks[id];
        if (!block) return;
        // Una sync lenta no puede escribir ids de un estado que ya no existe.
        if (
          expected &&
          (block.status !== expected.status ||
            block.stepIndex !== expected.stepIndex ||
            block.stepEndsAt !== expected.stepEndsAt)
        ) {
          return;
        }
        // Si los ids son los mismos, no se toca nada.
        if (
          block.notificationIds.length === ids.length &&
          block.notificationIds.every((value, index) => value === ids[index])
        ) {
          return;
        }
        set({ blocks: { ...blocks, [id]: { ...block, notificationIds: ids } } });
      },

      markResultsSaved: (id) => {
        const blocks = get().blocks;
        const block = blocks[id];
        if (!block) return;
        set({ blocks: { ...blocks, [id]: { ...block, resultsSavedAt: Date.now() } } });
      },

      clearPersistedState: () =>
        set({ blocks: EMPTY_BLOCKS, activeBlockId: null, nextBlockIndex: 0 }),
    }),
    {
      name: 'gymlog-hybrid-timer',
      version: 1,
      storage: createJSONStorage(() => localStorage),
      partialize: (state) => ({
        blocks: state.blocks,
        activeBlockId: state.activeBlockId,
        nextBlockIndex: state.nextBlockIndex,
      }),
    },
  ),
);
