# GymLog v6.3.0

## 🎯 Resumen

Release centrada en **bloques híbridos** (AMRAP, circuito, intervalos y test cronometrado), **robustez del guardado de series** y **pipeline de build iOS**. Incluye limpieza de código muerto y refuerzo de accesibilidad.

---

## 📦 Cambios principales

### 🧩 Bloques híbridos (Fase 1)

- **Motor de temporizador**: `useHybridTimerEngine`, `hybridTimerStore`, `hybridNotificationSync` (notificación persistente con progreso del bloque).
- **UI**: `HybridBlocksSection`, `HybridBlockEditor`, `HybridBlockTimer`, `HybridBlockBanner`.
- **Lógica pura**: `hybridBlocks.ts` (normalización y validación de bloques) con tests propios.
- **Esquema** (`20261206120000_phase1_hybrid_blocks_catalog.sql`):
  - `workout_sets`: `block_type`, `block_index`, `round_index`, `target_duration_seconds`, `target_distance_meters`, `rest_after_seconds`, `station_order`, `rpe_smallint` (+ constraint RPE 5–10).
  - `exercises`: `aliases text[]`, `external_ids jsonb` con índices GIN.
  - `save_workout_with_sets` y `get_exercises_with_usage` actualizadas.

> ⚠️ **Esta migración debe aplicarse en el proyecto Supabase**. Sin ella, los bloques híbridos se guardan como series de fuerza normales (los campos no existen en el remoto y se descartan).

### 🐛 Robustez del guardado

- **Bug B2 resuelto**: `resolveOrCreateExercise` usa `upsert` con `onConflict: 'user_id,name'` + re-búsqueda de respaldo, apoyado en el índice único `(user_id, lower(name))`. Ya no se duplican ejercicios si se pierde la respuesta.
- **Saneado del payload de sets** (`rpcSets.ts`): allowlist de `block_type`, espejo `rpe` → `rpe_smallint`, validación de UUIDs y enteros antes de llamar a la RPC.
- **`workoutOutbox`** endurecido para reintentos idempotentes.

### 🧹 Limpieza y accesibilidad

- Eliminado código muerto: `useWorkoutSession.ts` (782 líneas), `WeeklyStats.tsx`, `ExerciseComparison.tsx`, `OneRmCalculator.tsx`.
- `StatsPage`: overlays de modales pasan de `div` a `button` (navegables por teclado).
- ESLint: `jsx-a11y/no-noninteractive-element-interactions` sube a **error**.
- Dependencia `@supabase/ssr` eliminada (no se usaba en cliente).

### 🍎 iOS

- Pipeline de CI migrado a **SPM** (evita el fallo de podspec de `@sentry/capacitor`).
- `xcodebuild` usa `-project App.xcodeproj` en lugar de `-workspace`.
- Cada tag `v*` genera y adjunta el IPA sin firmar al release.

---

## ✅ Calidad (medido el 09-12-2026)

| Comprobación      | Resultado                    |
| ----------------- | ---------------------------- |
| `type-check`      | ✅ 0 errores                 |
| `lint`            | ✅ 0 errores, 47 warnings    |
| `test`            | ✅ 1763/1763 en 152 archivos |
| `build` (Vite)    | ✅                           |
| `assembleRelease` | ✅ BUILD SUCCESSFUL (1m 50s) |

Tests nuevos destacados: `kpiCalculations`, `historyHelpers`, `rpcSets`, `setShape`, `workoutOutbox`, `exerciseFilter`, bloques híbridos.

---

## 📱 Android

- **versionName**: `6.3.0` (desde `package.json`)
- **versionCode**: `1796815394` (timestamp Unix; ver nota abajo)
- **APK**: `GymLog-v6.3.0.apk` (9,4 MB) firmada con la misma clave que v6.2.0
- **Certificado SHA-256**: `2f4551f1b3237d263441f5dd97798c2ae36639c853b823977d662814ca445439`
- **Package**: `com.franvi.gymlog` (release) / `com.franvi.gymlog.fitbody` (debug)

> **Nota sobre versionCode**: `android/app/build.gradle` asigna `debugVersionCode` (timestamp) en `defaultConfig`, por lo que también afecta a release. La variable `appVersionCode` (60300) se calcula pero no se usa. Se mantiene así a propósito en esta release porque un salto a 60300 rompería las actualizaciones (downgrade bloqueado). Corregir en una release futura con esquema monotónico.

---

## 📦 Pendientes manuales tras esta release

1. **Aplicar la migración** `supabase/migrations/20261206120000_phase1_hybrid_blocks_catalog.sql` y `NOTIFY pgrst, 'reload schema';`
2. **Bucket `exercise-media`** en Supabase Storage + asignación de `media_url` en ejercicios públicos (ver `docs/exercise-media-and-ios.md`).
3. **iOS nativo** (WidgetKit, BGTaskScheduler): requiere Mac, fuera de alcance.

---

## 🔗 Links

- **Repo**: https://github.com/Haplee/gymlog
- **Issues**: https://github.com/Haplee/gymlog/issues
