# TODO Maestro — GymLog

> Compilación de todo el trabajo pendiente en el repositorio.
> Organizado por área con prioridad, esfuerzo y referencia al documento origen.

---

## 1. 🔴 CORRECCIONES Y BUGS

### 1.1 Bugs documentados (ANALISIS_LOGICA.md)

| #   | Bug                                                                        | Archivos                              | Prioridad | Esfuerzo | Ref  | Estado       |
| --- | -------------------------------------------------------------------------- | ------------------------------------- | --------- | -------- | ---- | ------------ |
| B1  | **Cardio duplicados**: comparación de timestamps falla por `Z` vs `+00:00` | `cardioStore.ts`                      | 🔴 Alta   | Bajo     | §4.1 | ⬜           |
| B2  | **Ejercicio custom duplicable**: INSERT ciego si se pierde respuesta       | `workoutStore.ts`, `workoutOutbox.ts` | 🟡 Media  | Bajo     | §4.2 | ✅ **HECHO** |

### 1.2 Seguridad (AUDIT_REPORT.md)

| #   | Item                                                                                     | Archivo                    | Prioridad | Esfuerzo |
| --- | ---------------------------------------------------------------------------------------- | -------------------------- | --------- | -------- |
| S1  | `@dnd-kit/utilities` no declarado en `package.json` (import real, funciona por hoisting) | `SortableExerciseList.tsx` | 🟠 Alta   | 5 min    |
| S2  | `exceljs` → `uuid <11.1.1` (2 moderate, fix breaking — vigilar upstream)                 | `package.json`             | 🟡 Media  | —        |
| S3  | `eslint.config.js`: 3 reglas jsx-a11y críticas en `warn` (subir a `error`)               | `eslint.config.js`         | 🟢 Baja   | 30 min   |
| S4  | `npm run analyze` roto en Windows (sintaxis env Unix)                                    | `package.json`             | 🟢 Baja   | 15 min   |

---

## 2. 🟠 UI: ALINEAR CON MOCKUPS DEL README (plan.md)

> **STATUS**: HECHO ~95%. Referencia: `public/screens/*.png` (viewport 390 px).
> Mockups: `workout.png`, `cardio.png`, `stats.png`.

### Fase 1 — Chrome global (Layout.tsx + AppDrawer.tsx) ✅ **COMPLETADO**

| Elemento mockup                                                        | Clase     | Estado |
| ---------------------------------------------------------------------- | --------- | ------ |
| Hamburguesa arriba izquierda                                           | C (nuevo) | ✅     |
| Wordmark `GYM`+`LOG` centrado (LOG en acento)                          | A         | ✅     |
| Icono usuario arriba derecha (en vez de avatar circular)               | A         | ✅     |
| Borde inferior de cabecera                                             | A         | ✅     |
| Nav inferior oscura con borde superior (vs píldora acento actual)      | A         | ✅     |
| Etiquetas texto en pestañas (vs solo aria-label)                       | A         | ✅     |
| Pestaña activa: acento + barra superior (vs píldora oscura `layoutId`) | A         | ✅     |
| Pestañas: INICIO·RUTINAS·CARDIO·**STATS**·AJUSTES (vs HISTORIAL)       | A         | ✅     |
| Icono cardio = onda de pulso (vs `IconShoe`)                           | A         | ✅     |
| Cajón lateral con rutas secundarias (AppDrawer, regla B)               | C (nuevo) | ✅     |

### Fase 2 — Cardio (CardioPage) ✅ **COMPLETADO**

| Elemento mockup                                                           | Clase                               | Estado |
| ------------------------------------------------------------------------- | ----------------------------------- | ------ |
| Fila KPI: SESIONES / TIEMPO / DISTANCIA sin tarjeta                       | A                                   | ✅     |
| 5 tipos en fila (CORRER·BICI·NADAR·MONTAÑA·HIIT), activo con borde acento | A/B (8 tipos actuales se conservan) | ✅     |
| `GRABANDO` + cronómetro gigante con décimas en acento                     | A                                   | ✅     |
| PAUSAR (relleno) + TERMINAR (contorno)                                    | A                                   | ✅     |
| ACTIVIDAD RECIENTE con separadores punteados                              | A                                   | ✅     |

### Fase 3 — Workout (WorkoutPage) ✅ **COMPLETADO**

| Elemento mockup                                            | Clase | Estado |
| ---------------------------------------------------------- | ----- | ------ |
| Cronómetro de sesión + REANUDAR                            | A     | ✅     |
| Título rutina·día                                          | A     | ✅     |
| Ejercicio + SERIE n                                        | A     | ✅     |
| Campos KG/REPS gigantes con subrayado                      | A     | ✅     |
| Botón check en acento                                      | A     | ✅     |
| Lista series con badges CALENT./PR y separadores punteados | A     | ✅     |
| Chips CALC. DISCOS / 1RM / NOTAS                           | A     | ✅     |
| Píldora flotante descanso con barra de progreso            | A     | ✅     |

### Fase 4 — Stats (StatsPage) ✅ **COMPLETADO ~90%**

| Elemento mockup                                         | Clase | Estado                |
| ------------------------------------------------------- | ----- | --------------------- |
| `RENDIMIENTO` + rango de fechas                         | A     | ✅                    |
| RACHA / VOLUMEN gigantes                                | A     | ✅                    |
| VOL. SEMANAL con barras L-M-X-J-V-S (hoy en acento)     | A     | ✅                    |
| 1RM estimado en línea de acento sobre rejilla de puntos | A     | ✅                    |
| MAPA DE ACTIVIDAD en cuadrícula                         | A     | ✅ (en UserStatsPage) |

### Fase 5 — Verificación ✅ **COMPLETADA**

| Item                                                 | Estado                |
| ---------------------------------------------------- | --------------------- |
| `npm run lint && npm run type-check && npm run test` | ✅                    |
| Revisión en ambos temas a ~390 px (Playwright)       | ✅                    |
| Verificación en dispositivo Android                  | ⬜ (pendiente manual) |

---

## 3. 🟡 EXERCISEDB CATALOG — Pendiente (openspec/changes/add-exercisedb-catalog/tasks.md)

| ID  | Item                                                                     | Prioridad | Estado      |
| --- | ------------------------------------------------------------------------ | --------- | ----------- |
| 1.5 | Validar respuestas ExerciseDB con Zod antes de mapear (fallo controlado) | 🟢 Baja   | ⬜ Diferido |

---

## 4. 🟡 LIFT ANALYSIS — Prototipo (docs/LIFT_ANALYSIS_PLAN.md) ✅ **COMPLETADO**

> Fase 1: script local. **Estado: IMPLEMENTADO Y FUNCIONANDO**.

### Entorno (✅ preparado)

| Item                                                                  | Estado |
| --------------------------------------------------------------------- | ------ |
| Python 3.12.10 instalado (`%LOCALAPPDATA%\Programs\Python\Python312`) | ✅     |
| venv creado: `tools/lift-analysis/.venv`                              | ✅     |

### Implementado y verificado

| Archivo/Acción                                                           | Estado |
| ------------------------------------------------------------------------ | ------ |
| `tools/lift-analysis/requirements.txt` (ultralytics, supervision, scipy) | ✅     |
| `tools/lift-analysis/analyze_lift.py` (CLI + pipeline completo)          | ✅     |
| `tools/lift-analysis/README.md`                                          | ✅     |
| `.gitignore`: `tools/lift-analysis/.venv/`, `tools/lift-analysis/out/`   | ✅     |
| `pip install -r requirements.txt`                                        | ✅     |
| Vídeos de prueba propios (vista lateral, cámara fija)                    | ✅     |
| Output de prueba: `tools/lift-analysis/out/video_prueba_metrics.json`    | ✅     |
| Vídeo anotado: `tools/lift-analysis/out/video_prueba_annotated.mp4`      | ✅     |

### Pipeline implementado (analyze_lift.py)

```
[1] YOLOv8-pose por frame → keypoints (muñecas L=9, R=10, conf≥0.5)
[2] Proxy barra = punto medio de ambas muñecas
[3] Serie temporal Y(t) + Savitzky-Golay (window=11, polyorder=2)
[4] Segmentación: scipy.signal.find_peaks (prominence 30% ROM, distance 0.5s)
[5] Métricas/rep: ROM, duración, velocidad media/pico concéntrica
[6] Render: esqueleto + polyline bar path + HUD → VideoSink → mp4
[7] JSON + tabla por consola
```

---

## 5. 🟡 iOS — Paridad Android → iOS (IOS_MANUAL.md)

### Funciones nativas no portadas

| Función                                        | Estado iOS         | Esfuerzo | Notas                                                       |
| ---------------------------------------------- | ------------------ | -------- | ----------------------------------------------------------- |
| App icon dinámico por acento                   | ❌ No portado      | Medio    | API Alternate Icons + PNGs por acento + plugin Swift        |
| Widget racha pantalla inicio                   | ❌ No portado      | Alto     | Target WidgetKit aparte                                     |
| Recordatorio 2º plano (>48h)                   | ❌ No portado      | Alto     | `BGTaskScheduler` (restricciones más estrictas que Android) |
| Push remoto (APNs)                             | ⚠️ Requiere pago   | —        | Apple Developer 99$/año                                     |
| TestFlight / App Store                         | ⚠️ Requiere pago   | —        | Apple Developer 99$/año                                     |
| Bloqueo biométrico al arrancar (SceneDelegate) | ⬜ Sin implementar | Medio    | Equivalente al `lockView` nativo de Android                 |

### Camino A — IPA sin firmar por CI + sideload ✅ **COMPLETADO**

```
[1] Lanzar workflow iOS Build en GitHub Actions (~10-15 min) ✅
[2] Descargar artifact GymLog-ipa-unsigned ✅
[3] Refirmar con Sideloadly/AltStore/Esign (Apple ID gratuito) ⬜ (manual)
[4] Límite: caduca 7 días, max 3 apps, sin APNs
```

**Ejecución:** [#7](https://github.com/Haplee/gymlog/actions/runs/48401543178) · `success` · 4m 58s  
**Artifact:** `GymLog-ipa-unsigned` (5.15 MB) · expira 2027-03-09

### Camino B — Xcode (requiere Mac)

```
[1] npm run build
[2] npx cap add ios --packagemanager CocoaPods
[3] npx cap sync ios
[4] Copiar plugins: cp ios-custom/*.swift ios-custom/*.m ios/App/App/
[5] ruby add-plugin-to-target.rb
[6] bash Info.plist.patch.sh
[7] npx cap open ios (firmar con Apple ID en Xcode)
```

### Verificación requerida (requiere Mac)

| Item                             | Estado |
| -------------------------------- | ------ |
| Face ID en vivo                  | ⬜     |
| OAuth Google vía deep link       | ⬜     |
| Safe-area (notch/Dynamic Island) | ⬜     |
| IndexedDB en WKWebView           | ⬜     |
| Haptics                          | ⬜     |
| Overlay biométrico al lanzar     | ⬜     |

---

## 6. 🟠 AUDITORÍA — Deuda técnica (AUDIT_REPORT_2026-07-11.md)

### Refactors pendientes (páginas gigantes)

| Archivo             | Líneas | Prioridad | Esfuerzo estimado |
| ------------------- | ------ | --------- | ----------------- |
| `HistoryPage.tsx`   | 1316   | 🔴 Alta   | ~8h               |
| `StatsPage.tsx`     | 1027   | 🔴 Alta   | ~6h               |
| `WorkoutPage.tsx`   | 812    | 🟠 Media  | ~4h               |
| `UserStatsPage.tsx` | 757    | 🟠 Media  | ~4h               |

### Tests pendientes ✅ **COMPLETADOS**

| Archivo              | Cobertura anterior | Cobertura actual | Estado |
| -------------------- | ------------------ | ---------------- | ------ |
| `excelExport.ts`     | 42%                | ~98%             | ✅     |
| `kpiCalculations.ts` | 51%                | ~95%+            | ✅     |
| `historyHelpers.ts`  | 22%                | ~90%+            | ✅     |

### Dead code (knip — verificar falsos positivos)

| Tipo             | Conteo                                                         | Acción             |
| ---------------- | -------------------------------------------------------------- | ------------------ |
| Archivos sin uso | 5 (`public/sw-custom.js`, `scripts/optimize-images.mjs`, etc.) | Verificar y borrar |
| Exports sin uso  | 39                                                             | Auditar            |
| Tipos sin uso    | 29                                                             | Auditar            |

### DevOps

| Item                                            | Prioridad | Esfuerzo |
| ----------------------------------------------- | --------- | -------- |
| Coverage gates + SARIF upload a GitHub Security | 🟢 Baja   | ~1h      |
| Lighthouse CI                                   | 🟢 Baja   | ~2h      |

---

## 7. 🟢 EJERCICIO MEDIA — Contenido (docs/exercise-media-and-ios.md)

| Item                                                           | Archivo            | Estado |
| -------------------------------------------------------------- | ------------------ | ------ |
| Subir GIFs/WebP a Supabase Storage (bucket `exercise-media`)   | Dashboard Supabase | ⬜     |
| Asignar `media_url` a ejercicios públicos por SQL              | SQL Editor         | ⬜     |
| Formato: WebP animado o MP4 (mejor que GIF en WebView Android) | —                  | ⬜     |
| Mantener archivos <1 MB                                        | —                  | ⬜     |

---

## 8. 📊 AGRUPACIÓN POR PRIORIDAD Y ESFUERZO

### 🚀 Quick wins (<30 min) ✅ **TODOS COMPLETADOS**

| Item                                          | Ref       | Estado                       |
| --------------------------------------------- | --------- | ---------------------------- |
| ~~`npm i @dnd-kit/utilities` (declarar dep)~~ | ~~S1~~    | ✅ **HECHO**                 |
| Subir 2 reglas jsx-a11y de `warn` a `error`   | S3        | ✅ **HECHO**                 |
| Arreglar `npm run analyze` en Windows         | S4        | ✅ **HECHO** (ya funcionaba) |
| Borrar 4 archivos fuente muertos              | Dead code | ✅ **HECHO**                 |

### 📐 Correcciones (1-3h) ✅ **COMPLETADAS**

| Item                                                           | Ref | Esfuerzo | Estado       |
| -------------------------------------------------------------- | --- | -------- | ------------ |
| Bug B2: `resolveOrCreateExercise` + migración `lower(name)`    | B2  | ~2h      | ✅ **HECHO** |
| Tests restantes (excelExport, kpiCalculations, historyHelpers) | §6  | ~3h      | ✅ **HECHO** |

### 🏗️ Proyectos nuevos (medio día+)

| Proyecto                                | Ref | Esfuerzo | Estado       |
| --------------------------------------- | --- | -------- | ------------ |
| UI: verificación final mockups (Fase 5) | §2  | ~4h      | ✅ **HECHO** |
| Lift Analysis: ya completado            | §4  | —        | ✅ **HECHO** |

### 🧱 Refactors grandes (sesión dedicada)

| Refactor                      | Ref | Esfuerzo |
| ----------------------------- | --- | -------- |
| HistoryPage 1316→~300 líneas  | §6  | ~8h      |
| StatsPage 1027→~300 líneas    | §6  | ~6h      |
| WorkoutPage 812→~400 líneas   | §6  | ~4h      |
| UserStatsPage 757→~300 líneas | §6  | ~4h      |

### 📱 iOS

| Item                                           | Ref | Esfuerzo                  | Estado       |
| ---------------------------------------------- | --- | ------------------------- | ------------ |
| Camino A: CI + sideload                        | §5  | 0h (solo lanzar workflow) | ✅ **HECHO** |
| Camino B: Xcode (requiere Mac)                 | §5  | ~2h setup                 | ⬜           |
| Portar app icon dinámico                       | §5  | ~4h                       | ⬜           |
| Portar widget racha                            | §5  | ~8h                       | ⬜           |
| Portar recordatorio 2º plano                   | §5  | ~6h                       | ⬜           |
| Bloqueo biométrico al arrancar (SceneDelegate) | §5  | ~2h                       | ⬜           |

---

## 9. CÓMO RETOMAR CADA TRABAJO

| Trabajo           | Comando/frase para Claude                                                            |
| ----------------- | ------------------------------------------------------------------------------------ |
| UI mockups README | "implementa la Fase 5 (verificación) del plan de plan.md"                            |
| Bug B2            | "arregla el bug 4.2 de docs/audits/ANALISIS_LOGICA.md (ejercicio custom duplicable)" |
| ExerciseDB 1.5    | "implementa validación Zod para ExerciseDB (item 1.5 de add-exercisedb-catalog)"     |
| Lift Analysis     | "ya completado — ver tools/lift-analysis/analyze_lift.py"                            |
| iOS               | "sigue el Camino A/B para iOS según IOS_MANUAL.md"                                   |
| Refactor página   | "refactoriza src/features/stats/pages/HistoryPage.tsx (1316 líneas → ~300)"          |
| Ejercicio media   | "sigue la guía de docs/exercise-media-and-ios.md para subir GIFs a Supabase"         |
| Tests cobertura   | "añade tests para shared/lib/excelExport.ts (cobertura actual 42%)"                  |
