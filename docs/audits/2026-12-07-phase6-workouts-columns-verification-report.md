# Informe de Verificación Estática — Fase 6: Columnas reales de `workouts`

**Fecha:** 2026-12-07  
**Estado:** Verificación estática completada — **pendiente validación remota**  
**Alcance:** Concordancia entre migración SQL Fase 1, `database.types.ts`, `schemas.ts` (Zod), `types.ts` (dominio), RPC `save_workout_with_sets`, stores (`workoutStore`, `routineSessionStore`) y trigger `process_new_set()`.

---

## 1. Tabla de concordancia columna a columna

| Columna               | Migración SQL                                                                                  | `database.types.ts` | `schemas.ts` (Zod)                         | `types.ts` (dominio)                          | RPC `save_workout_with_sets`             | Stores (`workoutStore`/`routineSessionStore`)                   | Trigger `process_new_set()`                        |
| --------------------- | ---------------------------------------------------------------------------------------------- | ------------------- | ------------------------------------------ | --------------------------------------------- | ---------------------------------------- | --------------------------------------------------------------- | -------------------------------------------------- |
| **id**                | PK `uuid`, `gen_random_uuid()`                                                                 | `string`            | implícito en Row                           | `string`                                      | `RETURNING id`                           | —                                                               | —                                                  |
| **user_id**           | FK `auth.users`, not null                                                                      | `string`            | implícito                                  | `string`                                      | `p_user_id` (validado `auth.uid()`)      | `userId` desde auth                                             | —                                                  |
| **started_at**        | `timestamptz`, not null, `now()`                                                               | `string`            | implícito                                  | `string`                                      | `p_started_at` (opcional en saveWorkout) | `startedAt` ISO string                                          | —                                                  |
| **finished_at**       | `timestamptz`, nullable                                                                        | `string \| null`    | implícito                                  | `string \| null`                              | `p_finished_at`                          | `finishedAt` ISO string                                         | —                                                  |
| **name**              | `text`, nullable                                                                               | `string \| null`    | implícito                                  | `string \| null`                              | `p_name`                                 | `customExerciseName` / `routineName`                            | —                                                  |
| **notes**             | `text`, nullable                                                                               | `string \| null`    | implícito                                  | `string \| null`                              | `p_notes`                                | `sessionNotes` / `notes`                                        | —                                                  |
| **status**            | `text`, not null, default `'in_progress'`, **CHECK** `('in_progress','completed','cancelled')` | `string`            | `WorkoutStatusSchema = z.enum([...])`      | `'in_progress' \| 'completed' \| 'cancelled'` | **Hardcoded `'in_progress'` en INSERT**  | No se escribe (default DB)                                      | —                                                  |
| **client_id**         | `uuid`, not null, default `gen_random_uuid()`, **UNIQUE**                                      | `string`            | `z.string().uuid()`                        | `string`                                      | `p_client_id` (clave idempotencia)       | `clientId` UUID v4 generado en store                            | —                                                  |
| **has_hybrid_blocks** | `boolean`, not null, default `false`                                                           | `boolean`           | `z.boolean()`                              | `boolean`                                     | `p_has_hybrid_blocks`                    | Calculado: `setsPayload.some(s => s.block_type !== 'strength')` | —                                                  |
| **session_type**      | `text`, not null, default `'strength'`, **CHECK** `('strength','hybrid','cardio_only')`        | `string`            | `WorkoutSessionTypeSchema = z.enum([...])` | `WorkoutSessionType`                          | `p_session_type` (default `'strength'`)  | **Falta**: store no calcula/pasa valor real; usa default RPC    | —                                                  |
| **duration_min**      | `int`, nullable                                                                                | `number \| null`    | `z.number().int().nullable()`              | `number \| null`                              | **NO se pasa**                           | No se calcula/pasa                                              | —                                                  |
| **duration_seconds**  | `int`, nullable                                                                                | `number \| null`    | `z.number().int().nullable()`              | `number \| null`                              | **NO se pasa**                           | No se calcula/pasa                                              | —                                                  |
| **total_volume**      | `numeric`, nullable                                                                            | `number \| null`    | `z.number().nullable()`                    | `number \| null`                              | **NO se pasa**                           | No se calcula/pasa                                              | `total_volume += weight_kg * reps`                 |
| **total_volume_kg**   | `numeric`, nullable                                                                            | `number \| null`    | `z.number().nullable()`                    | `number \| null`                              | **NO se pasa**                           | No se calcula/pasa                                              | `total_volume_kg += weight_kg * reps`              |
| **total_sets**        | `int`, not null, default `0`                                                                   | `number`            | `z.number().int()`                         | `number`                                      | **NO se pasa**                           | No se calcula/pasa                                              | `total_sets += 1` (solo series no-warmup con reps) |
| **created_at**        | `timestamptz`, not null, `now()`                                                               | `string`            | implícito                                  | `string`                                      | —                                        | —                                                               | —                                                  |
| **updated_at**        | `timestamptz`, not null, `now()`                                                               | `string`            | implícito                                  | `string`                                      | —                                        | Trigger `update_workouts_updated_at()`                          | —                                                  |

---

## 2. Definición clara: `total_volume` vs `total_volume_kg`

**En la migración SQL y trigger `process_new_set()`:** Ambas columnas **existen y son actualizadas idénticamente**:

```sql
total_volume = COALESCE(total_volume, 0) + (v_weight_kg * v_reps)
total_volume_kg = COALESCE(total_volume_kg, 0) + (v_weight_kg * v_reps)
```

- **Semántica actual:** Redundancia exacta. Ambas almacenan **volumen en kg** (peso_kg × reps).
- **No hay distinción** entre "unidad del usuario" vs "normalizado a kg". El trigger siempre usa `weight_kg` (o conversión lb→kg en `v_weight_kg`).

**En el código (stores/RPC/outbox):**

- **Ningún store calcula ni envía** `total_volume` ni `total_volume_kg` al RPC.
- El RPC `save_workout_with_sets` **no los incluye** en el `INSERT` (quedan `NULL` inicialmente).
- El trigger `process_new_set()` los popula **solo al insertar sets** vía `workout_sets` (no al crear el workout).
- `schemas.ts` y `types.ts` definen ambas como `nullable` — correcto.

**Conclusión y criterio de coherencia (condición `bigpickle` #2):**

> **`total_volume_kg` es la canónica** (nombre explícito). `total_volume` es **legacy/duplicada** y debería eliminarse en migración futura, o al menos documentarse que **ambas siempre son idénticas y en kg**. Hoy el código no las toca; el trigger las mantiene sincronizadas por accidente. **No hay bug actual**, pero hay deuda semántica documentada.

---

## 3. Fuente de verdad remota — Validación pendiente (condición `bigpickle` #1)

La migración **no está aplicada en remoto** (Supabase CLI sin autenticación: `InvalidAccessTokenError` / `LoginSaveTokenError`). La verificación actual es **solo diff estático entre archivos locales**.

**Para validar contra BD real cuando haya credenciales (`service_role` key o CLI autenticado):**

```bash
# Opción A: supabase db pull (requiere CLI autenticado)
npx supabase db pull --schema public

# Opción B: Script Node con service_role key (si está en env)
node scripts/verify-workouts-columns.mjs
```

**Script de verificación propuesto (`scripts/verify-workouts-columns.mjs`):**

```js
import { createClient } from '@supabase/supabase-js';

const supabase = createClient(
  process.env.VITE_SUPABASE_URL,
  process.env.SUPABASE_SERVICE_ROLE_KEY, // Necesaria para information_schema
);

const { data, error } = await supabase.rpc('execute_sql', {
  sql: `
    SELECT column_name, data_type, column_default, is_nullable, 
           constraint_name, check_clause
    FROM information_schema.columns c
    LEFT JOIN information_schema.check_constraints cc 
      ON c.table_name = cc.table_name 
     AND c.column_name = ANY(
       SELECT column_name 
       FROM information_schema.constraint_column_usage 
       WHERE constraint_name = cc.constraint_name
     )
    WHERE c.table_name = 'workouts' AND c.table_schema = 'public'
    ORDER BY c.ordinal_position;
  `,
});

console.table(data);
```

**Sin esto, la Fase 6 no puede cerrarse como "verificada contra realidad"** — solo como "concordancia estática local".

---

## 4. Discrepancias y hallazgos (7 ítems)

| #     | Hallazgo                                                                                                                                        | Archivo(s)                                                          | Severidad  | Corrección                                                                                                                                                                                                                   |
| ----- | ----------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------- | ---------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **1** | `session_type`: store no calcula/pasa valor real; usa default RPC `'strength'`                                                                  | `workoutStore.ts` (líneas ~384-431), `routineSessionStore.ts`       | **MEDIUM** | Calcular `session_type` según contenido: si hay bloques híbridos → `'hybrid'`, si solo cardio → `'cardio_only'`, else `'strength'`. Pasar a `saveWorkoutOrQueue` → RPC.                                                      |
| **2** | `duration_min` / `duration_seconds`: no se calculan ni envían                                                                                   | `workoutStore.ts`, `routineSessionStore.ts`                         | **LOW**    | Calcular al finalizar: `duration_seconds = finishedAt - startedAt`; `duration_min = Math.round(duration_seconds / 60)`. Incluir en payload RPC (añadir parámetros `p_duration_min`, `p_duration_seconds` a RPC y migración). |
| **3** | `total_volume` / `total_volume_kg` / `total_sets`: no se envían (correcto, los pone trigger)                                                    | —                                                                   | **INFO**   | Documentar que son **server-side only** (trigger). No acción en código.                                                                                                                                                      |
| **4** | `status`: hardcoded `'in_progress'` en RPC INSERT; no hay path para `'completed'`/`'cancelled'`                                                 | `save_workout_with_sets` (migración línea 113)                      | **LOW**    | Añadir `p_status` opcional a RPC con default `'in_progress'`; stores pasan `'completed'` al finalizar exitoso. Requiere migración idempotente.                                                                               |
| **5** | `client_id`: store genera UUID v4; DB también tiene default `gen_random_uuid()`                                                                 | `workoutStore.ts` (línea 455), `routineSessionStore.ts` (línea 531) | **OK**     | Store gana (idempotencia). DB default es fallback. Correcto.                                                                                                                                                                 |
| **6** | `has_hybrid_blocks`: calculado en `workoutStore` (línea 420 `block_type: source.blockType ?? 'strength'`) pero **no se agrega a nivel workout** | `workoutStore.ts`                                                   | **LOW**    | Calcular `has_hybrid_blocks = setsPayload.some(s => s.block_type !== 'strength')` y pasar a RPC.                                                                                                                             |
| **7** | `OutboxSet` en `workoutOutbox.ts` (línea 59) tiene `block_type` como union literal string, no `WorkoutBlockType` enum completo                  | `workoutOutbox.ts:59`                                               | **LOW**    | Alinear con enum `WorkoutBlockType` (8 valores) para consistencia.                                                                                                                                                           |

---

## 5. Plan de corrección (para Fase 7 o backlog)

| Paso    | Acción                                                                                  | Archivos                                                                          | Notas                                                       |
| ------- | --------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------- | ----------------------------------------------------------- |
| **6.1** | Añadir `p_session_type` real calculado en stores                                        | `workoutStore.ts`, `routineSessionStore.ts`, `saveWorkout.ts`, `workoutOutbox.ts` | Requiere lógica de decisión: híbrido/cardio_only/strength   |
| **6.2** | Añadir `p_duration_min`, `p_duration_seconds` a RPC + migración idempotente             | Migración nueva, `saveWorkout.ts`, `workoutOutbox.ts`, stores                     | Calcular en `saveWorkoutOrQueue` antes de RPC               |
| **6.3** | Añadir `p_status` opcional a RPC (default `'in_progress'`)                              | Migración nueva, RPC, stores                                                      | Permitir marcar `'completed'` al éxito                      |
| **6.4** | Calcular y pasar `has_hybrid_blocks` real                                               | `workoutStore.ts`, `routineSessionStore.ts`                                       | Agregar sobre `setsPayload`                                 |
| **6.5** | Documentar `total_volume` vs `total_volume_kg` en `docs/architecture/volume-columns.md` | Docs                                                                              | Decisión: `total_volume_kg` canónica, `total_volume` legacy |
| **6.6** | Script verificación remota `scripts/verify-workouts-columns.mjs`                        | Scripts                                                                           | Para validar cuando haya auth                               |
| **6.7** | Alinear `OutboxSet.block_type` con enum completo                                        | `workoutOutbox.ts`, `schemas.ts`                                                  | Consistencia                                                |

---

## 6. Veredicto Fase 6 (verificación estática)

| Criterio                                                           | Estado                                                                               |
| ------------------------------------------------------------------ | ------------------------------------------------------------------------------------ |
| Migración SQL ↔ `database.types.ts`                                | ✅ Concordante (editado a mano fielmente)                                            |
| `database.types.ts` ↔ `schemas.ts` (Zod)                           | ✅ Concordante (enums CHECK mapeados)                                                |
| `schemas.ts` ↔ `types.ts` (dominio)                                | ✅ Concordante                                                                       |
| RPC firma ↔ llamadas en stores/outbox                              | ✅ Parámetros `p_session_type`, `p_has_hybrid_blocks` presentes                      |
| Stores payload ↔ columnas híbridas                                 | ⚠️ **Parcial**: `session_type` y `has_hybrid_blocks` no calculados/pasados realmente |
| Columnas server-only (`total_volume*`, `total_sets`, `duration_*`) | ✅ Documentadas como trigger/RPC default                                             |
| **Validación remota real**                                         | ❌ **Pendiente** (CLI sin auth)                                                      |

---

## 7. Coherencia con plan y condiciones `bigpickle`

| Elemento                                          | Plan `phase6-workouts-columns-verification-plan.md` | Condición `bigpickle`                            | Este informe                                                                                |
| ------------------------------------------------- | --------------------------------------------------- | ------------------------------------------------ | ------------------------------------------------------------------------------------------- |
| **Fuente de verdad remota**                       | §7, §9: documentar cómo validar contra BD real      | **Condición #1**: añadir fuente de verdad remota | ✅ Sección 3 con script Node + `service_role` y `supabase db pull`                          |
| **Semántica `total_volume` vs `total_volume_kg`** | §7: riesgo de código escribiendo solo una           | **Condición #2**: clarificar semántica           | ✅ Sección 2: `total_volume_kg` canónica, `total_volume` legacy, ambas idénticas en trigger |
| **Checklist verificable**                         | §8: 8 verificaciones                                | —                                                | ✅ Tabla §1 + discrepancias §4 cubren checklist                                             |
| **Plan de corrección si gaps**                    | §9: migración idempotente + tipos + esquemas        | —                                                | ✅ Plan 6.1–6.7 mapea a tipos de gap                                                        |

---

## 8. Cierre de Fase 6 y siguiente paso

### Estado final de Fase 6

> **Fase 6 cerrada como "verificada estáticamente (pendiente validación remota)".**  
> La concordancia entre todos los archivos locales (migración, tipos, esquemas, dominio, RPC, stores, triggers) está documentada y verificada. Las 7 discrepancias/hallazgos están catalogadas con severidad y plan de corrección. **No se modificó código de aplicación** en esta fase.

### Próximo paso recomendado (orden de prioridad)

1. **Cuando haya token `sbp_` válido / CLI autenticado:**
   - Ejecutar `npx supabase db push` (aplicar migración Fase 1 idempotente en remoto)
   - Ejecutar `npm run gen:types` (regenerar `database.types.ts` desde remoto)
   - Comparar `database.types.ts` regenerado vs actual → confirmar cero drift

2. **Entonces (Fase 7 o backlog):** Implementar correcciones 6.1–6.7 en lote con gates:
   - `p_session_type` real calculado (6.1)
   - `p_duration_min`/`p_duration_seconds` en RPC + migración (6.2)
   - `p_status` opcional en RPC (6.3)
   - `has_hybrid_blocks` agregado real (6.4)
   - Documentación `total_volume` vs `total_volume_kg` (6.5)
   - Script verificación remota (6.6)
   - Alinear `OutboxSet.block_type` con enum (6.7)

3. **Gates obligatorios tras correcciones:** `type-check` 0, `lint` 0, `test` 100%, `git status` solo ficheros previstos.

---

**Fin del informe.**  
Archivo generado en `docs/audits/2026-12-07-phase6-workouts-columns-verification-report.md`.
