# 📊 GymLog - Diagramas Completos: Sección Privacidad y Datos

Generados automáticamente desde el análisis del código fuente. Cada diagrama cubre un aspecto técnico específico.

---

## 📁 Índice de Diagramas

| #   | Archivo                                   | Descripción                                                           |
| --- | ----------------------------------------- | --------------------------------------------------------------------- |
| 01  | `01-arquitectura-general.svg`             | Arquitectura general: UI, Backend, Local, Wearables                   |
| 02  | `02-modelo-datos-categorias.svg`          | Modelo ER: Usuario, 9 categorías, 20 tablas, orden export             |
| 03  | `03-flujo-exportacion-json.svg`           | Secuencia: Export JSON completo (20 tablas + redacción tokens)        |
| 04  | `04-flujo-eliminacion-cuenta.svg`         | Secuencia: Eliminación cuenta completa (Edge Function + service_role) |
| 05  | `05-consentimiento-salud-rgpd.svg`        | Estado: Consentimiento salud RGPD Art.9 (localStorage, versionado)    |
| 06  | `06-cola-offline-workout-outbox.svg`      | Flujo: Cola offline IndexedDB + sync automático (triggers)            |
| 07  | `07-mapa-pantallas-rutas.svg`             | Mapa: Rutas, modales, descargas, iframes legales                      |
| 08  | `08-secuencia-borrar-categoria.svg`       | Secuencia: Borrar categoría individual (RLS, confirmDialog)           |
| 09  | `09-vista-unificada-usuario-bd-local.svg` | Vista unificada: Usuario ↔ BD ↔ Local ↔ Sync                          |

---

## 🎨 Paleta de Colores (Consistente en todos)

| Color                | Hex       | Uso                                          |
| -------------------- | --------- | -------------------------------------------- |
| **Electric Blue**    | `#1d74e9` | UI principal, navegación, acciones primarias |
| **Ebony Black**      | `#121212` | Backend, BD, servidor                        |
| **Sunflower Yellow** | `#ffb900` | Almacenamiento local, modales, advertencias  |
| **Bright Lime**      | `#bcf295` | Wearables, sync, descargas, éxito            |
| **White Smoke**      | `#f5f5f5` | Fondos claros, documentos legales            |

---

## 🔧 Generación

```bash
# Instalar mermaid-cli (una vez)
npm install -g @mermaid-js/mermaid-cli

# Convertir todos a SVG
cd ~/Desktop/GymLog-Privacy-Diagrams
for f in *.mmd; do mmdc -i "$f" -o "${f%.mmd}.svg" -b transparent; done
```

---

## 📋 Qué cubre cada diagrama

### 01 - Arquitectura General

- 4 capas: UI, Backend (Supabase), Local (IndexedDB/localStorage/Zustand), Wearables
- Flujos de datos entre capas
- Edge Function para eliminación de cuenta

### 02 - Modelo de Datos

- Entidad Usuario central con 17 relaciones 1:N
- 9 categorías de privacidad (`DATA_CATEGORY_TABLES`)
- 20 tablas en orden de exportación (`EXPORT_TABLE_ORDER`)
- Tablas opcionales (`lift_analyses`)

### 03 - Exportación JSON

- 6 pasos: UI → fetchAccountSnapshot → 20 queries paralelas → buildAccountExport → redacción push_tokens → descarga
- Esquema fijo: `schema`, `version`, `exportedAt`, `user`, `counts`, `errors`, `notes`, `data`

### 04 - Eliminación Cuenta

- 7 pasos: Modal email → Edge Function → Verifica JWT → Supabase Auth delete → Cascade BD → Limpia localStorage → Redirect login
- `service_role` necesario para borrar `auth.users`

### 05 - Consentimiento Salud RGPD Art.9

- 4 estados: Sin consentimiento → Modal → Aceptado → Revocado
- Guarda en `localStorage`: `gymlog-health-consent-v1:{userId}`
- Versionado: `HEALTH_CONSENT_VERSION = 1`
- Revocar ≠ Borrar datos BD (acción separada)

### 06 - Cola Offline

- workoutStore → workoutOutbox (IndexedDB + Zustand)
- 4 triggers: arranque, 'online', visibilitychange, intervalo 5min
- RPC `save_workout_with_sets` → `workout_events` log incremental
- Invalidación React Query tras sync

### 07 - Mapa de Pantallas

- `/settings` → PrivacySection → 4 NavRows
- `/settings/privacy` → PrivacyCenterPage → 6 modales ConfirmDialog
- 2 descargas (JSON/CSV), 3 iframes legales
- Sync manual + cola offline visible

### 08 - Borrar Categoría

- 8 pasos: Click → ConfirmDialog → Checkbox + Confirm → deleteDataCategory → 2 DELETEs RLS → Resultado → Refresh → Toast
- Ejemplo real: workouts → personal_records (12) + workouts (36)

### 09 - Vista Unificada

- 3 columnas: Usuario (8 secciones) ↔ BD (18 tablas agrupadas) ↔ Local (5 stores)
- Flechas de acciones: fetch, delete, export, clear, revoke, sync
- Motor sync bidireccional

---

## 📄 Documentos Legales Referenciados

- `public/privacy-policy.html` → `/legal/privacy`
- `public/terms.html` → `/legal/terms`
- `public/third-party-notices.txt` → `/legal/notices`

---

## ✅ Cumplimiento RGPD Verificado

| Derecho                        | Implementado                 | Diagrama |
| ------------------------------ | ---------------------------- | -------- |
| Acceso (Art.15)                | ✅ Export JSON/CSV           | 03       |
| Rectificación (Art.16)         | ⚠️ Parcial (editable en app) | -        |
| Supresión (Art.17)             | ✅ Por categoría + Total     | 04, 08   |
| Limitación (Art.18)            | ✅ Revocar consentimiento    | 05       |
| Portabilidad (Art.20)          | ✅ JSON estructurado         | 03       |
| Oposición (Art.21)             | ✅ Revocar + Notificaciones  | 05       |
| Consentimiento explícito Art.9 | ✅ Modal versionado          | 05       |
| Privacy by Design (Art.25)     | ✅ RLS + Offline-first       | 01, 06   |

---

_Generado: 2026-12-22 | GymLog v6.3.13 | Análisis estático código fuente_
