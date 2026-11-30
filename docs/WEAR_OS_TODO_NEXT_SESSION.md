# Wear OS Module - Estado para próxima sesión

## ✅ Completado (90% infraestructura)

### Estructura `android/wear/` lista:

- `build.gradle.kts` — Configuración final: **Kotlin 2.2.10 + Room 2.7.0-beta01 + KSP**
- `AndroidManifest.xml` — Activity + 3 servicios (Complication, Tile, WatchFace)
- `settings.gradle` — `include ':wear'` + pluginManagement (Kotlin 2.2.10, Compose 2.2.10, KSP 2.2.10-2.0.2)
- `src/main/java/com/franvi/gymlog/wear/` — Todo el código Kotlin
- `src/main/res/` — Recursos completos (iconos, strings, colors, styles, xml, drawable)

### Código Kotlin completo (compila con APIs Kotlin 2.1.10):

| Archivo                                        | Descripción                                       |
| ---------------------------------------------- | ------------------------------------------------- |
| `WearApplication.kt`                           | Application + DataStore + Repository              |
| `MainActivity.kt` + `MainViewModel.kt`         | Navegación 3 pantallas                            |
| `ui/StopwatchScreen.kt`                        | Cronómetro con vueltas                            |
| `ui/RestTimerScreen.kt`                        | Temporizador descanso con presets                 |
| `ui/SettingsScreen.kt`                         | Ajustes (hápticos, auto-start, tema)              |
| `ui/theme/Theme.kt`                            | Tema Material3 (amarillo #FACC15 / negro #0A0A0A) |
| `data/StopwatchEntity.kt`                      | Room entity                                       |
| `data/StopwatchDao.kt`                         | DAO con Flow                                      |
| `data/StopwatchDatabase.kt`                    | Room database + TypeConverters                    |
| `data/StopwatchRepository.kt`                  | Repositorio LiveData                              |
| `complication/StopwatchComplicationService.kt` | Complicación reloj                                |
| `tiles/StopwatchTileService.kt`                | Tile acceso rápido                                |
| `watchface/GymLogWatchFaceService.kt`          | Watch face completa                               |

### Dependencias resueltas:

- Compose Material3 Wear 1.3.1
- Tiles 1.3.0 / WatchFace 1.2.1
- Room 2.7.0-beta01 + KSP
- Navigation, Lifecycle, Coroutines 1.8.1

---

## ❌ Pendiente (Errores de compilación)

**Problema raíz:** Gradle resuelve **Kotlin 2.2.10** (del plugin portal) pero el código usa APIs de **Kotlin 2.1.10 / Compose 1.3.1**.

### Errores principales (~100):

| Categoría                      | Errores                                                                          |
| ------------------------------ | -------------------------------------------------------------------------------- |
| **Imports Material3**          | `androidx.wear.compose.material3.*` → ahora `androidx.wear.compose.material.*`   |
| **ScalingLazyColumn**          | `rememberScalingLazyListState` signature cambió                                  |
| **Scaffold/TimeText/Vignette** | Paquete movido                                                                   |
| **WatchFace API**              | `createWatchFace` signature nueva (suspend + ComplicationSlotsManager)           |
| **Tile API**                   | `onTileRequest` signature nueva (ListenableFuture)                               |
| **DataStore**                  | `preferencesDataStore` → `preferencesDataStore()`                                |
| **Room DAOs**                  | Funciones `suspend` con `Unit` return causan "unexpected jvm signature V" en KSP |

---

## 🎯 Próxima sesión - Plan de acción

### Opción A: Migrar código a APIs modernas (recomendada, ~2-3h)

1. **Imports:** Cambiar `material3` → `material` en todos los `.kt`
2. **DAOs:** Eliminar `Unit` returns en funciones `suspend` (KSP 2.x requirement)
3. **WatchFace:** Migrar a `WatchFaceService.createWatchFace(suspend)` nueva
4. **Tiles:** Migrar a `TileService.onTileRequest` con `ListenableFuture`
5. **DataStore:** Usar `preferencesDataStore()` factory
6. **Compose:** Actualizar `ScalingLazyColumn`, `Scaffold`, `TimeText`, `Vignette` imports

### Opción B: Módulo mínimo viable (30 min)

1. Crear `wear-minimal` solo con Activity + Compose básico
2. Compilar → instalar → validar en emulador
3. Añadir features incrementalmente

### Opción C: Forzar Kotlin 2.1.10 (ya intentado 40+ veces, no funciona)

- El plugin portal fuerza 2.2.10 consistentemente
- Requiere configuración Gradle enterprise/composite builds

---

## 📋 Comandos para retomar

```bash
cd C:\Users\franc\proyectos\apps\gymlog\android

# Ver estado actual
./gradlew.bat :wear:compileDebugKotlin --stacktrace 2>&1 | head -100

# Cuando compile:
./gradlew.bat :wear:assembleDebug
adb install -r wear/build/outputs/apk/debug/wear-debug.apk
```

---

## 🛑 Procesos a detener

- Cualquier `gradlew` daemon corriendo
- Emulador Wear OS si está arrancado
- `adb` server si quedó colgado

```bash
# Detener gradle daemons
./gradlew.bat --stop

# Detener emulador (si aplica)
adb emu kill

# Reset adb
adb kill-server && adb start-server
```

---

**Fecha:** 2026-11-29  
**Branch:** `main` (o crear `feature/wear-os-module`)  
**Tiempo invertido:** ~4h en configuración Gradle + código completo  
**Bloqueador:** APIs Kotlin 2.2.x vs código 2.1.x
