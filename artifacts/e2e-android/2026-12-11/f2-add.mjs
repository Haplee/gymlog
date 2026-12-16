import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];

const search = page.getByRole('textbox', { name: 'Buscar ejercicio…' });
await search.click();
await search.fill('Press Banca');
await page.waitForTimeout(1200);
await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F2_search_press_banca.png' });

const list = await page.evaluate(() => {
  const el = document.getElementById('exercise-list');
  if (!el) return { found: false };
  return {
    found: true,
    text: el.innerText,
    buttons: Array.from(el.querySelectorAll('button,[role="option"],li')).slice(0, 20).map((b) => ({
      tag: b.tagName,
      text: (b.textContent ?? '').trim().slice(0, 80),
      aria: b.getAttribute('aria-label'),
    })),
  };
});
console.log(JSON.stringify(list, null, 1));
await browser.close();
