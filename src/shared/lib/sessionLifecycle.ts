// Registro de tareas de cierre de sesión.
//
// Por qué existe: `authStore.signOut` necesitaba tocar el estado de otras
// features (respaldar rutinas, borrar el estado persistido de workout), y lo
// hacía importándolas directamente. Eso creaba dependencias circulares en
// tiempo de ejecución — `auth → workout → auth` y `auth → routine → auth` —
// entre stores de Zustand, que es el peor sitio para tenerlas: el orden de
// inicialización de módulos deja de ser predecible.
//
// Aquí la dependencia se invierte. Este módulo no conoce a nadie; las features
// se registran y `authStore` solo recorre el registro.
//
// El registro NO se puebla solo: lo hace `src/app/sessionTasks.ts`, que es la
// raíz de composición. Es deliberado — si cada store se registrase al
// importarse, una feature que aún no se hubiera cargado (las rutas van con
// `lazy()`) no tendría su tarea registrada y el logout la saltaría en silencio.

import { devError } from './devtools';

/**
 * `pre-signout` corre con la sesión todavía viva: es el único momento en el que
 * quedan credenciales válidas para escribir en el servidor.
 * `cleanup` corre después, para borrados locales que no necesitan sesión.
 */
export type SignOutPhase = 'pre-signout' | 'cleanup';

/**
 * Tarea de cierre de sesión tipada.
 * `run` recibe el `userId` (puede ser null en logout sin sesión activa)
 * y debe ser idempotente / best-effort.
 */
export interface SignOutTask {
  phase: SignOutPhase;
  /** Identifica la tarea en los logs cuando falla. */
  name: string;
  /** Si es `true`, se salta cuando no hay usuario en sesión. */
  requiresUser?: boolean;
  run: (userId: string | null) => void | Promise<void>;
}

const tasks: SignOutTask[] = [];

/**
 * Registra una tarea de signOut.
 * Debe llamarse en `src/app/sessionTasks.ts` al arranque de la app.
 */
export function registerSignOutTask(task: SignOutTask): void {
  tasks.push(task);
}

/**
 * Ejecuta las tareas de una fase en el orden en que se registraron.
 *
 * Todas son best-effort a propósito: un fallo se registra y se sigue. Dejar a
 * alguien con la sesión a medio cerrar porque un respaldo no pudo subir es peor
 * que perder ese respaldo.
 */
export async function runSignOutPhase(phase: SignOutPhase, userId: string | null): Promise<void> {
  for (const task of tasks) {
    if (task.phase !== phase) continue;
    if (task.requiresUser && !userId) continue;
    try {
      await task.run(userId);
    } catch (err) {
      devError(`[GymLog] Tarea de signOut «${task.name}» falló:`, err);
    }
  }
}

/**
 * Tipos de ayuda para registrar tareas con inferencia completa.
 * Evita `as const` manual en cada llamada a `registerSignOutTask`.
 */
export function createPreSignOutTask(
  name: string,
  run: (userId: string) => void | Promise<void>,
): SignOutTask {
  // `requiresUser: true` garantiza que `run` solo se llama con userId no-null.
  // El cast es seguro porque `runSignOutPhase` filtra por `requiresUser`.
  return {
    phase: 'pre-signout',
    name,
    requiresUser: true,
    run: run as (userId: string | null) => void | Promise<void>,
  };
}

export function createCleanupTask(
  name: string,
  run: (userId: string | null) => void | Promise<void>,
  requiresUser = false,
): SignOutTask {
  return { phase: 'cleanup', name, requiresUser, run };
}
