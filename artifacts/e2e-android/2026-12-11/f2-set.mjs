import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];
const shot = async (n) => page.screenshot({ path: `artifacts/e2e-android/2026-12-11/${n}.png` });
const state = async (label) => {
  const s = await page.evaluate(() => ({
    text: document.body.innerText.slice(0, 1800),
    inputs: Array.from(document.querySelectorAll('input')).map((i) => ({ id: i.id, value: i.value })),
    serieArias: Array.from(document.querySelectorAll('[aria-label*="serie" i]')).map((b) => b.getAttribute('aria-label')),
  }));
  console.log(`---STATE ${label}---`);
  console.log(JSON.stringify(s, null, 1));
};

await page.locator('#exercise-list button', { hasText: /^Press banca$/ }).click();
await page.waitForTimeout(1500);
await shot('F2_exercise_added');
await state('after-add');

await page.locator('#input-number-kg-1').fill('80');
await page.locator('#input-number-reps-1').fill('10');
await page.waitForTimeout(400);
await shot('F2_set1_filled');
await state('set1-filled');

await page.locator('[aria-label="Completar serie"]').first().click();
await page.waitForTimeout(900);
await shot('F2_set1_completed');
await state('set1-completed');

const rowInfo = await page.evaluate(() => {
  const kg = document.querySelector('#input-number-kg-1');
  const row = kg?.closest('div');
  return {
    kg2exists: !!document.querySelector('#input-number-kg-2'),
    kg1value: kg?.value,
    rowClass: row ? String(row.className).slice(0, 300) : null,
  };
});
console.log('---ROW INFO---');
console.log(JSON.stringify(rowInfo, null, 1));

await browser.close();
