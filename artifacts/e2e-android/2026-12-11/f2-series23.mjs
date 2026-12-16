import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];

const closeModal = async () => {
  const b = page.getByRole('button', { name: 'common.got_it' });
  if (await b.count()) { await b.first().click(); await page.waitForTimeout(400); }
};
const snap = () =>
  page.evaluate(() => ({
    rows: Array.from(document.querySelectorAll('input[id^="input-number-kg-"]')).map((i) => ({ id: i.id, v: i.value })),
    serieArias: Array.from(document.querySelectorAll('[aria-label*="serie" i]')).map((b) => b.getAttribute('aria-label')),
    guardarVisible: (() => {
      const b = Array.from(document.querySelectorAll('button')).find((x) => (x.textContent ?? '').trim() === 'Guardar');
      if (!b) return false;
      const r = b.getBoundingClientRect();
      return r.top >= 0 && r.bottom <= window.innerHeight && r.width > 0;
    })(),
  }));

await closeModal();
console.log('START=' + JSON.stringify(await snap(), null, 1));

await page.locator('#input-number-kg-3').fill('82.5');
await page.locator('#input-number-reps-3').fill('8');
await page.evaluate(() => {
  const kg = document.querySelector('#input-number-kg-3');
  let row = kg;
  while (row && !String(row.className).includes('rounded-lg')) row = row.parentElement;
  row.querySelector('[aria-label="Completar serie"]').click();
});
await page.waitForTimeout(1000);
await page.locator('#input-number-kg-4').scrollIntoViewIfNeeded().catch(() => {});
await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F2_set3_completed_row4.png' });
console.log('AFTER_SET3=' + JSON.stringify(await snap(), null, 1));

const guardar = page.getByRole('button', { name: 'Guardar' });
await guardar.scrollIntoViewIfNeeded();
await page.waitForTimeout(400);
await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F2_guardar_visible.png' });
console.log('AFTER_SCROLL_GUARDAR=' + JSON.stringify(await snap(), null, 1));

const removeBtn = page.locator('#input-number-kg-4').locator('xpath=ancestor::div[contains(@class,"rounded-lg")][1]').locator('[aria-label="Quitar la serie 4"]');
console.log('removeCount=' + (await removeBtn.count()));
if (await removeBtn.count()) {
  await removeBtn.click();
  await page.waitForTimeout(1000);
  await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F2_edge_delete_autoadded.png' });
  console.log('AFTER_DELETE=' + JSON.stringify(await snap(), null, 1));
}

await browser.close();
