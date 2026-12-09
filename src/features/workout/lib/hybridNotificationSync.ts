import {
  notificationTargetsForBlock,
  type HybridBlockRuntime,
  type HybridPhase,
} from '@features/workout/lib/hybridBlocks';
import {
  cancelHybridNotifications,
  scheduleHybridNotifications,
  type HybridNotificationSpec,
} from '@shared/lib/notifications';

/**
 * Puente entre el motor puro y las notificaciones del sistema.
 *
 * Los textos van fijos en español a propósito (como el resto de alarmas
 * nativas): el aviso puede dispararse con la app cerrada, donde i18next no está
 * cargado. La app en foreground no usa estos textos: muestra su propio banner.
 */

function copyForPhase(phase: HybridPhase): { title: string; body: string } {
  switch (phase) {
    case 'work':
      return { title: 'Trabajo terminado', body: 'Cambio de estación. ¡Sigue así!' };
    case 'rest':
      return { title: 'Descanso terminado', body: 'A por la siguiente ronda 💪' };
    case 'prepare':
      return { title: '¡Empieza el bloque!', body: 'La preparación ha terminado.' };
  }
}

/**
 * ¿El bloque con el que se calculó la sync sigue siendo el vigente? Se compara
 * la posición del reloj: si el bloque se pausó, avanzó o terminó mientras la
 * sync estaba en vuelo, sus avisos ya no valen.
 */
function isSameSnapshot(a: HybridBlockRuntime, b: HybridBlockRuntime | undefined): boolean {
  return (
    b != null &&
    a.status === b.status &&
    a.stepIndex === b.stepIndex &&
    a.stepEndsAt === b.stepEndsAt
  );
}

/**
 * Re-sincroniza los avisos de un bloque: cancela los que tenía programados y
 * programa los que correspondan a su estado actual.
 *
 * Devuelve los ids vigentes para que el store los guarde. Un bloque pausado,
 * terminado o en fase abierta devuelve `[]`: no hay fin que anunciar.
 *
 * `getCurrent` permite descartar resultados obsoletos: si el bloque cambió
 * mientras se programaba, lo recién programado se cancela y no se devuelve.
 *
 * Versión "fuerza": ignora la firma previa y siempre programa para el estado
 * actual. Úsala al montar para asegurar que los bloques running tienen avisos.
 */
export async function syncHybridBlockNotifications(
  block: HybridBlockRuntime,
  nowMs: number,
  getCurrent?: () => HybridBlockRuntime | undefined,
  _force?: boolean,
): Promise<number[]> {
  const stillCurrent = (): boolean => (getCurrent ? isSameSnapshot(block, getCurrent()) : true);

  // Modo forzado: ignora la firma previa y siempre programa para el estado actual.
  // Se usa al montar para asegurar que los bloques running tienen avisos.
  if (_force) {
    if (block.notificationIds.length > 0) {
      await cancelHybridNotifications(block.notificationIds);
    }
    if (block.status !== 'running') return [];
    const targets = notificationTargetsForBlock(block, nowMs);
    if (targets.length === 0) return [];
    const specs: HybridNotificationSpec[] = targets.map((target) => {
      const step = block.timeline[target.stepIndex];
      const copy = copyForPhase(step?.phase ?? 'work');
      return { id: target.id, atMs: target.atMs, ...copy };
    });
    const ids = await scheduleHybridNotifications(specs);
    return ids;
  }

  // Modo normal: comportamiento original con comparación de firma.
  if (!stillCurrent()) return [];

  if (block.notificationIds.length > 0) {
    await cancelHybridNotifications(block.notificationIds);
  }
  if (block.status !== 'running') return [];

  const targets = notificationTargetsForBlock(block, nowMs);
  if (targets.length === 0) return [];

  const specs: HybridNotificationSpec[] = targets.map((target) => {
    const step = block.timeline[target.stepIndex];
    const copy = copyForPhase(step?.phase ?? 'work');
    return { id: target.id, atMs: target.atMs, ...copy };
  });

  const ids = await scheduleHybridNotifications(specs);

  if (!stillCurrent()) {
    if (ids.length > 0) await cancelHybridNotifications(ids);
    return [];
  }

  return ids;
}

/**
 * Cola por bloque: dos syncs del mismo bloque nunca se solapan, de modo que la
 * cancelación de una no puede pisar la programación de otra. La siguiente
 * espera a que la anterior termine (resuelva o falle).
 */
const queues = new Map<string, Promise<number[]>>();

/** Solo para tests: limpia la cola de serialización entre pruebas. */
export function __testOnly_clearQueues(): void {
  queues.clear();
}

export function requestHybridNotificationSync(
  block: HybridBlockRuntime,
  nowMs: number,
  getCurrent?: () => HybridBlockRuntime | undefined,
): Promise<number[]> {
  const previous = queues.get(block.id) ?? Promise.resolve<number[]>([]);
  const next = previous
    .catch(() => [] as number[])
    .then(() => syncHybridBlockNotifications(block, nowMs, getCurrent));
  queues.set(block.id, next);

  const cleanup = (): void => {
    if (queues.get(block.id) === next) queues.delete(block.id);
  };
  void next.then(cleanup, cleanup);

  return next;
}

/**
 * Cancela los avisos persistidos de todos los bloques. Se llama al montar,
 * antes de rehidratar: los ids guardados corresponden a la sesión anterior y
 * dejarlos vivos haría sonar avisos de un entreno que ya no existe.
 */
export async function cancelPersistedHybridNotifications(
  blocks: Record<string, HybridBlockRuntime>,
): Promise<void> {
  const ids = Object.values(blocks).flatMap((block) => block.notificationIds);
  if (ids.length > 0) await cancelHybridNotifications(ids);
}
