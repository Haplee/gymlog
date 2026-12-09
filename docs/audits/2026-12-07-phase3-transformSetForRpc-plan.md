# Fase 3 — `transformSetForRpc` y cadena de normalización hacia `save_workout_with_sets`

**Modo:** solo lectura (este documento es el único artefacto escrito).
**Fecha:** 2026-12-07.
**Objetivo:** normalizar, validar y preservar los campos de bloques híbridos dentro de cada elemento JSON de `p_sets`, sin cambiar la firma de la RPC, en los dos caminos de guardado (online y cola offline).

---

## 1. Estado verificado del código

| Hecho                                                                                                                                                                                              | Evidencia                                                                                                   |
| -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------- |
| `toRpcSets` solo limpia una allowlist de campos numéricos opcionales; no normaliza alias, ni `block_type`, ni `exercise_id`                                                                        | `src/shared/lib/rpcSets.ts:20-32`, `40-69`                                                                  |
| La allowlist ya incluye `rpe`, `rir`, `duration_seconds`, `rpe_smallint`, `block_index`, `round_index`, `target_duration_seconds`, `target_distance_meters`, `rest_after_seconds`, `station_order` | `rpcSets.ts:20-32`                                                                                          |
| El validador numérico actual admite decimales y negativos (`/^-?\d+(\.\d+)?$/`)                                                                                                                    | `rpcSets.ts:17`                                                                                             |
| Se borra la clave cuando el valor es `null`, `undefined`, `''` o string no numérico; los números (`0` incluido) se conservan                                                                       | `rpcSets.ts:47-61`                                                                                          |
| Devuelve el mismo array y los mismos objetos si no hay cambios (hay tests que dependen de identidad)                                                                                               | `rpcSets.ts:63-68`; `__tests__/rpcSets.test.ts:45-60`                                                       |
| El guardado online llama a `toRpcSets(input.sets)`                                                                                                                                                 | `src/shared/lib/saveWorkout.ts:152`                                                                         |
| El flush de la cola llama a `toRpcSets(w.sets)`                                                                                                                                                    | `src/shared/lib/workoutOutbox.ts:287`                                                                       |
| `OutboxSet` **no** tiene campos híbridos, ni `exercise_id`, ni `client_id`, ni `updated_at`, ni borrado lógico                                                                                     | `workoutOutbox.ts:40-57`                                                                                    |
| La idempotencia es por entreno: `OutboxWorkout.id` actúa de `client_id`; además hay `createdAt`, `retryCount`, `nextAttemptAt`, `failed`                                                           | `workoutOutbox.ts:63-83`                                                                                    |
| El store construye `setsPayload` a mano con `block_type`, índices, objetivos, descanso, estación y `rpe_smallint`                                                                                  | `src/features/workout/stores/workoutStore.ts:384-409`                                                       |
| El store **no** envía `exercise_id` por serie; `SetData` no tiene `exerciseId`                                                                                                                     | `workoutStore.ts:23-60`, `384-409`; `src/shared/lib/types.ts:40-62`                                         |
| `appendSets` normaliza los campos híbridos, pero tampoco tiene `exerciseId`                                                                                                                        | `workoutStore.ts:265-296`                                                                                   |
| `blockResultsToSets` produce `blockType`, `blockIndex`, `roundIndex` (1-based), objetivos, descanso y `stationOrder` (1-based)                                                                     | `src/features/workout/lib/hybridBlocks.ts:979-997`                                                          |
| `HybridStation` solo tiene `name`/`durationSeconds`/`restAfterSeconds`; no hay vínculo con ejercicio                                                                                               | `hybridBlocks.ts:27-33`                                                                                     |
| `selectSetsForSave` exige peso y al menos una medida (reps o duración)                                                                                                                             | `src/features/workout/lib/setValidation.ts:199-219`                                                         |
| La firma de la RPC mantiene 8 parámetros; los híbridos viajan en `p_sets`                                                                                                                          | `supabase/migrations/20261206120000_phase1_hybrid_blocks_catalog.sql:77-86`                                 |
| La RPC castea `block_index`/`round_index` con `::INT` sin guarda de formato                                                                                                                        | migración Fase 1, `184-185`                                                                                 |
| La RPC castea `(s->>'exercise_id')::UUID` si el valor es no vacío, sin comprobar formato en el INSERT                                                                                              | migración Fase 1, `144-151`                                                                                 |
| `block_type` inválido rompe el `::public.workout_block_type` y aborta el guardado entero                                                                                                           | migración Fase 1, `183`                                                                                     |
| `rpe_smallint` se calcula **desde `rpe`**, no desde `(s->>'rpe_smallint')`                                                                                                                         | migración Fase 1, `206-210`                                                                                 |
| Existe constraint `workout_sets_rpe_range` (5–10)                                                                                                                                                  | migración Fase 1, `42-46`                                                                                   |
| La última definición encontrada de `save_workout_with_sets` **no** calcula ni compara `idempotency_hash`                                                                                           | migración Fase 1, `115-136`; contrato anterior en `20261026120000_workout_idempotency_contract.sql:162-208` |
| La columna real de duración medida es `duration_seconds`; no existe `measured_duration_seconds`                                                                                                    | `src/types/database.types.ts:975-999`; migración Fase 1, `31-39`                                            |
| No existe `round_number` ni `station_index` en BD ni en cliente; los nombres canónicos son `round_index` y `station_order`                                                                         | migración Fase 1, `31-39`; grep sin coincidencias en `src/` y `supabase/`                                   |
| No existe columna de distancia medida (solo `target_distance_meters`)                                                                                                                              | `database.types.ts:995`                                                                                     |

---

## 2. Hallazgos que condicionan el diseño

### H1 — `rpe_smallint` no se persiste hoy (bloqueante del requisito 2)

La RPC escribe `rpe_smallint` a partir de `rpe` (`206-210`). Enviar `rpe_smallint` desde el cliente es inerte. Hay dos salidas, ambas sin tocar la firma:

- **A (solo cliente):** si `rpe` viene vacío/ausente y `rpe_smallint` es válido (5–10), copiarlo también a `rpe` para que la RPC lo escriba. **Efecto lateral:** la RPC derivará `rir = 10 - rpe` para esas series.
- **B (migración de cuerpo, recomendada):** cambiar el cuerpo para `COALESCE(NULLIF(s->>'rpe_smallint','')::smallint, <rpe actual>)` validando 5–10. No cambia firma ni columnas; separa `rpe`/`rir` de `rpe_smallint`.

**Decisión requerida antes de implementar.** El plan asume A como paso inmediato y B como seguimiento recomendado, para que la fase 3 no dependa de un despliegue SQL.

### H2 — La detección de campos híbridos se apoya en `block_type`

`v_has_hybrid` solo considera híbrido si `block_type IS NOT NULL AND <> 'strength'` (`104-113`). Por eso el cliente envía `block_type` siempre. Mantener esa garantía en la transformación: **nunca** convertir un `amrap`/`circuit` en `strength`; si viene vacío, se elimina la clave (la RPC aplica `strength` por defecto).

### H3 — Casts sin guarda que pueden abortar el guardado entero

La RPC es atómica. Un solo valor mal formado tumba el entero:

- `(s->>'block_index')::INT` y `(s->>'round_index')::INT` → `"1.5"` o `"abc"` abortan.
- `(s->>'exercise_id')::UUID` en el INSERT → cualquier string no vacío que no sea UUID aborta.
- `block_type` fuera del enum → aborta.
- `(s->>'weight')::NUMERIC`, `(s->>'is_warmup')::BOOLEAN`, `(s->>'set_num')::INT` → si llegan vacíos, abortan (hoy el store garantiza tipos, pero la cola puede contener entradas de versiones antiguas o importadores).

La transformación debe ser la última barrera antes de la red.

### H4 — La huella de idempotencia ya no se compara

La última RPC inserta sin `idempotency_hash` y, ante conflicto de `(user_id, client_id)`, devuelve el entreno existente sin comparar contenido (`115-136`). `isIdempotencyConflict` (`src/shared/lib/idempotency.ts:39-45`) queda sin camino real contra esta definición. No es objeto de esta fase, pero afecta al requisito 5: reutilizar `client_id` con contenido distinto pierde el contenido nuevo en silencio. **No cambiar el `clientId` ni la huella de cliente en esta fase** (ver R5).

### H5 — `exercise_id` por serie no está cableado

La RPC soporta multi-ejercicio, pero:

- `SetData` no tiene `exerciseId`;
- `appendSets` no lo propaga;
- `blockResultsToSets` no puede resolverlo porque `HybridStation` no guarda el ejercicio;
- `saveWorkoutOrQueue` rechaza el guardado cuando `input.exerciseId` es nulo (`saveWorkout.ts:142-144`) y el flush marca como fallida la entrada «sin ejercicio resoluble» (`workoutOutbox.ts:275-280`).

La transformación puede y debe soportar `exercise_id`, pero el flujo multi-ejercicio completo requiere además relajar esa guarda cuando **todas** las series traigan un UUID válido.

---

## 3. Diseño propuesto

### 3.1 API pública (en `src/shared/lib/rpcSets.ts`)

```ts
/** Conjunto de campos que la RPC castea y que pueden llegar sucios. */
export interface RpcSetLike extends Record<string, unknown> {}

/**
 * Normaliza UNA serie para el RPC. Puro, sin mutación.
 * Devuelve el mismo objeto si no hay nada que cambiar.
 */
export function transformSetForRpc<T extends object>(set: T): T;

/** Encadena transformSetForRpc y conserva identidad de array si nada cambia. */
export function toRpcSets<T extends object>(sets: T[]): T[];
```

`toRpcSets` conserva su firma genérica y su garantía `toBe` (tests existentes). Internamente: `sets.map(transformSetForRpc)` + comparación de identidad por elemento (`map` devuelve el mismo objeto cuando no cambia; solo se crea array nuevo si algún elemento cambió).

### 3.2 Grupos de campos (sustituir `OPTIONAL_NUMERIC_FIELDS`)

| Grupo                 | Campos                                              | Acepta                                                                        | Normaliza                                          | Descarta                                                                              |
| --------------------- | --------------------------------------------------- | ----------------------------------------------------------------------------- | -------------------------------------------------- | ------------------------------------------------------------------------------------- |
| Entero ≥ 0            | `block_index`, `round_index`, `station_order`       | number finito o string `^\d+$`                                                | se conserva como number o string numérica          | negativos, decimales, `''`, `null`, no numéricos                                      |
| Entero ≥ 0 (descanso) | `rest_after_seconds`                                | idem                                                                          | **conserva `0`** («sin descanso» ≠ «usar default») | negativos, decimales, `''`, `null`                                                    |
| Entero ≥ 1 (objetivo) | `target_duration_seconds`, `target_distance_meters` | idem                                                                          | conserva ≥ 1                                       | `0`, negativos, decimales, `''`, `null`                                               |
| `smallint` 5–10       | `rpe_smallint`                                      | idem                                                                          | conserva 5–10                                      | fuera de rango, decimales, `''`, `null`                                               |
| Legacy ya soportado   | `rpe`, `rir`, `duration_seconds`                    | como hoy                                                                      | sin cambios (el rango lo filtra la RPC)            | string vacío / no numérico / `null`                                                   |
| Enum                  | `block_type`                                        | string trim + lower en `{strength, amrap, circuit, interval_run, timed_test}` | a minúsculas                                       | vacío, desconocido (**nunca** se degrada en silencio a `strength`: se omite la clave) |
| UUID                  | `exercise_id`                                       | UUID v1–v5 en cualquier caja                                                  | se conserva tal cual                               | vacío, no UUID                                                                        |

Notas:

- No se tocan campos requeridos (`set_num`, `reps`, `weight`, `is_warmup`, `notes`, `set_type`); el comentario de `rpcSets.ts:12-14` sigue siendo válido.
- `null`/`undefined` se tratan como «sin dato» y se elimina la clave, igual que hoy.
- `0` en `rest_after_seconds`, `block_index`, `round_index` y `station_order` **se preserva**.
- Decimales: se descartan, no se redondean (redondear cambiaría datos del usuario en silencio).

### 3.3 Alias aceptados (requisito 2)

| Alias                       | Canónico           | Regla                                                                                                                  |
| --------------------------- | ------------------ | ---------------------------------------------------------------------------------------------------------------------- |
| `round_number`              | `round_index`      | si falta el canónico, se renombra; si están ambos, gana el canónico y el alias se elimina                              |
| `station_index`             | `station_order`    | **renombrado plano**, sin `+1`: la convención 0-based → 1-based la aplica `blockResultsToSets` (`hybridBlocks.ts:996`) |
| `measured_duration_seconds` | `duration_seconds` | si falta el canónico, se renombra; si están ambos, gana el canónico                                                    |

Riesgo evitado: aplicar `+1` en la transformación duplicaría el desplazamiento y guardaría estaciones 2, 3, 4… para un circuito de 1, 2, 3.

### 3.4 Garantías explícitas

- **No mutación:** nunca se escribe sobre el objeto recibido.
- **Identidad:** array y objetos originales se devuelven si no hay cambios (compatibilidad con `rpcSets.test.ts:45-60`).
- **Determinismo:** misma entrada → misma salida, sin reloj, sin aleatoriedad, sin reordenar series (la RPC calcula su huella con `ORDER BY ord`, `workout_idempotency_contract.sql:92`).
- **Compatibilidad:** una serie tradicional (`set_num`, `reps`, `weight`, `is_warmup`, `notes`, `rpe: ''`, `set_type`) produce exactamente el mismo payload que hoy (se elimina `rpe` vacío y nada más).

---

## 4. Archivos a modificar

### 4.1 Obligatorios

| Archivo                                                 | Cambio                                                                                                                                                                                                                                                                                                    |
| ------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `src/shared/lib/rpcSets.ts`                             | Añadir `transformSetForRpc`, grupos de campos, tabla de alias y validaciones; `toRpcSets` pasa a encadenar. Mantener nombres exportados actuales.                                                                                                                                                         |
| `src/shared/lib/workoutOutbox.ts`                       | Extender `OutboxSet` con `exercise_id?: string`, `duration_seconds` (ya está), `block_type?`, `block_index?`, `round_index?`, `target_duration_seconds?`, `target_distance_meters?`, `rest_after_seconds?`, `station_order?`, `rpe_smallint?`. Sin cambios de runtime (el flush ya pasa por `toRpcSets`). |
| `src/features/workout/stores/workoutStore.ts`           | Añadir `exerciseId?: string` a la interfaz local `SetData`; propagarlo en `appendSets` (`265-296`); incluirlo en `setsPayload` como `exercise_id` **solo si existe** (`384-409`). No tocar los valores de la huella más allá de eso.                                                                      |
| `src/shared/lib/types.ts`                               | `SetData.exerciseId?: string                                                                                                                                                                                                                                                                              | null`(los tipos híbridos ya existen,`53-62`).                                                                                            |
| `src/shared/lib/saveWorkout.ts`                         | La guarda `if (!exerciseId)` (`142-144`) debe aceptar `p_exercise_id = null` cuando **todas** las series traigan `exercise_id` UUID válido. Alternativa mínima: derivar `exerciseId` del primer set válido.                                                                                               |
| `src/features/workout/lib/hybridBlocks.ts`              | Opcional según alcance multi-ejercicio: `HybridStation.exerciseId?: string                                                                                                                                                                                                                                | null`y en`blockResultsToSets`, resolver `exerciseId`por`result.stationIndex`. Sin esto, `exercise_id` por set nunca sale de un circuito. |
| `src/features/workout/components/HybridBlockEditor.tsx` | No se toca en esta fase (no hay selector de ejercicio por estación). Se documenta como deuda.                                                                                                                                                                                                             |

### 4.2 Opcionales / seguimiento

| Archivo                                                                                                          | Motivo                                                                                                                                       |
| ---------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------- |
| `supabase/migrations/<ts>_phase3_rpe_smallint.sql`                                                               | Opción B de H1: leer `rpe_smallint` en el cuerpo. Firma intacta.                                                                             |
| `supabase/migrations/<ts>_restore_idempotency_hash.sql`                                                          | Restaurar la comparación de huella perdida en Fase 1 (H4). Firma intacta.                                                                    |
| `src/features/stats/utils/applyExcelImport.ts:113-145`, `src/features/stats/hooks/useHistoryTransfer.ts:906-938` | Aplicar `toRpcSets` a sus `p_sets` (hoy no lo hacen). No es necesario para híbridos; sí elimina el riesgo de un campo sucio. Prioridad baja. |
| `src/features/routine/stores/routineSessionStore.ts:292-314`                                                     | `toOutboxSets` envía `rpe: ''` y ya pasa por `toRpcSets`; solo verificar con test. No requiere cambio.                                       |

---

## 5. Casos edge y comportamiento esperado

| #   | Entrada (serie)                                                                   | Salida esperada                                                         |
| --- | --------------------------------------------------------------------------------- | ----------------------------------------------------------------------- |
| E1  | Fuerza tradicional `{set_num, reps: 10, weight: 80, rpe: '', set_type: 'normal'}` | Igual sin `rpe`; mismo objeto de array si no cambia nada                |
| E2  | Cardio/timed `{reps: null, duration_seconds: 45}`                                 | Se conserva `reps: null` y `duration_seconds`                           |
| E3  | `block_type: 'AMRAP '`                                                            | `block_type: 'amrap'`                                                   |
| E4  | `block_type: 'hyrox'` / `''`                                                      | clave eliminada (la RPC aplica `strength`; nunca aborta)                |
| E5  | `block_index: '1.5'` o `1.5`                                                      | clave eliminada (evita `::INT` inválido)                                |
| E6  | `rest_after_seconds: 0` / `'0'`                                                   | se conserva `0`                                                         |
| E7  | `target_duration_seconds: 0`                                                      | clave eliminada (la RPC lo guardaría como NULL de todas formas)         |
| E8  | `rpe_smallint: 4` / `11` / `'7.5'`                                                | clave eliminada (CHECK 5–10)                                            |
| E9  | `rpe_smallint: 7`, `rpe: ''`                                                      | `rpe_smallint: 7`; con opción A también `rpe: '7'` para que se persista |
| E10 | `round_number: 2` (sin `round_index`)                                             | `round_index: 2`, sin `round_number`                                    |
| E11 | `round_index: 1` y `round_number: 3`                                              | `round_index: 1`; alias eliminado                                       |
| E12 | `station_index: 0`                                                                | `station_order: 0` (renombrado, sin `+1`)                               |
| E13 | `measured_duration_seconds: 47` (sin `duration_seconds`)                          | `duration_seconds: 47`, alias eliminado                                 |
| E14 | `exercise_id: 'EX-123'` / `''` / `null`                                           | clave eliminada (evita `::UUID` inválido)                               |
| E15 | `exercise_id` UUID válido                                                         | se conserva                                                             |
| E16 | Objeto congelado (`Object.freeze`)                                                | no lanza; no muta                                                       |
| E17 | Array vacío                                                                       | mismo array, `toBe`                                                     |
| E18 | Serie ya normalizada                                                              | mismo objeto, `toBe` (no se copia)                                      |
| E19 | Entrada antigua del outbox sin campos híbridos                                    | no-op; el flush produce el mismo `p_sets` que antes                     |
| E20 | Dos series idénticas en distinto orden                                            | se preserva el orden y el contenido (la RPC usa `ord`)                  |

---

## 6. Plan de pruebas

### 6.1 `src/shared/lib/__tests__/rpcSets.test.ts` (ampliar)

- Mantener los 5 tests actuales sin cambios (regresión de `rpe` vacío, identidad de array, limpieza selectiva).
- `transformSetForRpc`:
  - E1, E3–E8, E9, E10–E13, E14–E15, E16–E18.
  - `0` válido preservado en `rest_after_seconds`, `block_index`, `round_index`, `station_order`.
  - Decimales y negativos descartados.
  - Alias con canónico presente → gana el canónico.
  - No mutación: `expect(original).toEqual(snapshotAntes)` y `expect(original[field]).toBe(...)`.
  - Determinismo: dos llamadas producen `toEqual` y misma identidad cuando no cambia.
- `toRpcSets` con array de 3 series, solo una sucia: solo esa se copia, las otras conservan referencia.

### 6.2 `src/shared/lib/__tests__/saveWorkout.test.ts` (ampliar)

- Serie híbrida completa: `p_sets[0]` conserva `block_type`, `block_index`, `round_index`, `target_*`, `rest_after_seconds`, `station_order`, `rpe_smallint` válido y `exercise_id` válido.
- `rpe_smallint: 4` y `exercise_id: 'nope'` no llegan al RPC.
- Serie tradicional: el payload sigue siendo exactamente el de `68-77` (sin claves híbridas añadidas por la transformación; las que añada el store son responsabilidad del test del store).
- Guarda multi-ejercicio: `exerciseId: null` + sets con UUID → llama a la RPC con `p_exercise_id: null`; sin UUID → sigue devolviendo `Selecciona un ejercicio`.

### 6.3 `src/shared/lib/__tests__/workoutOutbox.test.ts` (ampliar)

- Entrada encolada con híbridos: el flush envía `p_sets` con los campos normalizados.
- Entrada con `exerciseId: null` y sets con UUID: no se marca `failed`, se envía.
- Entrada antigua (sin campos híbridos): mismo payload que antes; sin cambios en `rpe` vacío.
- Reintento tras error de red: los campos híbridos persisten en IndexedDB y se reenvían idénticos.

### 6.4 `src/features/workout/stores/__tests__/workoutStore.test.ts` (ampliar)

- `setsPayload` incluye los campos híbridos y `exercise_id` solo cuando la fila lo tiene.
- La huella (`saveFingerprint`) es estable entre dos intentos sin cambios de estado.
- Sesión híbrida (resultado de `blockResultsToSets` + `appendSets`) llega al RPC con `block_type` y `station_order` 1-based.

### 6.5 `src/features/workout/lib/__tests__/hybridBlocks.test.ts` (solo si se implementa 4.1 multi-ejercicio)

- `HybridStation.exerciseId` se propaga a la fila y `stationOrder` sigue siendo `stationIndex + 1`.

**Comandos de cierre (obligatorios):** `npm run type-check`, `npm run lint`, `npm test`.

---

## 7. Alternativas consideradas

1. **Cambiar la firma de la RPC** (p. ej., `p_sets` tipado o nueva función): rechazada por requisito 1 y por romper a importadores y APKs antiguas.
2. **Normalizar en el store antes de la huella:** cambiaría la huella de cliente para sesiones a medias tras actualizar la app y podría generar un `clientId` nuevo sobre un entreno que ya se escribió. Se mantiene la huella sobre el payload actual y se normaliza solo en el borde de red.
3. **Transformar también en los importadores ya:** bajo riesgo, pero fuera del alcance mínimo; se deja como opcional.
4. **Añadir columnas `measured_distance_meters`, `updated_at`, `deleted_at`:** no existen y no son necesarias para esta fase; el requisito 5 se refiere a un modelo de cola que **hoy no existe** (ver §8).

---

## 8. Lo no verificado (declarado expresamente)

- **No** se ha consultado la base de datos desplegada ni comprobado qué migraciones están aplicadas en producción/staging. Todo el análisis SQL se basa en los archivos de `supabase/migrations/`.
- **No** se ha ejecutado ningún test ni comando de build/lint.
- **No** se ha verificado si existe código fuera del repositorio (APKs antiguas, backend/edge functions) que llame a la RPC con otros formatos.
- **No** existe `measured_duration_seconds`, `round_number` ni `station_index` en el código ni en el esquema: son alias que la transformación aceptará, pero ningún productor actual los emite (grep sin coincidencias).
- **No** existe en `OutboxSet` ningún `client_id`, `updated_at` ni borrado lógico: el requisito 5, tal como está redactado, no corresponde al modelo actual. Hoy la idempotencia es por entreno (`OutboxWorkout.id`), creada en `saveWorkoutOrQueue`, y la cola no tiene borrado lógico por serie.
- **No** se ha verificado el comportamiento real de PostgREST al serializar `undefined` dentro de `p_sets`; por eso el plan usa spread condicional (`...(x != null ? { campo: x } : {})`) en vez de confiar en que se omita.
- **No** hay tests que cubran hoy el payload híbrido completo (solo `blockResultsToSets`); el plan los añade.
- **No** se ha decidido con producto si `rpe_smallint` debe copiarse a `rpe` (H1 opción A) o resolverse con migración (opción B). Es una decisión previa a implementar.

---

## 9. Riesgos y mitigaciones

| Riesgo                                                              | Prob. | Impacto | Mitigación                                                                                        |
| ------------------------------------------------------------------- | ----- | ------- | ------------------------------------------------------------------------------------------------- |
| `rpe_smallint` sigue sin persistirse (H1)                           | Alta  | Medio   | Implementar A ahora y B como migración; test que demuestre la persistencia en staging             |
| Un `block_type`/`block_index` sucio aborta todo el guardado (H3)    | Media | Alto    | Validación estricta en `transformSetForRpc` + tests de valores inválidos                          |
| `exercise_id` no-UUID aborta el INSERT                              | Media | Alto    | Validación UUID y descarte                                                                        |
| Multi-ejercicio bloqueado por la guarda de `saveWorkoutOrQueue`     | Media | Medio   | Relajar la guarda solo si todos los sets traen UUID; test dedicado                                |
| Cambiar la huella de cliente y duplicar un entreno ya escrito       | Baja  | Alto    | No incluir campos nuevos volátiles en `saveFingerprint`; mantener el orden y los valores actuales |
| `station_index` con doble `+1`                                      | Baja  | Medio   | Renombrado plano; test E12                                                                        |
| Entradas de outbox antiguas se rompen                               | Baja  | Alto    | Transformación no-op para series sin híbridos; test E19                                           |
| Pérdida silenciosa de contenido por la idempotencia sin huella (H4) | Media | Alto    | Fuera de alcance inmediato, pero registrar como deuda y restaurar el hash en migración aparte     |
| Copiar `rpe_smallint` a `rpe` altera `rir` derivado                 | Media | Bajo    | Documentar; preferir opción B; si se usa A, limitarlo a series híbridas con `rpe` vacío           |

---

## 10. Orden de implementación

1. `rpcSets.ts`: `transformSetForRpc` + grupos de campos + alias + tests unitarios (sin tocar consumidores). **No depende de nada.**
2. Encadenar en `toRpcSets` y verificar que los tests existentes siguen en verde.
3. `OutboxSet` + `SetData.exerciseId` + store (`appendSets`, `setsPayload`) + tests de payload.
4. Guarda multi-ejercicio en `saveWorkoutOrQueue` + test.
5. (Opcional) `HybridStation.exerciseId` y propagación en `blockResultsToSets` + editor (fase posterior).
6. (Seguimiento) Migración de `rpe_smallint` (H1-B) y restauración de `idempotency_hash` (H4).
7. `npm run type-check && npm run lint && npm test`.

---

## 11. Checklist de aceptación

- [ ] Existe `transformSetForRpc` exportada desde `src/shared/lib/rpcSets.ts`, pura y sin mutación.
- [ ] `toRpcSets` devuelve el mismo array (`toBe`) cuando ningún set cambia, y los mismos objetos por elemento.
- [ ] Una serie de fuerza tradicional produce exactamente el mismo payload que antes de la fase (test de regresión con la carga de `saveWorkout.test.ts:68-77`).
- [ ] `block_type` se normaliza a minúsculas y un valor inválido/vacío se omite sin abortar la llamada.
- [ ] `block_index` y `round_index` solo viajan como enteros ≥ 0; decimales, negativos y strings inválidos se descartan.
- [ ] `rest_after_seconds: 0` se conserva; `target_duration_seconds`/`target_distance_meters` solo ≥ 1.
- [ ] `rpe_smallint` solo viaja entre 5 y 10; fuera de rango se descarta.
- [ ] `exercise_id` solo viaja si es un UUID válido; `''`, `null` y basura se descartan.
- [ ] Los alias `round_number`, `station_index` y `measured_duration_seconds` se aceptan y se convierten a sus canónicos; el canónico siempre gana.
- [ ] `station_index` **no** se incrementa en la transformación.
- [ ] `0` nunca se elimina en campos donde es un valor válido (`block_index`, `round_index`, `station_order`, `rest_after_seconds`).
- [ ] Los dos caminos (online `saveWorkout.ts:152` y flush `workoutOutbox.ts:287`) usan la misma transformación.
- [ ] Una entrada de outbox creada por una versión anterior (sin híbridos) se sincroniza sin cambios.
- [ ] Con `exerciseId: null` y todas las series con UUID válido, el guardado online y el flush no fallan y envían `p_exercise_id: null`.
- [ ] La firma de `save_workout_with_sets` no cambia (8 parámetros, mismos tipos).
- [ ] `npm run type-check`, `npm run lint` y `npm test` en verde.
- [ ] Decisión registrada sobre H1 (`rpe_smallint`) y sobre H4 (huella de idempotencia).
