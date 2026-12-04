# GymLog v6.2.0

## 🎯 Resumen

Release mayor centrada en **estabilidad de sesión**, **desacoplamiento de arquitectura**, **UX de registro de series** y **optimización de bundle**.

---

## 📦 Cambios Principales

### 🔒 Tanda 1: Estabilidad de sesión y caché

- **authStore**: `_syncIdentity` atómico dentro del store (elimina `getState()` externo y race conditions en HMR/StrictMode)
- **clearUserQueries(userId)**: elimina solo queries de la cuenta saliente (antes `queryClient.clear()` borraba toda la caché global)
- **sessionLifecycle**: tareas tipadas con `createPreSignOutTask` / `createCleanupTask` (evita `as const` manual)
- **sessionTasks**: refactorizado usando helpers tipados
- **useExerciseSearch**: `queryKey` simplificada a `['exercises', userId]` → comparte caché con WorkoutPage, filtra en cliente

### 🎨 Tanda 2: Tokens, estilos y desacoplamiento WorkoutPage

- **Tokens semánticos nuevos**: `--border-line-accent`, `--color-fg-inverse`, `--color-interactive-primary`, `--color-interactive-primary-fg`, `--color-border-line-accent`, `--color-line-interactive`
- **ExerciseRow**: estilos inline hardcodeados → clases semánticas (`bg-accent/10 text-accent`, `text-fg-subtle`, `bg-accent text-accent-on`)
- **WorkoutPage**: chips `mt-1`, récords PR `mt-1` (gap `0.25rem` / 4px)
- **useWorkoutSession.ts** (nuevo hook): lógica extraída de WorkoutPage (80+ props/métodos), mantiene comportamiento idéntico

### ⚙️ Tanda 3: SettingsStore split

- **Stores por dominio** (con persistencia independiente):
  - `themeStore` — tema, acento, icono, sync sistema
  - `notificationsStore` — recordatorios, quiet hours (sistema)
  - `inAppNotificationsStore` — centro notificaciones in-app (historial)
  - `trainingStore` — fase, descanso, auto-relleno, pantalla, sonido
  - `equipmentStore` — discos, escalones mancuernas/máquinas
  - `unitsStore` — kg/lb, idioma
  - `biometricStore` — biometría, guía vista
  - `wearablesStore` — sync wearables
- **settingsStore**: fachada de compatibilidad delegando a stores de dominio
- **restTimerStore**: usa `useTrainingStore` / `useSettingsStore`
- **vite.config.ts**: `manualChunks` expandido (vendor-react, vendor-query, vendor-supabase, vendor-utils, recharts, excel, framer, i18n, capacitor, sonner, sentry, icons)

### 🔍 Tanda 4: Bundle, virtualización y búsqueda

- **useExerciseSearch**: `queryKey ['exercises', userId]` para compartir caché con WorkoutPage
- **ExerciseSelector**: virtualización intentada (revertida por tipos react-window), código original optimizado

---

## 🖥️ UI/UX Fixes Destacados

| Funcionalidad                  | Antes                         | Ahora                                  |
| ------------------------------ | ----------------------------- | -------------------------------------- |
| Contraste selector ejercicios  | Texto invisible en modo claro | ✅ Tokens semánticos + clases Tailwind |
| Botón "Crear ejercicio"        | Al final de la lista          | ✅ Arriba del todo + scroll ajustado   |
| Espacio chips ↔ barra inferior | Hueco grande (`mt-5`/`mt-3`)  | ✅ `mt-1` (0.25rem / 4px)              |
| Orden series                   | 1,2,3,4                       | ✅ **Inverso 4,3,2,1**                 |
| Herencia peso/reps             | No había                      | ✅ Al completar serie (`✓`)            |
| Nota serie                     | Texto libre                   | ✅ "No" al pulsar                      |
| Selector RPE                   | No existía                    | ✅ Compacto 5–10                       |
| Temporizador                   | Serie incorrecta              | ✅ Asociado a serie por foco/click     |

---

## ✅ Calidad

- **TypeScript**: `npm run type-check` ✅ (0 errores)
- **Lint**: `npm run lint` ✅ (0 errores, 34 warnings preexistentes)
- **Tests**: `npm test` ✅ **1700/1700 passing**
- **Build**: `npm run build` ✅ (24s, PWA v1.3.0)
- **Android Release**: ✅ `GymLog-v6.2.0.apk` generado (versionCode 60200, versionName 6.2.0)

---

## 📱 Android

- **versionName**: `6.2.0` (desde package.json)
- **versionCode**: `60200` (derivado: 6×10000 + 2×100 + 0)
- **APK**: `GymLog-v6.2.0.apk` en raíz del repo
- **Package**: `com.franvi.gymlog.fitbody` (debug) / `com.franvi.gymlog` (release)

---

## 🔗 Links

- **Repo**: https://github.com/Haplee/gymlog
- **Issues**: https://github.com/Haplee/gymlog/issues
