import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];

const getBtn = () =>
  page
    .locator('#input-number-kg-5')
    .locator('xpath=ancestor::div[contains(@class,"rounded-lg")][1]')
    .locator('[aria-label="Completar serie"]');

await page.locator('#input-number-kg-5').fill('60');
await page.locator('#input-number-reps-5').fill('5');
const btn = getBtn();
await btn.scrollIntoViewIfNeeded();
await page.waitForTimeout(300);
const box = await btn.boundingBox();
const center = { x: box.x + box.width / 2, y: box.y + box.height / 2 };

await page.mouse.move(center.x, center.y);
await page.mouse.down();
await page.waitForTimeout(250);
const pressed = await page.evaluate(() => {
  const kg = document.querySelector('#input-number-kg-5');
  let row = kg;
  while (row && !String(row.className).includes('rounded-lg')) row = row.parentElement;
  const b = row.querySelector('[aria-label="Completar serie"]');
  const cs = getComputedStyle(b);
  return { transform: cs.transform, width: b.getBoundingClientRect().width, height: b.getBoundingClientRect().height };
});
await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F3_press_scale.png' });
await page.mouse.up();
await page.waitForTimeout(80);
const immediate = await page.evaluate(() => {
  const kg = document.querySelector('#input-number-kg-5');
  let row = kg;
  while (row && !String(row.className).includes('rounded-lg')) row = row.parentElement;
  return { rowClass: String(row.className), rows: document.querySelectorAll('input[id^="input-number-kg-"]').length };
});
await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F3_flash_immediate.png' });
await page.waitForTimeout(3200);
const after = await page.evaluate(() => {
  const kg = document.querySelector('#input-number-kg-5');
  let row = kg;
  while (row && !String(row.className).includes('rounded-lg')) row = row.parentElement;
  return { rowClass: String(row.className), rows: document.querySelectorAll('input[id^="input-number-kg-"]').length };
});
await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F3_after_3s.png' });

console.log(JSON.stringify({ pressed, immediate, after }, null, 1));
await browser.close();
