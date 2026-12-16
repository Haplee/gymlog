# QA Android real — GymLog (2026-12-11)

Dispositivo: emulador Android `Pixel_9a` (Android 17, 1080x2400, density 420), ADB `emulator-5554`.
Al inicio del encargo **no había ningún dispositivo conectado**; se levantó el AVD `Pixel_9a` (WHPX) y se conectó ADB.
Variantes instaladas: release `com.franvi.gymlog` 6.3.8 y debug `com.franvi.gymlog.fitbody` 6.3.9.
Interacción: **CDP real sobre el WebView debug** con Playwright (`chromium.connectOverCDP`), URL `https://localhost/`.
La release NO expone WebView debugging (CDP 9223 falla), así que en release solo hay capturas de pantalla.

## Resultados

| Flujo                             | Resultado                | Evidencia                                                                                                                          | Observado                                                                                                                                                                                                           |
| --------------------------------- | ------------------------ | ---------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F0 Preflight                      | PASS                     | `F0_preflight.txt`, `F0_debug_launch.png`, `F0_debug_state2.png`                                                                   | Debug arranca con sesión iniciada y entreno activo. CDP debug OK (`/json/version` Chrome/158).                                                                                                                      |
| F1 Historial                      | PASS                     | `F1_history.png`, `F1_history_logcat.txt`                                                                                          | Carga 3 sesiones (Curl-up, Dominadas, Crunch) sin error visible. 0 ocurrencias de 42804.                                                                                                                            |
| F1 Estadísticas                   | PASS                     | `F1_stats.png`, `F1_stats_logcat.txt`                                                                                              | KPIs y gráficas cargan; RPC `get_workouts_with_sets` 200. 0 ocurrencias de 42804.                                                                                                                                   |
| F1 Pull-to-refresh                | DISCREPANCIA             | `F1_history_pull_mid.png`, `F1_history_pull_after.png`                                                                             | Swipe descendente real no muestra indicador ni dispara peticiones (0 requests nuevas, 0 elementos refresh/progressbar). No implementado.                                                                            |
| F2 Check + auto-add               | PASS (parcial)           | `F2_search_press_banca.png`, `F2_set1_filled.png`, `F2_set1_completed.png`, `F2_set3_completed_row4.png`, `F2_guardar_visible.png` | ✓ marca fila verde, añade fila nueva heredando 80/10 y luego 82.5/8. Guardar visible; **no se pulsó**.                                                                                                              |
| F2 Toggle off/on ✓                | **FAIL (bug)**           | `F2_toggle_real_click.png`, `F2_toggle_off_row1.png`                                                                               | El botón "descompletar" no responde (ni click Playwright real ni click DOM). `handleComplete` siempre hace `completed: true`.                                                                                       |
| F2 Caso borde borrar autoañadida  | PASS (por diseño)        | `F2_edge_delete_autoadded.png`                                                                                                     | Al borrar la última fila autoañadida, reaparece una nueva (efecto `last.completed && !last.autofilled`).                                                                                                            |
| F2 i18n aria                      | FAIL (bug)               | `F2_row1_completed.png`                                                                                                            | `aria-label` literal `workout.uncomplete_set` (clave inexistente en resources).                                                                                                                                     |
| F3 Animaciones                    | FAIL / DISCREPANCIA_SPEC | `F3_animations.mp4`, `F3_contact_sheet.png`, `F3_press_scale.png`, `F3_after_3s.png`                                               | Press medido `matrix(0.838)` ≈0.85 (spec pedía 0.98). Verde de completado **persiste >3.2s** (`ring-success/50 bg-success/5`), no es flash de 400ms. Código: delay `0.03*i` (30ms) vs 15ms pedido; sin flash ámbar. |
| F4 Badge HIST (clave)             | PASS                     | code + `resources.ts`                                                                                                              | `workout.home_history_badge_short` = `HIST` en es/en; no se usa `workout.history_badge_short` (inexistente).                                                                                                        |
| F4 Badge HIST (visual)            | BLOQUEADO                | `F4_release_launch.png`                                                                                                            | Home release: rutina de hoy sin ejercicios con historial ⇒ no se renderiza badge. Debug tiene entreno activo; no se descartó por seguridad.                                                                         |
| F4 "Historial vacío muestra HIST" | DISCREPANCIA_UBICACION   | `F1_history.png`                                                                                                                   | La página Historial no renderiza ese badge (solo `EmptyWorkoutState` en Home/rutina). Historial no está vacío (3 sesiones).                                                                                         |
| F5 ActionBar                      | DISCREPANCIA             | `F5_top.png`, `F5_mid.png`, `F5_bottom.png`                                                                                        | Guardar está al final del contenido (top: y≈1708 fuera de viewport; bottom: y≈524 visible). Cancelar está arriba y se oculta al bajar. No son sticky.                                                               |
| F3 modal Bilbo i18n               | FAIL (bug)               | `F2_row1_completed.png`                                                                                                            | Modal "Método Bilbo" muestra clave cruda `common.got_it`; la clave existe como `got_it` en otro namespace.                                                                                                          |

## Hallazgos reales (no solo expectativa)

1. **No se puede descompletar una serie**: `SetRow.handleComplete` no alterna; siempre `ctx.updateSet(i, { completed: true })` (`WorkoutSetList.tsx:130-140`). El `aria-label` dice descompletar, pero es no-op.
2. **Flash verde permanente**: `useEffect` de `justCompleted` se re-dispara al resetear (`WorkoutSetList.tsx:80-87`), dejando `ring-success/50 bg-success/5` indefinidamente (>3.2s comprobado).
3. **Claves i18n crudas**: falta `workout.uncomplete_set` en `resources.ts` y `common.got_it` apunta a un namespace sin esa clave (`BilboCycleCard.tsx:316`).
4. **Pull-to-refresh inexistente** en Historial (confirmado por red y DOM).
5. **ActionBar no sticky** y sin Cancelar; Guardar puede quedar bajo la bottom nav (mid: y 873-918, tapado por `NAV`).
6. Menor: 404 en `GET /rest/v1/exercise_goals` durante Estadísticas; la UI no muestra error (posible tabla/migración ausente). No bloquea F1.

## Comandos clave

```powershell
adb devices -l
& "$env:ANDROID_HOME\emulator\emulator.exe" -avd Pixel_9a -no-snapshot-save -no-boot-anim -gpu swiftshader_indirect
adb shell dumpsys package com.franvi.gymlog | findstr versionName
adb shell dumpsys package com.franvi.gymlog.fitbody | findstr versionName
adb shell monkey -p com.franvi.gymlog.fitbody -c android.intent.category.LAUNCHER 1
adb shell pidof com.franvi.gymlog.fitbody
adb forward tcp:9222 localabstract:webview_devtools_remote_<PID>
curl http://127.0.0.1:9222/json/version
node artifacts/e2e-android/2026-12-11/cdp.mjs dump
adb shell input swipe 540 430 540 1250 450
adb shell screenrecord --time-limit 15 /sdcard/f3.mp4
adb pull /sdcard/f3.mp4 artifacts/e2e-android/2026-12-11/F3_animations.mp4
```

## Notas / limitaciones

- No se guardó ningún entreno ni se introdujeron credenciales.
- La sesión debug quedó con series de prueba **sin guardar** (Press banca). Para limpiarla, descartar desde la app; no se hizo por seguridad.
- El video del emulador salió a ~6 fps y 8.7s; no permite medir ms. Las métricas de animación se validaron por DOM/computed styles.
- Release no permite CDP; F4 visual quedó bloqueado.
