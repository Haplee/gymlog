/**
 * Genera los recursos Android del icono de la app, uno por color de acento.
 *
 * La fuente única de verdad es src/shared/constants/accents.ts: aquí solo se
 * leen los pares (id, primary, fg) del tema oscuro, que es el que da el icono
 * vivo. Si añades un acento allí, ejecuta este script y quedan generados el
 * color, el foreground, el adaptive-icon y el fallback para API 24-25.
 *
 *   node scripts/generate-icon-variants.mjs
 *
 * El fragmento de <activity-alias> que hay que pegar en AndroidManifest.xml se
 * imprime por consola: el manifest NO se toca automáticamente para no pisar
 * cambios hechos a mano.
 */
import { readFileSync, writeFileSync, mkdirSync, rmSync, existsSync, readdirSync } from 'node:fs';
import { join } from 'node:path';

const ROOT = new URL('..', import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1');
const RES = join(ROOT, 'android/app/src/main/res');

// Extrae los bloques `{ id: 'x', dark: { primary: '#..', ..., fg: '#..' } }`.
const src = readFileSync(join(ROOT, 'src/shared/constants/accents.ts'), 'utf8');
const re =
  /id:\s*'([a-z]+)',\s*dark:\s*\{\s*primary:\s*'(#[0-9a-f]{6})',\s*dim:\s*'#[0-9a-f]{6}',\s*fg:\s*'(#[0-9a-f]{6})'/gi;
const variants = [...src.matchAll(re)].map(([, id, primary, fg]) => ({ id, primary, fg }));

if (variants.length === 0) {
  console.error('No se ha podido leer ningún acento de accents.ts — ¿cambió el formato?');
  process.exit(1);
}

/**
 * Trazos del logo en viewport de 48.
 *
 * Son los puntos de `public/logo/gymlog-mark.svg` (lienzo de 1024) llevados a
 * 48 con las coordenadas ya calculadas: sin `group`, porque el orden de sus
 * transformaciones no es el mismo en todos los renderizadores.
 *
 * La variante de acento cambia el **fondo**, no la marca: el logo lleva sus
 * colores fijos (esmeralda y lima) en cualquier acento.
 */
const MARK_K = 40 / 600; // la marca cabe en ~40 de las 48 unidades
const to48 = ([x, y]) => `${(24 + (x - 512) * MARK_K).toFixed(2)},${(24 + (y - 512) * MARK_K).toFixed(2)}`;
const poly = (pts) => `M ${pts.map(to48).join(' L ')} Z`;

const paths = () => `    <path
        android:fillColor="#10B981"
        android:pathData="${poly([
          [512, 212], [661.8, 298.5], [661.8, 425.5], [512, 339], [362.2, 425.5],
          [362.2, 598.5], [512, 685], [637.8, 612.4], [637.8, 739.4], [512, 812],
          [252.2, 662], [252.2, 362],
        ])}" />
    <path
        android:fillColor="#A3E635"
        android:pathData="${poly([
          [512, 488.5], [771.8, 488.5], [771.8, 662], [661.8, 725.5], [661.8, 598.5],
          [512, 598.5],
        ])}" />`;

const foreground = (fg) => `<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="48"
    android:viewportHeight="48">
${paths()}
</vector>
`;

const adaptive = (id) => `<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_bg_${id}"/>
    <foreground>
        <inset android:drawable="@drawable/ic_fg_${id}" android:inset="12%" />
    </foreground>
    <monochrome>
        <inset android:drawable="@drawable/ic_launcher_monochrome" android:inset="12%" />
    </monochrome>
</adaptive-icon>
`;

/**
 * Fallback para API 24-25, que no entienden <adaptive-icon>: el mismo logo pero
 * con el fondo pintado dentro del propio vector, sin máscara del sistema.
 */
const legacy = (primary, fg) => `<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="48"
    android:viewportHeight="48">
    <path android:fillColor="${primary}" android:pathData="M0,0h48v48h-48z" />
${paths()}
</vector>
`;

// Los generados viven en carpetas propias: se pueden borrar enteras sin miedo
// a llevarse por delante el icono por defecto ni ningún recurso escrito a mano.
const dirs = {
  fg: join(RES, 'drawable'),
  legacy: join(RES, 'drawable'),
  adaptive: join(RES, 'drawable-anydpi-v26'),
};
mkdirSync(dirs.adaptive, { recursive: true });

// Limpia los generados de una pasada anterior (por si se quita un acento).
for (const dir of [dirs.fg, dirs.adaptive]) {
  if (!existsSync(dir)) continue;
  for (const f of readdirSafe(dir)) {
    if (/^(ic_fg_|ic_launcher_variant_)/.test(f)) rmSync(join(dir, f));
  }
}

const colors = [];
for (const { id, primary, fg } of variants) {
  colors.push(`    <color name="ic_bg_${id}">${primary}</color>`);
  writeFileSync(join(dirs.fg, `ic_fg_${id}.xml`), foreground(fg));
  writeFileSync(join(dirs.legacy, `ic_launcher_variant_${id}.xml`), legacy(primary, fg));
  writeFileSync(join(dirs.adaptive, `ic_launcher_variant_${id}.xml`), adaptive(id));
}

writeFileSync(
  join(RES, 'values/ic_launcher_variants.xml'),
  `<?xml version="1.0" encoding="utf-8"?>
<!-- GENERADO por scripts/generate-icon-variants.mjs — no editar a mano. -->
<resources>
${colors.join('\n')}
</resources>
`,
);

// IconAlias_volt (acento por defecto) arranca habilitado: es el launcher real,
// porque MainActivity no lleva intent-filter LAUNCHER. El resto, deshabilitados.
const aliases = variants
  .map(
    ({ id }) => `        <activity-alias
            android:name=".IconAlias_${id}"
            android:targetActivity=".MainActivity"
            android:icon="@drawable/ic_launcher_variant_${id}"
            android:roundIcon="@drawable/ic_launcher_variant_${id}"
            android:label="@string/app_name"
            android:enabled="${id === 'volt' ? 'true' : 'false'}"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity-alias>`,
  )
  .join('\n');

writeFileSync(join(ROOT, 'android/manifest-aliases.generated.xml'), `${aliases}\n`);

console.log(`Generados ${variants.length} iconos: ${variants.map((v) => v.id).join(', ')}`);
console.log('Alias para AndroidManifest.xml en android/manifest-aliases.generated.xml');

function readdirSafe(dir) {
  try {
    return readdirSync(dir);
  } catch {
    return [];
  }
}
