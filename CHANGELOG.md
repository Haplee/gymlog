# Changelog

Todos los cambios notables de este proyecto se documentan en este archivo.

El formato está basado en [Keep a Changelog](https://keepachangelog.com/es-ES/1.0.0/),
y este proyecto se adhiere a [Semantic Versioning](https://semver.org/lang/es/).

---

## [6.3.0] - 2026-12-09

### ✨ Added

- **Bloques híbridos (Fase 1)** — AMRAP, circuito, intervalos y test cronometrado
  - Motor de temporizador: `useHybridTimerEngine`, `hybridTimerStore`, `hybridNotificationSync`
  - UI: `HybridBlocksSection`, `HybridBlockEditor`, `HybridBlockTimer`, `HybridBlockBanner`
  - Lógica pura en `hybridBlocks.ts` (normalización y validación) con tests propios
  - Migración `20261206120000_phase1_hybrid_blocks_catalog.sql`: `workout_sets.block_type` y `rpe_smallint`, `exercises.aliases` y `external_ids`

### 🔧 Changed

- `resolveOrCreateExercise` usa `upsert` con `onConflict: 'user_id,name'` y re-búsqueda de respaldo: no duplica ejercicios si se pierde la respuesta
- `rpcSets.ts`: allowlist de `block_type`, espejo `rpe` → `rpe_smallint`, validación de UUIDs y enteros antes de llamar a la RPC
- `workoutOutbox`: reintentos idempotentes endurecidos
- iOS: pipeline migrado a **SPM**; `xcodebuild` usa `-project App.xcodeproj` en lugar de `-workspace`
- `@supabase/ssr` eliminado (no se usaba en cliente)

### 🗑️ Removed

- Código muerto: `useWorkoutSession.ts` (782 líneas), `WeeklyStats`, `ExerciseComparison`, `OneRmCalculator`

### ♿ Accessibility

- `StatsPage`: overlays de modales pasan de `div` a `button`, navegables por teclado
- ESLint: `jsx-a11y/no-noninteractive-element-interactions` sube a **error**

---

## [6.2.0] - 2026-12-02

### 🔧 Changed

- **Estabilidad de sesión**: `authStore._syncIdentity` atómico y `clearUserQueries(userId)` que limpia solo las queries de la cuenta saliente
- `sessionLifecycle` con tareas tipadas (`createPreSignOutTask` / `createCleanupTask`) y `useExerciseSearch` compartiendo caché (`['exercises', userId]`)
- `settingsStore` dividido en stores de dominio (tema, notificaciones, training, equipamiento, unidades, biometría, wearables) con fachada de compatibilidad
- Tokens semánticos nuevos y `ExerciseRow`/`WorkoutPage` migrados a clases semánticas
- `vite.config.ts`: `manualChunks` ampliado (vendor, recharts, excel, framer, i18n, capacitor, sonner, sentry, icons)

### 🐛 Fixed

- Contraste del selector de ejercicios en modo claro
- Orden de series invertido (4,3,2,1), herencia de peso/reps al completar y selector RPE compacto 5–10
- Nota por serie y temporizador asociado a la serie por foco/click
- Botón «Crear ejercicio» arriba del listado y espaciado de chips sobre la barra inferior

---

## [6.1.0] - No publicada

- **Hueco de versión**: 6.1.0 nunca llegó a publicarse; se pasó directamente de 6.0.0 a 6.2.0. No hay contenido que documentar porque no existe release con ese número.

---

## [6.0.0] - 2026-11-25

### ✨ Added

- **Fotos de Progreso Físico Mensual** (feature completa)
  - Captura desde cámara/galería con compresión cliente (1440px, JPEG 0.82)
  - Bucket Supabase Storage **privado** + signed URLs de 1h
  - Galería cronológica agrupada por mes con filtros por pose (Frontal, Perfil, Espalda, Otra)
  - Comparador Antes/Después: **lado a lado** + **slider interactivo** (reveal)
  - Diferencias automáticas: Δ días + Δ peso (kg)
  - Banner recordatorio inteligente en Home (día ≥1, no pospuesto, sin foto este mes)
  - Navegación profunda: `/stats?tab=progress-photos`
  - i18n completo ES/EN (80+ claves en namespace `progressPhotos`)
  - RLS estricto en tabla `progress_photos` + policies en `storage.objects`
  - Constraint `UNIQUE(user_id, month_key, pose)` evita duplicados
  - RPC `get_latest_user_weight()` para autocompletar peso
  - Cleanup automático `dismissedMonths` > 12 meses

### 🔧 Changed

- **Upload flow**: DB-first (INSERT con constraint) → Storage (upsert: false) → rollback automático si falla Storage
- **Delete flow**: DB-first (DELETE) → Storage (best effort)
- **Signed URLs**: `staleTime: 45min` + `refetchOnWindowFocus: true` para refresh automático
- **Recordatorio mensual**: re-verificación reactiva (intervalo 1h + `visibilitychange`)
- **Timezone-safe diffDays**: UTC noon (`T12:00:00Z`) evita ±1 día por zona horaria
- **HEIC/HEIF**: rechazo explícito con mensaje claro (no fallos silenciosos)
- **Validación tamaño**: 5MB (coincide con bucket Supabase)

### 🐛 Fixed

- Race condition en subida concurrente (mismo user, mes, pose)
- URLs firmadas expirando sin refresh al dejar pestaña abierta >1h
- Recordatorio no detectaba cambio de mes sin reload
- `dismissedMonths` crecía indefinidamente en localStorage
- `updateProgressPhoto` regeneraba signed_url innecesariamente

### 🔒 Security

- Bucket `progress-photos` **privado** (`public: false`)
- Policies `storage.objects` por carpeta `<user_id>/`
- RPC `get_latest_user_weight` `SECURITY DEFINER` con check `p_user_id = auth.uid()`

---

## [5.2.0] - 2026-11-18

### ✨ Added

- **Historial completo** (`HistoryPage`): timeline agrupado por fecha, vistas Todo/Series/Entrenos/Cardio
- **Progreso/Stats** (`StatsPage`): KPIs, gráficos volumen/tiempo, distribución muscular, recuperación, estancamiento
- **Rutinas** (`RoutinePage`): crear/editar/borrar/clonar, programar en calendario, arrastrar días, sesión guiada
- **Realizar rutina** (`RoutineSession`): pasar de rutina a entreno con ejercicios cargados
- **Import/Export**: Excel (.xlsx), JSON, Apple Health (peso)
- **Swipe-to-delete** en historial
- **Plantillas** desde entreno → rutina

### 🔧 Changed

- Navegación: 5 pestañas bottom nav (Inicio, Rutinas, Progreso, Historial, Cardio)
- Coach UI detrás de feature flag `VITE_AI_COACH_UI_ENABLED` (apagado por defecto)
- Health Connect audit logging + RGPD compliance

### 🐛 Fixed

- Duplicate exercise key on workout save
- Historial TypeScript fixes
- CI test setup
- i18n corrections

---

## [5.1.0] - 2026-10-26

### ✨ Added

- Idempotency keys en `save_workout` (evita duplicados por reintentos)
- Workout hash para deduplicación
- Import integrity checks
- Exercise descriptions (personal + catalog)

### 🔧 Changed

- Privacy hardening: RLS normalization, duplicate policies cleanup
- Exercise progression tracking
- Timed sets support (planchas, pliometría)

---

## [5.0.0] - 2026-08-25

### ✨ Added

- Timed sets (duration_seconds) para planchas, pliometría, cardio
- Load type system (external, bodyweight, machine, dumbbell, barbell, band, assisted)
- Equipment steps (discos, mancuernas, máquinas) para calculadora de placas
- Save scope preference (preguntar / todo / solo completadas)

### 🔧 Changed

- Migration to React 19 + TypeScript strict
- Tailwind CSS 4 + CSS variables theming
- TanStack Query v5 + PersistClient

---

## [4.x] - 2026-06 a 2026-07

### ✨ Added

- Wearables: Health Connect (Android) / HealthKit (iOS) - steps, calories, HR, sleep
- Cardio sessions (running, cycling, elliptical, etc.)
- Personal Records por rep band (1RM estimado)
- Exercise favorites, notes, aliases, fuzzy search
- Progression cycles (linear, double progression, RPE-based)
- Notifications: training reminders, weekly summary, exact alarms (Android)
- Biometric unlock (FaceID/Fingerprint)
- Offline-first: IndexedDB outbox + sync on reconnect
- PWA + Capacitor Android build

---

## [3.x] - 2026-01 a 2026-05

### Core

- Workout logging (sets, reps, weight, RPE, RIR, set types)
- Routines (weekly planner, day editing, exercise library)
- Statistics: volume, streak, PRs, muscle distribution
- Supabase backend (PostgreSQL, Auth, Storage, Realtime, RLS)
- i18n ES/EN

---

## 📋 Upcoming (Roadmap)

### [6.1.0] - Próximo sprint

- [ ] Google Drive backup para fotos de progreso
- [ ] Virtualización galería (`react-window`) si >100 fotos
- [ ] Thumbnails progresivos (blur-up)
- [ ] Exportar comparador como imagen

### [6.2.0]

- [ ] HEIC/HEIF soporte real via `heic2any` (WASM)
- [ ] Backup automático completo a Google Drive
- [ ] Tests E2E (Playwright/Cypress)

### [7.0.0]

- [ ] Play Store deploy automatizado
- [ ] Auditoría accesibilidad completa (axe, screen readers)
- [ ] Migración a Supabase Edge Functions para lógica pesada
