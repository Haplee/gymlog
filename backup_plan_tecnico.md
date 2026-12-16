# Plan Técnico Verificable - Cierre de 3 Pendientes Finales GymLog

## Información del Contexto

- **Repositorio**: GymLog (React + TypeScript + Vite + Capacitor/Android)
- **Fecha**: 2026-12-15
- **Desarrollador**: Francisco Vidal (Haplee)
- **Modo**: SOLO LECTURA - No se modifican archivos
- **Objetivo**: Plan técnico para cerrar 3 pendientes antes de la compilación E2E B4

---

## PUNTO 1: Ajuste del `applicationIdSuffix` en `android/app/build.gradle`

### Archivo y líneas exactas

- **Archivo**: `C:\Users\franc\proyectos\apps\gymlog\android\app\build.gradle`
- **Línea 75**: `applicationIdSuffix ".fitbody"`

### Causa raíz confirmada en código

El bloque `buildTypes { debug { ... } }` (líneas 64-77) contiene:

```kotlin
debug {
    // Variante de prueba: sufijo propio para que se instale JUNTO a la app
    // real (com.franvi.gymlog) sin sobrescribirla.
    applicationIdSuffix ".fitbody"
}
```

- El `namespace` (línea 26) ya es `com.franvi.gymlog`
- El `applicationId` en `defaultConfig` (línea 35) también es `com.franvi.gymlog`
- El sufijo `.fitbody` hace que el APK debug se instale como `com.franvi.gymlog.fitbody`
- Esto causa discrepancia entre Gradle, Capacitor y los comandos ADB
- Referencia en docs: `INFORME_FINAL.md` línea 88-131 explica que el `.fitbody` fue un sufijo de "prueba" que debía aplicarse solo al debug y que se prefería el paquete `com.franvi.gymlog`

### Cambio concreto mínimo

**Eliminar la línea 75** (`applicationIdSuffix ".fitbody"`) del bloque `debug { ... }` en `android/app/build.gradle`.

El bloque queda así después:

```kotlin
debug {
    // Comentario removido o mantenido sin el suffix
    // Ya no se aplica applicationIdSuffix
}
```

O simplemente remover la línea `applicationIdSuffix ".fitbody"`.

### Riesgo

- **Bajo**. Cambio puramente de configuración de Gradle.
- El namespace Java sigue siendo `com.franvi.gymlog` (línea 26), por lo que el paquete de código fuente no cambia.
- No afecta a builds release (el `applicationIdSuffix` solo estaba en `debug`).
- El CI (`assembleDebug`) continuará funcionando.

### Cómo verificar

1. Ejecutar `npm run build && npx cap sync android && cd android && ./gradlew assembleDebug`
2. Verificar el nombre del paquete instalado:
   ```powershell
   adb shell pm list packages | grep gymlog
   # Debería mostrar: com.franvi.gymlog (sin .fitbody)
   ```
3. Comparar antes/después:
   - Antes: `com.franvi.gymlog.fitbody`
   - Después: `com.franvi.gymlog`

### Nota adicional

Los archivos `openspec/changes/recalibrate-fitbody-hierarchy/tasks.md` y el informe final docs documentan el historial de este sufijo, confirmando que su remoción es el cambio intencionado para alinear los paquetes.

---

## PUNTO 2: Nit visual en el overlay "Detener" (padding horizontal)

### Contexto y ambigüedad resuelta

El usuario señala ambigüedad: existe `RestTimer` (usa `workout.stop_alarm` = "Detener") y puede haber botón de detener GPS/ruta. Tras inspeccionar el código:

**Resultado**: El botón "Detener" con etiqueta exacta "Detener" (`t('workout.stop_alarm')`) se encuentra en el componente `RestTimer.tsx` cuando la alarma suena (líneas 137-160). Este es un overlay modal fijo que aparece al final del tiempo de descanso.

No se encontró un botón "Detener" en la vista de ruta/GPS activo con esa etiqueta exacta. El GPS toggle usa `t('cardio.gps_track_route')` y el botón de finalizar en ActiveSessionCard usa `t('cardio.finish')`.

### Archivo y líneas exactas

- **Archivo**: `C:\Users\franc\proyectos\apps\gymlog\src\features\workout\components\RestTimer.tsx`
- **Líneas 151-158**: El botón "Detener" en el overlay de alarma sonando

```tsx
if (alarmRinging) {
  return (
    ...
    <button
      type="button"
      onClick={handleDismissAlarm}
      className="min-h-[56px] min-w-[56px] rounded-full bg-accent text-accent-fg font-bold text-lg shadow-glow active:scale-95"
      aria-label={t('workout.stop_alarm')}
    >
      {t('workout.stop_alarm')}  {/* Texto: "Detener" */}
    </button>
    ...
  );
}
```

### Causa raíz confirmada en código

El botón carece de padding horizontal (`px-` classes). El `className` actual es:

```
"min-h-[56px] min-w-[56px] rounded-full bg-accent text-accent-fg font-bold text-lg shadow-glow active:scale-95"
```

Sin `px-4` o `px-6`, el texto "Detener" queda pegado a los bordes laterales del botón redondo (`rounded-full`), lo que causa mala nit visual.

### Cambio concreto mínimo

**Añadir `px-4`** (o `px-6` según consistencia de diseño) al `className` del botón en `RestTimer.tsx` línea 155.

**Opción A - Padding conservador (`px-4`):**

```
className="min-h-[56px] min-w-[56px] rounded-full bg-accent text-accent-fg font-bold text-lg shadow-glow px-4 active:scale-95"
```

**Opción B - Padding más amplio (`px-6`):**

```
className="min-h-[56px] min-w-[56px] rounded-full bg-accent text-accent-fg font-bold text-lg shadow-glow px-6 active:scale-95"
```

**Decision**: Usar `px-4` para mantener consistencia con el resto del diseño del proyecto, donde `px-4` es el padding horizontal estándar para botones (visitado en `Layout.tsx:287`, `AppDrawer.tsx:151`, `SettingsPage.tsx`, etc.). El `px-6` se usa en menos lugares pero también es consistente.

El cambio es mínimo: añadir `px-4` (o `px-6`) en la cadena de clases del botón. No afecta la funcionalidad, solo la presentación visual.

### Riesgo

- **Muy bajo**. Solo se añade una clase Tailwind `px-4` (o `px-6`) al `className` existente.
- No afecta el layout, el tamaño del botón ni la funcionalidad.
- El botón ya tiene `min-h-[56px] min-w-[56px]`, el padding solo afecta el espacio interior del texto.

### Cómo verificar

1. After build, abrir la app en el emulador
2. Navegar hasta un ejercicio con descanso programado que haga sonar la alarma
3. Cuando la alarma suene, ver el overlay con el botón "Detener"
4. Confirmar que el texto "Detener" tenga espacio horizontal interior y no toque los bordes del círculo rojo
5. Comparar con otros botones de la app que sí tienen `px-4` (ej. botones de configuración) para validar consistencia visual

### Confirmación de cuál es el botón "Detener" correcto

El usuario pidió confirmar: "Confirma cuál es el de "vista de ruta/GPS activo"".

**Respuesta**: El botón "Detener" con etiqueta `workout.stop_alarm` = "Detener" está en el **overlay de alarma del RestTimer** (componente `RestTimer.tsx:151-158`), que aparece cuando finaliza el tiempo de descanso y la alarma comienza a sonar. Este overlay es `fixed inset-0 z-50` (modal sobre toda la app). No se encontró un botón "Detener" con esa etiqueta exacta en la vista de ruta/GPS activo - los botones allí usan etiquetas `cardio.gps_track_route` y `cardio.finish`.

Si el usuario quiso decir otro botón "Detener", la evidencia en el código apunta al RestTimer como el único con esa etiqueta exacta.

---

## PUNTO 3: Recompilación y repetición de la prueba E2E B4 (GPS + Foreground Service)

### Contexto del bug bloqueante

**Problema identificado en**: `C:\Users\franc\proyectos\apps\gymlog\src\features\cardio\pages\CardioPage.tsx`
**Líneas 100-114**: Efecto `useEffect` con `isGPSTracking` en las dependencias:

```tsx
useEffect(() => {
  if (isActive && activeType && !isGPSTracking && gpsInitialized) {
    // Session started - if GPS was enabled, start tracking
    // The GPS toggle will handle starting the tracker
  }
  if (!isActive && isGPSTracking) {
    // Session ended - stop GPS tracking
    gpsTracker.stop().then((distance) => {
      updateGPSDistance(distance);
    });
    resetGPS();
  }
}, [isActive, activeType, isGPSTracking, gpsInitialized, updateGPSDistance, resetGPS]);
```

**El bug**: Cuando el usuario activa el toggle "Rastrear ruta con GPS" **sin sesión activa**, el efecto dispara `gpsTracker.stop()` + `resetGPS()` y apaga el toggle (`false -> true -> false` en el mismo milisegundo), impidiendo arrancar el tracking GPS.

**Análisis de la causa raíz**:

1. El efecto tiene `isGPSTracking` en las dependencias `[isActive, activeType, isGPSTracking, ...]`
2. Cada vez que el usuario cambia el toggle (true/false), el efecto se ejecuta
3. Cuando `isGPSTracking` cambia de `false` a `true` y `isActive` es `falso`:
   - Primera condición `isActive && activeType && !isGPSTracking && gpsInitialized` es `falso` (por `isActive=false`)
   - Segunda condición `!isActive && isGPSTracking` es `cierto`
   - Se ejecuta `gpsTracker.stop()` + `resetGPS()` — ¡esto detiene el GPS y lo reinicia!
4. El resultado: el toggle se activa y inmediatamente el efecto lo desactiva, yendo de `false->true->false` en el mismo frame

**Este bug bloquea el escenario B4** porque el usuario no puede activar el seguimiento GPS sin una sesión activa.

### Corrección mínima propuesta

**Quitar `isGPSTracking` de las dependencias del efecto**. El efecto solo debe reaccionar a cambios de estado de sesión (`isActive`, `activeType`), no a cambios del toggle de GPS.

**Efecto después de la corrección**:

```tsx
useEffect(() => {
  if (isActive && activeType && !isGPSTracking && gpsInitialized) {
    // Session started - if GPS was enabled, start tracking
    // The GPS toggle will handle starting the tracker
    // (No action needed aquí - el handleStart hará el start cuando inicie sesión)
  }
  // Removido: if (!isActive && isGPSTracking) { gpsTracker.stop(); resetGPS(); }
  // La limpieza de GPS al terminar sesión debe hacerse en otro lugar
}, [isActive, activeType, gpsInitialized, updateGPSDistance, resetGPS]);
```

**¿Por qué esto funciona?**:

1. Al remover `isGPSTracking` de las dependencias, el efecto ya no se ejecuta cuando el usuario alterna el toggle GPS
2. El efecto solo se ejecuta cuándo `isActive` o `activeType` cambian (es decir, cuándo empieza o termina una sesión real)
3. Cuando el usuario enciende el toggle GPS sin sesión, simplemente cambia el estado `isGPSTracking` en el store — no hay efecto secundario que lo pare
4. Cuando el usuario empieza una sesión con `handleStart()`, este ya llama a `gpsTracker.start()` correctamente (líneas 123-138 de CardioPage.tsx)
5. La limpieza de GPS al terminar sesión debería coordinarse con el ciclo de vida de la sesión, no desde este efecto genérico

**Archivo a modificar**: `src/features/cardio/pages/CardioPage.tsx`, líneas 100-114.

### Alternativa si se quiere conservar la lógica de limpieza

Si se quiere mantener la lógica de `gpsTracker.stop()` + `resetGPS()` al terminar sesión, se debe separar de la dependencia del toggle:

```tsx
useEffect(() => {
  // Solo ejecuta cleanup cuando isActive cambia (sesión empieza/termina)
  // No cuando cambia isGPSTracking (toggle GPS)
}, [isActive, activeType, gpsInitialized, updateGPSDistance, resetGPS]);

// Efecto separado para manejar el toggle GPS (ya existe en lines 53-98 para init,
// y handleStart para empezar tracking cuando hay sesión)
```

Pero la **opción más mínima y segura** es simplemente remover `isGPSTracking` de las dependencias y confiar en `handleStart()` para iniciar el tracking cuando corresponda.

### Riesgo

- **Medio-Bajo**. Cambio en lógica de efectos React.
- **Impacto positivo**: El escenario B4 debería funcionar — el usuario podrá activar GPS toggle sin sesión y después iniciar tracking al empezar una sesión.
- **Riesgo si se hace mal**: Si hay otro código que depende de que este efecto se ejecute al cambiar `isGPSTracking`, podría romper algo. Sin embargo, revisando el código:
  - El efecto `lines 53-98` ya inicializa GPS por sí solo en mount
  - El `handleStart` (lines 116-141) llama explícitamente a `gpsTracker.start()` cuando hay sesión + GPS activado
  - No hay otro lugar que espere este efecto específico con `isGPSTracking` en deps

### Cómo verificar (paso a paso E2E B4)

1. **Aplicar la corrección** en `CardioPage.tsx` (quitar `isGPSTracking` de las dependencias del useEffect líneas 100-114)

2. **Compilar e instalar APK actualizado**:

   ```powershell
   npm run build
   npx cap sync android
   cd android
   ./gradlew assembleDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

3. **Ejecutar escenario B4 en el emulador**:
   - Abrir la app y navegar a la CardioPage
   - Verificar que el usuario esté logueado
   - **Paso B4-1**: Activar el toggle "Rastrear ruta con GPS" (sin haber iniciado una sesión aún)
     - _Expected_: El toggle se queda en "activado" (border-accent bg-accent), no se apaga inmediatamente
   - **Paso B4-2**: Iniciar una sesión de entrenamiento (ej. presionar "Correr")
     - _Expected_: El GPS tracker empieza, la notificación de servicio en primer plano aparece, el satellite icono se anima
   - **Paso B4-3**: Verificar que la ruta GPS se esté grabando
     - Revisar la distancia aumentando en tiempo real
   - **Paso B4-4**: Detener la sesión y verificar el guardado
     - Presionar "Finalizar"
     - Confirmar que el badge GPS activo se quite y el registro se guarde en el historial
   - **Paso B4-5**: Captura del botón "Detener" (del punto 2) con el nuevo padding horizontal, visible en la pantalla de confirmación

4. **Validación en logcat** (opcional pero recomendado):

   ```powershell
   adb logcat -s GymLogApplication GPSTracker:V *:S
   ```
   - Deberían aparecer mensajes de `gpsTracker.start()` exitoso, no de `gpsTracker.stop()` inesperado al togglar GPS

5. **Verificación final**: El APK debe instalarse como `com.franvi.gymlog` (sin `.fitbody` del punto 1), y el botón "Detener" en el overlay de alarma debe tener el padding `px-4` aplicado (del punto 2).

---

## RESUMEN EJECUTIVO

| #   | Pendiente                 | Estado    | Archivo clave                                       | Acción mínima                                                  |
| --- | ------------------------- | --------- | --------------------------------------------------- | -------------------------------------------------------------- |
| 1   | `applicationIdSuffix`     | Pendiente | `android/app/build.gradle:75`                       | Remover `applicationIdSuffix ".fitbody"` de `buildTypes debug` |
| 2   | Padding "Detener" overlay | Pendiente | `src/features/workout/components/RestTimer.tsx:155` | Añadir `px-4` al `className` del botón de alarma               |
| 3   | Bug GPS B4 + E2E repeat   | Pendiente | `src/features/cardio/pages/CardioPage.tsx:100-114`  | Remover `isGPSTracking` de las dependencias `useEffect`        |

**Orden recomendado de ejecución**:

1. Punto 1 (build.gradle) - cambio de configuración simple, valida el paquete correcto
2. Punto 2 (RestTimer padding) - cambio visual, confirma consistencia UI
3. Punto 3 (CardioPage efecto) - arregla el bug bloqueante, habilita B4 E2E

**Después de los 3 puntos**: Compilar, instalar APK, y repetir escenario E2E B4 completo para confirmar que pasa limpio todos los checks (fijación ruta GPS + badge GPS activo + foreground service + captura botón Detener con padding).
