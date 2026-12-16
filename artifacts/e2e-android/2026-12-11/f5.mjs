import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];

const vis = () => page.evaluate(() => {
  const pick = (name) => {
    const b = Array.from(document.querySelectorAll('button')).find((x) => (x.textContent ?? '').trim() === name);
    if (!b) return { exists: false };
    const r = b.getBoundingClientRect();
    return {
      exists: true,
      top: Math.round(r.top),
      bottom: Math.round(r.bottom),
      inViewport: r.top >= 0 && r.bottom <= window.innerHeight,
      coveredCenter: (() => {
        const el = document.elementFromPoint(r.left + r.width / 2, Math.min(r.top + r.height / 2, window.innerHeight - 2));
        return el ? (el === b || b.contains(el) ? 'self' : el.tagName + '.' + String(el.className).slice(0, 40)) : 'none';
      })(),
    };
  };
  return { scrollY: window.scrollY, guardar: pick('Guardar'), cancelar: pick('Cancelar') };
});

await page.evaluate(() => document.querySelectorAll('h1')[0]?.scrollIntoView({ block: 'start' }));
await page.waitForTimeout(500);
console.log('TOP=' + JSON.stringify(await vis(), null, 1));
await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F5_top.png' });

await page.locator('#input-number-kg-2').scrollIntoViewIfNeeded();
await page.waitForTimeout(500);
console.log('MID=' + JSON.stringify(await vis(), null, 1));
await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F5_mid.png' });

await page.getByRole('button', { name: 'Guardar' }).scrollIntoViewIfNeeded();
await page.waitForTimeout(500);
console.log('BOTTOM=' + JSON.stringify(await vis(), null, 1));
await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F5_bottom.png' });

await browser.close();
