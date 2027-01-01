#!/usr/bin/env node
/**
 * Genera los vectores del icono adaptativo de Android a partir del logo.
 *
 * Fuente: `public/logo/gymlog-mark.svg` (el símbolo, sin fondo). De ahí salen
 * el foreground a color, la capa monocroma para los iconos temáticos de Android
 * 13+ y el fondo gris carbón plano.
 *
 *   node scripts/generate-android-icon.mjs
 *
 * Se escriben vectores y no PNG a propósito: el launcher escala el icono a
 * cualquier tamaño y a las máscaras de cada fabricante sin perder borde, que es
 * justo donde el PNG se veía mal.
 */
import { readFileSync, writeFileSync } from 'node:fs';
import { resolve, dirname } from 'path';
import { fileURLToPath } from 'url';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const RES = resolve(root, 'android/app/src/main/res');

const svg = readFileSync(resolve(root, 'public/logo/gymlog-mark.svg'), 'utf8');

/** `<path fill="#XXXXXX" d="..." />` del símbolo, en el orden del archivo. */
const shapes = [...svg.matchAll(/<path\s+fill="(#[0-9a-fA-F]{6})"\s+d="([^"]+)"\s*\/>/g)].map(
  ([, fill, d]) => ({ fill, d }),
);
if (shapes.length === 0) {
  console.error('No se han encontrado paths en public/logo/gymlog-mark.svg — ¿cambió el formato?');
  process.exit(1);
}

/**
 * Trocea el trazado en comandos absolutos. Este logo solo usa M/L/H/V/Z;
 * cualquier otro comando es un fallo visible, no una conversión silenciosa.
 */
function parsePath(d) {
  const ops = [];
  const re = /([MLHVZmlhvz])\s*([^MLHVZmlhvz]*)/g;
  let match;
  while ((match = re.exec(d)) !== null) {
    const cmd = match[1];
    const nums = (match[2].match(/-?\d+(?:\.\d+)?/g) ?? []).map(Number);
    // Solo mayúsculas: una comando relativo cambiaría el punto de referencia y
    // este script no lo modela.
    if (cmd !== cmd.toUpperCase()) {
      throw new Error(`Comando no soportado en el logo: «${cmd}»`);
    }
    ops.push({ cmd: cmd.toUpperCase(), nums });
  }
  return ops;
}

/** Caja del trazado, recorriéndolo como lo haría el renderer. */
function boundsOf(ops) {
  let x = 0;
  let y = 0;
  let minX = Infinity;
  let minY = Infinity;
  let maxX = -Infinity;
  let maxY = -Infinity;
  const touch = (px, py) => {
    minX = Math.min(minX, px);
    minY = Math.min(minY, py);
    maxX = Math.max(maxX, px);
    maxY = Math.max(maxY, py);
  };
  for (const { cmd, nums } of ops) {
    if (cmd === 'Z') continue;
    if (cmd === 'H') {
      for (const v of nums) {
        x = v;
        touch(x, y);
      }
    } else if (cmd === 'V') {
      for (const v of nums) {
        y = v;
        touch(x, y);
      }
    } else {
      for (let i = 0; i + 1 < nums.length; i += 2) {
        x = nums[i];
        y = nums[i + 1];
        touch(x, y);
      }
    }
  }
  return { minX, minY, maxX, maxY };
}

const parsed = shapes.map((s) => ({ ...s, ops: parsePath(s.d) }));
const boxes = parsed.map((s) => boundsOf(s.ops));
const bbox = {
  minX: Math.min(...boxes.map((b) => b.minX)),
  minY: Math.min(...boxes.map((b) => b.minY)),
  maxX: Math.max(...boxes.map((b) => b.maxX)),
  maxY: Math.max(...boxes.map((b) => b.maxY)),
};

const VIEWPORT = 108;
/** La marca cabe dentro de la zona segura del icono adaptativo (66/108). */
const SAFE = 62;
const k = SAFE / Math.max(bbox.maxX - bbox.minX, bbox.maxY - bbox.minY);
const tx = VIEWPORT / 2 - ((bbox.minX + bbox.maxX) / 2) * k;
const ty = VIEWPORT / 2 - ((bbox.minY + bbox.maxY) / 2) * k;

const n = (v) => Number(v.toFixed(2));
const mapX = (v) => n(tx + v * k);
const mapY = (v) => n(ty + v * k);

/**
 * Reescribe el trazado en el viewport de 108 usando solo M/L/Z absolutos.
 *
 * H y V se expanden a L: Android los acepta, pero mezclarlos con coordenadas ya
 * transformadas es donde se cuela un «V 69,45» inválido.
 */
const toAndroidPath = (ops) => {
  let x = 0;
  let y = 0;
  const points = [];
  for (const { cmd, nums } of ops) {
    if (cmd === 'Z') continue;
    if (cmd === 'H') {
      for (const v of nums) {
        x = v;
        points.push([x, y]);
      }
    } else if (cmd === 'V') {
      for (const v of nums) {
        y = v;
        points.push([x, y]);
      }
    } else {
      for (let i = 0; i + 1 < nums.length; i += 2) {
        x = nums[i];
        y = nums[i + 1];
        points.push([x, y]);
      }
    }
  }
  if (points.length === 0) return '';
  const coords = points.map(([px, py]) => `${mapX(px)},${mapY(py)}`).join(' L ');
  return `M ${coords} Z`;
};

const pathsXml = (fillOf) =>
  parsed
    .map(
      (s) => `    <path
        android:fillColor="${fillOf(s.fill)}"
        android:pathData="${toAndroidPath(s.ops)}" />`,
    )
    .join('\n');

const vector = (body) => `<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
${body}
</vector>
`;

writeFileSync(
  resolve(RES, 'drawable/ic_launcher_foreground.xml'),
  vector(pathsXml((fill) => fill.toUpperCase())),
);
writeFileSync(
  resolve(RES, 'drawable/ic_launcher_monochrome.xml'),
  vector(pathsXml(() => '#FFFFFFFF')),
);

/** Fondo carbón plano: el logo trae su propio gris, sin degradado. */
writeFileSync(
  resolve(RES, 'drawable/ic_launcher_background.xml'),
  vector(
    '    <path\n        android:fillColor="#FF23272B"\n        android:pathData="M 0,0 L 108,0 L 108,108 L 0,108 Z" />',
  ),
);

console.log(
  `  ✓ drawable/ic_launcher_foreground.xml   (${parsed.length} paths, escala ${k.toFixed(4)})`,
);
console.log('  ✓ drawable/ic_launcher_monochrome.xml   (silueta blanca para iconos temáticos)');
console.log('  ✓ drawable/ic_launcher_background.xml   (#23272B)');
console.log('✅ Vectores de Android regenerados desde public/logo/gymlog-mark.svg.');
