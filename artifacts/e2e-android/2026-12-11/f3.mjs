import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];

const b = page.getByRole('button', { name: 'common.got_it' });
if (await b.count()) { await b.first().click(); await page.waitForTimeout(300); }

const plus = page.getByRole('button', { name: '+ Serie' });
await plus.scrollIntoViewIfNeeded();
await page.waitForTimeout(300);

// 1) Entrada de fila manual
await plus.click();
await page.waitForTimeout(1500);

// 2) Press & hold sobre el check de la serie 4 (completar)
const checkRow4 = page
  .locator('#input-number-kg-4')
  .locator('xpath=ancestor::div[contains(@class,"rounded-lg")][1]')
  .locator('[aria-label="Completar serie"]');
await checkRow4.scrollIntoViewIfNeeded();
await page.waitForTimeout(500);
const box = await checkRow4.boundingBox();
if (!box) throw new Error('no bbox check row4');
await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
await page.mouse.down();
await page.waitForTimeout(500);
await page.mouse.up();
await page.waitForTimeout(1600);

// 3) Intentar descompletar (para ver flash ámbar inexistente)
const uncomplete = page
  .locator('#input-number-kg-4')
  .locator('xpath=ancestor::div[contains(@class,"rounded-lg")][1]')
  .locator('[aria-label="workout.uncomplete_set"]');
if (await uncomplete.count()) {
  await uncomplete.click({ force: true });
  await page.waitForTimeout(1400);
}

await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F3_after_sequence.png' });
console.log('rows=' + (await page.evaluate(() => document.querySelectorAll('input[id^="input-number-kg-"]').length)));
await browser.close();
