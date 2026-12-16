import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];
const shot = async (n) => {
  await page.locator('#input-number-kg-1').scrollIntoViewIfNeeded();
  await page.waitForTimeout(300);
  await page.screenshot({ path: `artifacts/e2e-android/2026-12-11/${n}.png` });
};
const snap = () =>
  page.evaluate(() => {
    const kg = document.querySelector('#input-number-kg-1');
    let row = kg;
    while (row && !String(row.className).includes('rounded-lg')) row = row.parentElement;
    return {
      kg2: !!document.querySelector('#input-number-kg-2'),
      rows: Array.from(document.querySelectorAll('input[id^="input-number-kg-"]')).map((i) => i.id),
      row1Class: row ? String(row.className) : null,
      arias: Array.from(document.querySelectorAll('[aria-label]')).map((b) => b.getAttribute('aria-label')).filter((a) => /serie|set/i.test(a)),
    };
  });

await shot('F2_row1_completed');
console.log('COMPLETED=' + JSON.stringify(await snap(), null, 1));

await page.locator('[aria-label="workout.uncomplete_set"]').first().click();
await page.waitForTimeout(800);
await shot('F2_row1_uncompleted');
console.log('UNCOMPLETED=' + JSON.stringify(await snap(), null, 1));

await page.locator('[aria-label="Completar serie"]').first().click();
await page.waitForTimeout(800);
await shot('F2_row1_recompleted');
console.log('RECOMPLETED=' + JSON.stringify(await snap(), null, 1));

await browser.close();
