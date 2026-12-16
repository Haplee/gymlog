import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];
const hits = [];
page.on('response', async (r) => {
  if (/exercise_goals/.test(r.url())) {
    let body = '';
    try { body = (await r.text()).slice(0, 400); } catch {}
    hits.push({ status: r.status(), url: r.url(), body });
  }
});
await page.getByRole('link', { name: 'Historial' }).click();
await page.waitForTimeout(1500);
await page.getByRole('link', { name: 'Estadísticas' }).click();
await page.waitForTimeout(4000);
console.log(JSON.stringify(hits, null, 2));
await browser.close();
