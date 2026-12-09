/**
 * IDs de las notificaciones nativas de bloques híbridos.
 *
 * Módulo puro y compartido: `notifications.ts` (canal y cancelación) y
 * `hybridBlocks.ts` (cálculo de límites) tienen que usar exactamente el mismo
 * rango. Tenerlo aquí evita que `shared` dependa de `features`.
 *
 * El rango 993000–993899 queda reservado y no pisa los IDs fijos (990xxx), los
 * genéricos (992000–992999) ni los recordatorios de rutina (991001–991007).
 */

export const HYBRID_NOTIF_ID_MIN = 993000;
export const HYBRID_NOTIF_ID_SPAN = 900;

/** Hash FNV-1a de 32 bits: determinista y sin dependencias. */
export function hashHybridKey(input: string): number {
  let hash = 0x811c9dc5;
  for (let i = 0; i < input.length; i += 1) {
    hash ^= input.charCodeAt(i);
    hash = Math.imul(hash, 0x01000193);
  }
  return hash >>> 0;
}

/** ID estable dentro del rango reservado para `blockId + stepIndex`. */
export function hybridNotificationId(blockId: string, stepIndex: number): number {
  return HYBRID_NOTIF_ID_MIN + (hashHybridKey(`${blockId}:${stepIndex}`) % HYBRID_NOTIF_ID_SPAN);
}
