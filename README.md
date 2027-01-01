<div align="center">

<!-- Banner principal -->

![GymLog Banner](https://capsule-render.vercel.app/api?type=waving&color=10b981&height=210&section=header&text=GymLog&fontSize=76&fontAlignY=38&fontColor=0d1012&desc=v7.0%20%C2%B7%20Android%20Nativo%20en%20Kotlin%20%26%20Jetpack%20Compose&descAlignY=62&descAlign=50)

<!-- Tagline animado -->
<a href="https://github.com/Haplee/gymlog">
  <img src="https://readme-typing-svg.demolab.com?font=Space+Grotesk&weight=700&size=22&duration=2800&pause=1100&color=34D399&center=true&vCenter=true&width=680&lines=Cada+serie%2C+m%C3%A1s+fuerte.;Progresi%C3%B3n+real+%C2%B7+Fatiga+muscular+%C2%B7+PRs+exactos.;100%25+gratis.+Sin+anuncios.+Tus+datos+son+tuyos.;Offline-first+con+Room+%2B+Sync+en+la+nube." alt="GymLog Tagline" />
</a>

> **Registro de entrenamientos de fuerza diseñado para levantar pesas, no para luchar contra la app.**

<br>

<!-- Badges principales (1 sola fila limpia) -->

[![Version](https://img.shields.io/badge/v7.0-A3E635?style=for-the-badge&label=RELEASE&labelColor=0D1012)](https://github.com/Haplee/gymlog/releases)
[![Android](https://img.shields.io/badge/KOTLIN%20%2B%20COMPOSE-10B981?style=for-the-badge&logo=android&logoColor=34D399&labelColor=0D1012)](https://developer.android.com/compose)
[![Material 3](https://img.shields.io/badge/MATERIAL%203-34D399?style=for-the-badge&logo=materialdesign&logoColor=34D399&labelColor=0D1012)](https://m3.material.io/)
[![Supabase](https://img.shields.io/badge/SUPABASE-3ECF8E?style=for-the-badge&logo=supabase&logoColor=3ECF8E&labelColor=0D1012)](https://supabase.com/)
[![Free](https://img.shields.io/badge/100%25%20GRATIS-10B981?style=for-the-badge&labelColor=0D1012)](#-privacidad-y-filosofía)
[![License](https://img.shields.io/badge/MIT-94A3B8?style=for-the-badge&label=LICENCIA&labelColor=0D1012)](./LICENSE)

<br>

<!-- Navegación rápida -->

**[Novedades v7.0](#-novedades-destacadas-de-v70)** · **[Identidad visual](#-identidad-visual)** · **[Arquitectura](#%EF%B8%8F-arquitectura-técnica)** · **[Compilación](#-compilación-y-desarrollo-local)** · **[Changelog](#-changelog)** · **[Autoría](#-autoría)**

</div>

---

## Novedades destacadas de v7.0

<table>
<tr>
<td width="50%" valign="top">

### Identidad & Arranque Nativo

- **Nuevo emblema «G» + doble disco olímpico** y flecha ascendente en verde lima, unificado en cabecera, login, splash nativo (**Android 12+**) e iconos adaptativos/redondos.
- **Inicio de sesión renovado**: hero fotográfico con barra olímpica en luz esmeralda, selector animado (_Entrar_ / _Crear cuenta_), objetivos 2×2, indicador de correo válido y **medidor de fortaleza de contraseña**.
- **Onboarding en 3 pasos**: frecuencia semanal (`1–7` días), inventario de equipo y generación automática de rutinas por días.

</td>
<td width="50%" valign="top">

### Mapa Muscular Anatómico

- **Vistas frontal y trasera** de alta precisión con relieves musculares y líneas de fibra adaptadas a modo **Oscuro / Claro**.
- **Nuevo grupo independiente: Antebrazos** (`Antebrazos` / `Forearms`), con chip interactivo propio y conteo directo para ejercicios de agarre y muñeca.
- **Resaltado en directo**: ilumina músculos primarios y secundarios (incluyendo antebrazos en espalda, brazos y cuerpo completo) durante tu sesión.

</td>
</tr>
<tr>
<td width="50%" valign="top">

### Motor de Fuerza & PRs Reales

- **Autoregulación inteligente y Método Bilbo**: sugiere cargas según fatiga intra-sesión, semanal y cardio reciente.
- **Protección de progresión**: consolidación en `RPE ≥ 9.5`, descarga automática (`−12.5 %`) y ajuste real según tus discos, mancuernas y máquinas.
- **Récords personales exactos** por banda de repeticiones con **celebración animada de confeti** (respeta reducción de movimiento).
- **Series completas**: reps, tiempo, unilaterales, peso corporal, lastre, superseries, calentamiento, **AMRAP**, circuito, intervalos y test.

</td>
<td width="50%" valign="top">

### Analítica, Salud & Experiencia

- **Gráficas modernas**: curvas suaves con degradado esmeralda, puntos lima en subidas/PRs y cifras tabulares (`tabular-nums`).
- **ACWR, rachas y heatmap**: volumen semanal, proyección `1RM`, logros y exportación de estadísticas como imagen.
- **Cardio con GPS + Health Connect**: pasos, distancia, calorías, FC y sueño sincronizados.
- **Barra persistente _«Entrenamiento en curso»_**, descanso flotante con alarma, calculadora de discos, widget de inicio, **CSV/Excel (UTF-8 BOM)**, ES/EN y `kg/lb`.

</td>
</tr>
</table>

---

## Identidad visual

La versión **7.0** estrena un lenguaje visual técnico, limpio y con alto contraste, acompañado de **25 paletas de acento** y soporte completo para tema **Oscuro**, **Claro** y **Sistema**:

<div align="center">

![Carbón](https://img.shields.io/badge/CARB%C3%93N-%230D1012-0D1012?style=for-the-badge)
![Superficie](https://img.shields.io/badge/SUPERFICIE-%2314191D-14191D?style=for-the-badge)
![Esmeralda](https://img.shields.io/badge/ESMERALDA-%2310B981-10B981?style=for-the-badge)
![Menta](https://img.shields.io/badge/MENTA-%2334D399-34D399?style=for-the-badge)
![Lima PR](https://img.shields.io/badge/LIMA%20PR-%23A3E635-A3E635?style=for-the-badge&labelColor=0D1012)

</div>

> **Tipografía**: `Space Grotesk` para titulares y cifras de impacto + `Inter` con números tabulares (`tabular-nums`) para registros, temporizadores y gráficas.

---

## Privacidad y filosofía

<div align="center">

|      Sin suscripciones      |         Sin anuncios          |                   Sin biometría                   |            Offline-first            |             RGPD completo             |
| :-------------------------: | :---------------------------: | :-----------------------------------------------: | :---------------------------------: | :-----------------------------------: |
| 100 % gratuito para siempre | Cero rastreadores ni paywalls | Eliminado `USE_BIOMETRIC` y todo flujo biométrico | Room + cola de sincronización local | Exportación total y borrado de cuenta |

</div>

- **`android:allowBackup="false"`** activado explícitamente para proteger los datos locales.
- **Sin claves en el repositorio**: las credenciales de Supabase y firma se leen exclusivamente en local en tiempo de compilación.
- **Progresión corporal completa**: seguimiento de peso (con aviso semanal para ejercicios con peso corporal/lastre), medidas y galería de progreso con comparador Antes/Después.

---

## Arquitectura técnica

### Stack Android nativo

| Capa                   | Tecnología                                                       |
| :--------------------- | :--------------------------------------------------------------- |
| **Lenguaje**           | `Kotlin` (Android nativo)                                        |
| **Interfaz**           | `Jetpack Compose` + `Material Design 3` + Edge-to-Edge           |
| **Estado y Flujo**     | MVVM (`ViewModel` + `StateFlow` + `collectAsStateWithLifecycle`) |
| **Persistencia Local** | `Room` (SQLite) + `Preferences DataStore` + cola _outbox_        |
| **Red y Datos**        | `Retrofit` + `OkHttp` + `Moshi` + `Coroutines / Flow`            |
| **Salud y Sistema**    | `Health Connect` + GPS + alarmas locales + App Widget            |
| **Cloud y Sync**       | `Supabase` (PostgreSQL, Auth, RLS, RPCs, Storage)                |
| **Tests**              | `JUnit` + `Robolectric` (contratos y lógica matemática)          |

### Navegación

- **3 pestañas fijas inferiores**: **Inicio** · **Entreno** · **Perfil**
- **Menú lateral (Drawer)**: **Wearables y Health Connect** · **Ajustes** · **Centro de Privacidad RGPD** · **Guía de Uso**

<details>
<summary><b>Ver contrato de datos con Supabase (RPCs y tablas)</b></summary>

<br>

| Recurso / RPC              | Función en GymLog                                                      |
| :------------------------- | :--------------------------------------------------------------------- |
| `get_exercises_with_usage` | Catálogo unificado (público + propio) con UUIDs y conteo de uso.       |
| `save_workout_with_sets`   | Guardado idempotente por `p_client_id` y `exercise_id` por serie.      |
| `get_workouts_with_sets`   | Historial completo de entrenamientos y series.                         |
| `user_routines`            | Rutinas en `jsonb` preservando claves adicionales desconocidas.        |
| `personal_records`         | Lectura de récords personales (`record_type`, `value_num`).            |
| `cardio_sessions`          | Registro de sesiones de cardio sincronizadas.                          |
| `body_measurements`        | Histórico de peso y medidas corporales.                                |
| **Almacenamiento local**   | Metas, notas por ejercicio, ciclos Bilbo, preferencias y cola offline. |

</details>

---

## Compilación y desarrollo local

### Requisitos

![JDK 21](https://img.shields.io/badge/JDK-21-10B981?style=flat-square&logo=openjdk&logoColor=white)
![SDK 36](<https://img.shields.io/badge/Android%20SDK-36%20(min%2024)-34D399?style=flat-square&logo=android&logoColor=white>)
![Gradle](https://img.shields.io/badge/Gradle-Kotlin%20DSL-059669?style=flat-square&logo=gradle&logoColor=white)

### 1. Variables locales (opcional para nube)

Añade en `android/local.properties` (o `.env.local` / `.env`, **nunca en Git**). Sin ellas, GymLog compila y funciona igualmente en modo local:

```properties
SUPABASE_URL=https://tu-proyecto.supabase.co
SUPABASE_ANON_KEY=tu_anon_key
```

La firma _release_ lee `STORE_FILE`, `STORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD` desde `android/local.properties`.

### 2. Tests y compilación

Desde `android/`:

```powershell
# Ejecutar tests unitarios y de contratos
.\gradlew.bat :app:testDebugUnitTest

# Compilar APK Debug
.\gradlew.bat :app:assembleDebug

# Compilar APK Release firmado (genera GymLog-v7.0.apk)
.\gradlew.bat :app:assembleRelease
```

---

## Changelog

### `v7.0` — Migración Nativa, Identidad Esmeralda & Mapa Muscular Mejorado

- **Android 100 % nativo**: `android/app` migrado a Kotlin + Jetpack Compose + Material 3 + Room + DataStore + Retrofit/Moshi conservando `com.franvi.gymlog`, la firma existente y el módulo `:wear`.
- **Nuevo emblema unificado**: «G» geométrica + doble disco olímpico + flecha lima en cabecera, login, splash nativo (Android 12+) e iconos launcher.
- **Nuevo inicio de sesión**: hero fotográfico en luz esmeralda, selector deslizante, objetivos 2×2, check de correo, medidor de fortaleza de contraseña y entrada local sin cuenta.
- **Mapa muscular mejorado**: siluetas frontal y trasera con fibras musculares y **grupo independiente de Antebrazos** con conteo directo y resaltado secundario automático.
- **Onboarding en 3 pasos**, barra minimizada de entreno activo, motor de progresión autoregulado (RPE/RIR, Bilbo, cuantización real), exportación CSV UTF-8 BOM, Health Connect, widget y **eliminación total de biometría**.

<details>
<summary><b>Ver versiones anteriores (v6.0.0 — v5.15.4)</b></summary>

<br>

#### `v6.0.0` — Galería de Progreso, Comparador y Sistema de Diseño Unificado (2026-11-30)

- **Galería de Progreso**: check-ins mensuales con cámara/galería, compresión cliente (1440px, JPEG 82%), múltiples fotos por pose/mes y comparador Antes/Después (lado a lado y deslizador).
- **Sistema de diseño unificado**: tokens semánticos, modo oscuro/claro persistente y accesibilidad (`prefers-reduced-motion` / `prefers-contrast`).
- **Base de datos**: migración `20261130163000_allow_multiple_progress_photos_per_month.sql`.

#### `v5.15.5` — Catálogo de ejercicios ampliado y búsqueda inteligente

- **+129 ejercicios públicos** (`200+` total) y 10 nuevos equipamientos (`Máquina Smith`, `Anillas / TRX`, `Landmine`, `Balón medicinal`, `Trineo`, `Cajón pliométrico`, `Vallas`, `Comba`, `Cuerdas`).
- **Búsqueda tolerante a tildes y erratas**: `unaccent` + `pg_trgm`, `search_text` con índice GIN y `aliases[]` en `get_exercises_with_usage`.

#### `v5.15.4` — Fiabilidad y progresión del entrenamiento

- Validación consistente de series, ejercicios de `0 kg` / peso corporal, idempotencia de sesiones, progresión adaptada al material, calentamiento progresivo y recordatorios programados.

</details>

---

## Contribuir y licencia

1. **Fork** → rama `feat/descripcion-corta` o `fix/descripcion-corta`
2. **Commits convencionales** (`feat:`, `fix:`, `docs:`, `refactor:`, `test:`)
3. Verifica que `testDebugUnitTest` y `assembleDebug` pasen en verde
4. Abre un **PR a `main`** con capturas si introduces cambios visuales

Distribuido bajo licencia **[MIT](./LICENSE)**.

---

<div align="center">

## Autoría

<img src="https://github-readme-stats.vercel.app/api?username=Haplee&show_icons=true&hide_border=true&bg_color=0D1012&icon_color=10B981&text_color=F5F7F8&title_color=34D399" alt="GitHub Stats" />

<br>

<img src="https://github-readme-streak-stats.herokuapp.com/?user=Haplee&hide_border=true&background=0D1012&ring=10B981&fire=A3E635&currStreakNum=F5F7F8&currStreakLabel=34D399&sideNums=F5F7F8&sideLabels=94A3B8&dates=94A3B8" alt="GitHub Streak" />

<br><br>

<a href="https://github.com/Haplee"><img src="https://img.shields.io/badge/GitHub-0D1012?style=for-the-badge&logo=github&logoColor=34D399" alt="GitHub" /></a>
<a href="https://x.com/FranVidalMateo"><img src="https://img.shields.io/badge/X-0D1012?style=for-the-badge&logo=x&logoColor=34D399" alt="X" /></a>
<a href="https://www.instagram.com/franvidalmateo"><img src="https://img.shields.io/badge/Instagram-0D1012?style=for-the-badge&logo=instagram&logoColor=34D399" alt="Instagram" /></a>

<br><br>

<b>GymLog v7.0</b> — Hecho por <a href="https://github.com/Haplee"><b>Francisco Vidal Mateo</b></a>

</div>

<div align="center">
  <img src="https://capsule-render.vercel.app/api?type=waving&color=10b981&height=100&section=footer" alt="GymLog Footer" />
</div>
