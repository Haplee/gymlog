#!/usr/bin/env node
/**
 * Regenera todos los PNG/WebP del logo a partir de la fuente vectorial.
 *
 * Fuente única de la geometría: `public/logo/gymlog-logo.svg` (logo completo con
 * fondo gris carbón) y `public/logo/gymlog-mark.svg` (solo el símbolo, para
 * donde el fondo lo pone el contenedor). Aquí no hay geometría escrita a mano:
 * si cambia el logo, se cambia el SVG y se vuelve a ejecutar este script.
 *
 *   node scripts/generate-logo-assets.mjs   → web, iOS y fuente de Android
 *   npm run icons                           → vectores y mipmaps de Android
 *
 * Los iconos maskable (Android, iOS, PWA) van **a sangre**, sin esquinas
 * transparentes: el sistema les aplica su propia máscara y un fondo recortado
 * se leería como esquinas negras.
 */
import sharp from 'sharp';
import { readFileSync } from 'node:fs';
import { resolve, dirname } from 'path';
import { fileURLToPath } from 'url';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');

const logoSvg = readFileSync(resolve(root, 'public/logo/gymlog-logo.svg'));
const markSvg = readFileSync(resolve(root, 'public/logo/gymlog-mark.svg'));

/** Rasteriza la fuente a `size`, achata sobre `bg` si no debe llevar alfa. */
const raster = async (source, size, { alpha = false, bg = '#23272B' } = {}) => {
  let img = sharp(source, { density: 300 }).resize(size, size);
  if (!alpha) img = img.flatten({ background: bg });
  return img;
};

// `alpha: true` solo donde el contenedor pone el fondo (favicon con esquinas).
const pngTargets = [
  { file: 'public/favicon.png', size: 32, source: logoSvg, alpha: true },
  { file: 'public/gimnasia.png', size: 512, source: logoSvg },
  { file: 'public/apple-touch-icon.png', size: 180, source: logoSvg },
  { file: 'public/icon-192x192.png', size: 192, source: logoSvg },
  { file: 'public/icon-512x512.png', size: 512, source: logoSvg },
  { file: 'public/pwa-192x192.png', size: 192, source: logoSvg },
  { file: 'public/pwa-512x512.png', size: 512, source: logoSvg },
  // Fuente de `npm run icons`: de aquí salen los mipmaps de Android.
  { file: 'public/icons/icon-512x512.png', size: 512, source: logoSvg },
  // iOS exige el AppIcon de 1024 sin canal alfa.
  { file: 'ios-custom/AppIcon-1024.png', size: 1024, source: logoSvg },
  {
    file: 'ios/App/App/Assets.xcassets/AppIcon.appiconset/AppIcon-512@2x.png',
    size: 1024,
    source: logoSvg,
  },
];

// El manifest PWA y el `apple-touch-icon` de index.html apuntan a WebP: sin
// estos ficheros la app instalada se queda sin icono.
const webpTargets = [
  { file: 'public/icon-192x192.webp', size: 192 },
  { file: 'public/icon-512x512.webp', size: 512 },
  { file: 'public/pwa-192x192.webp', size: 192 },
  { file: 'public/pwa-512x512.webp', size: 512 },
  { file: 'public/apple-touch-icon.webp', size: 180 },
  { file: 'public/gimnasia.webp', size: 512 },
];

for (const { file, size, source, alpha = false } of pngTargets) {
  await (await raster(source, size, { alpha })).png({ compressionLevel: 9 }).toFile(resolve(root, file));
  const meta = await sharp(resolve(root, file)).metadata();
  console.log(`  ✓ ${file.padEnd(58)} ${meta.width}x${meta.height}  alpha=${meta.hasAlpha}`);
}

for (const { file, size } of webpTargets) {
  await (await raster(logoSvg, size)).webp({ quality: 92 }).toFile(resolve(root, file));
  const meta = await sharp(resolve(root, file)).metadata();
  console.log(`  ✓ ${file.padEnd(58)} ${meta.width}x${meta.height}  webp`);
}

// El símbolo suelto, por si algún contenedor necesita el mark sin fondo en PNG.
await sharp(markSvg, { density: 300 })
  .resize(512, 512)
  .png({ compressionLevel: 9 })
  .toFile(resolve(root, 'public/logo/gymlog-mark-512.png'));
console.log('  ✓ public/logo/gymlog-mark-512.png'.padEnd(60) + ' 512x512  alpha=true');

// OG image 1200x630 para previsualizaciones de enlaces: fondo gris carbón +
// mark hexagonal + wordmark «GymLog». Se regenera con el logo nuevo (issue
// #126). Si el sistema no tiene fuente para el texto, cae a mark centrado.
try {
  const markBuf = await sharp(markSvg, { density: 300 }).resize(380, 380).png().toBuffer();
  let textBuf = null;
  try {
    textBuf = await sharp({ create: { width: 8, height: 8, channels: 4, background: '#23272B' } })
      .text({
        text: 'GymLog',
        font: 'DejaVu Sans',
        fontSize: 150,
        fontAttributes: [{ start_offset: 0, end_offset: 6, font_weight: 700 }],
        rgba: { r: 241, g: 245, b: 249, alpha: 1 },
      })
      .trim()
      .png()
      .toBuffer();
  } catch {
    textBuf = null;
  }
  const composites = textBuf
    ? [
        { input: markBuf, left: 110, top: 125 },
        { input: textBuf, left: 545, top: 245 },
      ]
    : [{ input: markBuf, left: 410, top: 125 }];
  await sharp({ create: { width: 1200, height: 630, channels: 4, background: '#23272B' } })
    .composite(composites)
    .png({ compressionLevel: 9 })
    .toFile(resolve(root, 'public/og-image.png'));
  console.log('  ✓ public/og-image.png'.padEnd(60) + ' 1200x630  og');
} catch (err) {
  console.warn('  ⚠ og-image no regenerada:', err.message);
}

console.log('✅ Assets del logo regenerados desde public/logo/.');
