import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];
const closeModalIfAny = async () => {
  const gotIt = page.getByRole('button', { name: 'common.got_it' });
  if (await gotIt.count()) {
    await gotIt.first().click();
    await page.waitForTimeout(400);
  }
};
const shot = async (n) => {
  await page.locator('#input-number-kg-1').scrollIntoViewIfNeeded();
  await page.waitForTimeout(250);
  await page.screenshot({ path: `artifacts/e2e-android/2026-12-11/${n}.png` });
};
const snap = () =>
  page.evaluate(() => {
    const rowOf = (n) => {
      const kg = document.querySelector(`#input-number-kg-${n}`);
      let row = kg;
      while (row && !String(row.className).includes('rounded-lg')) row = row.parentElement;
      return row;
    };
    const info = (n) => {
      const row = rowOf(n);
      return {
        n,
        cls: row ? String(row.className).replace('flex flex-col w-full gap-1.5 px-3 py-2 rounded-lg transition-colors bg-surface border border-line ', '') : null,
        hasUncomplete: !!row?.querySelector('[aria-label="workout.uncomplete_set"]'),
        hasComplete: !!row?.querySelector('[aria-label="Completar serie"]'),
      };
    };
    return {
      rows: Array.from(document.querySelectorAll('input[id^="input-number-kg-"]')).map((i) => i.id),
      detail: [1, 2, 3].map(info),
    };
  });

await closeModalIfAny();
console.log('BEFORE=' + JSON.stringify(await snap(), null, 1));

await page.evaluate(() => {
  const kg = document.querySelector('#input-number-kg-1');
  let row = kg;
  while (row && !String(row.className).includes('rounded-lg')) row = row.parentElement;
  row.querySelector('[aria-label="workout.uncomplete_set"]').click();
});
await page.waitForTimeout(900);
await shot('F2_toggle_off_row1');
console.log('AFTER_OFF=' + JSON.stringify(await snap(), null, 1));

await page.evaluate(() => {
  const kg = document.querySelector('#input-number-kg-1');
  let row = kg;
  while (row && !String(row.className).includes('rounded-lg')) row = row.parentElement;
  row.querySelector('[aria-label="Completar serie"]').click();
});
await page.waitForTimeout(900);
await shot('F2_toggle_on_row1');
console.log('AFTER_ON=' + JSON.stringify(await snap(), null, 1));

await browser.close();
