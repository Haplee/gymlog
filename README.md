<div align="center">

<!-- Banner local desde el repo -->
<img src="./docs/assets/banner.svg" alt="GymLog Banner" width="100%" />

### **Cada serie, más fuerte.**
Progresión real · Fatiga muscular · PRs exactos · Offline-first con Room + Sync en Supabase

> **Registro de entrenamientos de fuerza diseñado para levantar pesas, no para luchar contra la app.**

<p align="center"><a href="https://github.com/Haplee/gymlog/releases"><img src="https://img.shields.io/badge/v7.0.0-A3E635?style=flat-square&label=RELEASE&labelColor=0D1012" alt="Version" /></a> <a href="https://developer.android.com/compose"><img src="https://img.shields.io/badge/KOTLIN%20%2B%20COMPOSE-10B981?style=flat-square&logo=android&logoColor=34D399&labelColor=0D1012" alt="Android" /></a> <a href="https://m3.material.io/"><img src="https://img.shields.io/badge/MATERIAL%203-34D399?style=flat-square&logo=materialdesign&logoColor=34D399&labelColor=0D1012" alt="Material 3" /></a> <a href="https://supabase.com/"><img src="https://img.shields.io/badge/SUPABASE-3ECF8E?style=flat-square&logo=supabase&logoColor=3ECF8E&labelColor=0D1012" alt="Supabase" /></a> <a href="#-privacidad-y-filosofía"><img src="https://img.shields.io/badge/100%25%20GRATIS-10B981?style=flat-square&labelColor=0D1012" alt="Free" /></a> <a href="./LICENSE"><img src="https://img.shields.io/badge/MIT-94A3B8?style=flat-square&label=LICENCIA&labelColor=0D1012" alt="License" /></a></p>

**[Novedades v7.0.0](#-novedades-destacadas-de-v700)** · **[Identidad visual](#-identidad-visual)** · **[Privacidad](#-privacidad-y-filosofía)** · **[Arquitectura](#%EF%B8%8F-arquitectura-técnica)** · **[Compilación](#-compilación-y-desarrollo-local)** · **[Changelog](#-changelog)** · **[Autoría](#-autoría)**

</div>

---

## ⚡ De un vistazo: `v6.3.13` → `v7.0.0`

| Área | Antes (`v6.3.13`) | Ahora (`v7.0.0`) |
| :--- | :--- | :--- |
| **Motor Android** | Capacitor / WebView | **100% Nativo (Kotlin + Jetpack Compose)** |
| **Persistencia** | Web storage / online | **Room local + Outbox offline** (deduplicación por `client_id`) |
| **Alarma de descanso** | Notificación básica | **`AlarmManager` + Pantalla verde FSI** (toque para volver al entreno) |
| **Permisos** | Manuales en Ajustes | **Flujo contextual único** (`POST_NOTIFICATIONS` + FSI) |
| **UX de Entreno** | Chips pequeños con sombra | **Chips RPE planos `16sp` a ancho completo** + Toggle en verde primario |
| **Wear OS** | — | **Complications, Tiles y Watchface** del cronómetro |

---

## 🚀 Novedades destacadas de v7.0.0

<table>
<tr>
<td width="50%" valign="top">

### 🎨 Identidad & Arranque Nativo
- **Emblema «G» + doble disco olímpico** y flecha ascendente en verde lima, unificado en cabecera, login, splash nativo (**Android 12+**) e iconos adaptativos/redondos.
- **Inicio de sesión renovado**: hero fotográfico en luz esmeralda, selector animado (*Entrar* / *Crear cuenta*), objetivos 2×2, check de correo y **medidor de fortaleza de contraseña**.
- **Onboarding en 3 pasos**: frecuencia semanal (`1–7` días), inventario de equipo y generación automática de rutinas.

</td>
<td width="50%" valign="top">

### 🧍 Mapa Muscular Anatómico
- **Vistas frontal y trasera** de alta precisión con relieves musculares y líneas de fibra adaptadas a modo **Oscuro / Claro**.
- **Grupo independiente: Antebrazos** (`Antebrazos` / `Forearms`), con chip interactivo propio y conteo directo para agarre y muñeca.
- **Resaltado en directo**: ilumina músculos primarios y secundarios durante tu sesión.

</td>
</tr>
<tr>
<td width="50%" valign="top">

### 💪 Motor de Fuerza & UX de Entreno
- **Autoregulación inteligente y Método Bilbo**: sugiere cargas según fatiga intra-sesión, semanal y cardio reciente, con protección (`RPE ≥ 9.5`) y descarga automática (`−12.5 %`).
- **Chips RPE y toggle rediseñados**: chips planos a `16sp` ocupando todo el ancho (`Row` + `weight(1f)`) sin sombras doradas; toggle **`REPS`/`TIEMPO`** en **verde primario**.
- **PRs exactos por banda de reps** con confeti animado (respeta reducción de movimiento), series (`W`, dropset, AMRAP, rest-pause) y series por tiempo.

</td>
<td width="50%" valign="top">

### ⏰ Alarma Nativa, Salud & Wear OS
- **Alarma (`RestAlarmActivity`)**: `AlarmManager` + pantalla verde esmeralda (al tocarla vuelve directo al entreno; cierre automático a los 15 s) y `balMode()` para **Android 16/17**.
- **Permisos en runtime**: diálogo único por instalación para `POST_NOTIFICATIONS` y guía directa a `USE_FULL_SCREEN_INTENT` en Android 14+.
- **Wear OS, GPS y Analítica**: complications, tiles y watchface, cardio GPS, **Health Connect**, ACWR, heatmap, **CSV/Excel (UTF-8 BOM)**, ES/EN y `kg/lb`.

</td>
</tr>
</table>

---

## 🎨 Identidad visual

La versión **7.0.0** consolida un lenguaje visual técnico, oscuro y de alto contraste, acompañado de **25 paletas de acento** y soporte completo para tema **Oscuro**, **Claro** y **Sistema**:

<p align="center"><img src="https://img.shields.io/badge/CARB%C3%93N-%230D1012-0D1012?style=flat-square" alt="Carbón" /> <img src="https://img.shields.io/badge/SUPERFICIE-%2314191D-14191D?style=flat-square" alt="Superficie" /> <img src="https://img.shields.io/badge/ESMERALDA-%2310B981-10B981?style=flat-square" alt="Esmeralda" /> <img src="https://img.shields.io/badge/MENTA-%2334D399-34D399?style=flat-square" alt="Menta" /> <img src="https://img.shields.io/badge/LIMA%20PR-%23A3E635-A3E635?style=flat-square&labelColor=0D1012" alt="Lima PR" /></p>

> **Tipografía**: `Space Grotesk` para titulares y cifras de impacto + `Inter` con números tabulares (`tabular-nums`) para registros, temporizadores y gráficas.

---

## 🔒 Privacidad y filosofía

| Sin suscripciones | Sin anuncios | Sin biometría | Offline-first | RGPD completo |
| :---: | :---: | :---: | :---: | :---: |
| 100 % gratuito para siempre | Cero rastreadores ni paywalls | Eliminado `USE_BIOMETRIC` y todo flujo biométrico | Room + cola de sincronización local | Exportación total y borrado de cuenta |

- **`android:allowBackup="false"`** activado explícitamente para proteger los datos locales.
- **Sin claves en el repositorio**: las credenciales de Supabase y firma se leen exclusivamente en local en tiempo de compilación.
- **Progresión corporal completa**: seguimiento de peso, medidas y galería de progreso con comparador Antes/Después.

---

## 🛠️ Arquitectura técnica

| Capa | Tecnología |
| :--- | :--- |
| **Lenguaje** | `Kotlin` (Android nativo) |
| **Interfaz** | `Jetpack Compose` + `Material Design 3` + Edge-to-Edge |
| **Estado y Flujo** | MVVM (`ViewModel` + `StateFlow` + `collectAsStateWithLifecycle`) |
| **Persistencia Local** | `Room` (SQLite) + `Preferences DataStore` + cola *outbox* |
| **Red y Datos** | `Retrofit` + `OkHttp` + `Moshi` + `Coroutines / Flow` |
| **Salud y Sistema** | `Health Connect` + GPS + `AlarmManager` (FSI) + Wear OS + App Widget |
| **Cloud y Sync** | `Supabase` (PostgreSQL, Auth, RLS, RPCs, Storage) |
| **Tests** | `1891` TS + `63` Kotlin/Robolectric (`JUnit` + Compose UI Tests) |

- **3 pestañas fijas inferiores**: **Inicio** · **Entreno** · **Perfil**
- **Menú lateral (Drawer)**: **Wearables y Health Connect** · **Ajustes** · **Centro de Privacidad RGPD** · **Guía de Uso**

<details>
<summary><b>Ver contrato de datos con Supabase (RPCs y tablas)</b></summary>
<br>

| Recurso / RPC | Función en GymLog |
| :--- | :--- |
| `get_exercises_with_usage` | Catálogo unificado (público + propio) con UUIDs y conteo de uso. |
| `save_workout_with_sets` | Guardado idempotente por `p_client_id`, `exercise_id` por serie y `p_name` para títulos reales. |
| `get_workouts_with_sets` | Historial completo con `workout_name`, `client_id`, `duration_minutes`, `total_volume`, `status`, `workout_type` y `workout_date`. |
| `user_routines` | Rutinas en `jsonb` preservando claves adicionales desconocidas. |
| `personal_records` | Lectura de récords personales (`record_type`, `value_num`). |
| `cardio_sessions` | Registro de sesiones de cardio sincronizadas. |
| `body_measurements` | Histórico de peso y medidas corporales. |
| **Almacenamiento local** | Metas, notas por ejercicio, ciclos Bilbo, preferencias y cola offline. |

</details>

---

## 💻 Compilación y desarrollo local

<p align="left"><img src="https://img.shields.io/badge/JDK-21-10B981?style=flat-square&logo=openjdk&logoColor=white" alt="JDK 21" /> <img src="https://img.shields.io/badge/Android%20SDK-36%20(min%2024)-34D399?style=flat-square&logo=android&logoColor=white" alt="SDK 36" /> <img src="https://img.shields.io/badge/Gradle-Kotlin%20DSL-059669?style=flat-square&logo=gradle&logoColor=white" alt="Gradle" /></p>

### 1. Variables locales (opcional para nube)
Añade en `android/local.properties` (o `.env.local` / `.env`, **nunca en Git**). Sin ellas, GymLog compila y funciona en modo local:

```properties
SUPABASE_URL=[https://tu-proyecto.supabase.co](https://tu-proyecto.supabase.co)
SUPABASE_ANON_KEY=tu_anon_key
