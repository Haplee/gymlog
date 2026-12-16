import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];

const attrs = await page.evaluate(() => {
  const kg = document.querySelector('#input-number-kg-1');
  let row = kg;
  while (row && !String(row.className).includes('rounded-lg')) row = row.parentElement;
  const btn = row.querySelector('[aria-label="workout.uncomplete_set"]');
  return {
    outer: btn?.outerHTML.slice(0, 500),
    disabled: btn?.disabled,
    ariaDisabled: btn?.getAttribute('aria-disabled'),
    pointerEvents: btn ? getComputedStyle(btn).pointerEvents : null,
  };
});
console.log('ATTRS=' + JSON.stringify(attrs, null, 1));

const btnLoc = page
  .locator('#input-number-kg-1')
  .locator('xpath=ancestor::div[contains(@class,"rounded-lg")][1]')
  .locator('[aria-label="workout.uncomplete_set"]');
console.log('count=' + (await btnLoc.count()));
await btnLoc.click({ force: true });
await page.waitForTimeout(900);

const after = await page.evaluate(() => {
  const kg = document.querySelector('#input-number-kg-1');
  let row = kg;
  while (row && !String(row.className).includes('rounded-lg')) row = row.parentElement;
  return {
    cls: String(row.className),
    hasUncomplete: !!row.querySelector('[aria-label="workout.uncomplete_set"]'),
    hasComplete: !!row.querySelector('[aria-label="Completar serie"]'),
  };
});
console.log('AFTER_REAL_CLICK=' + JSON.stringify(after, null, 1));
await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F2_toggle_real_click.png' });
await browser.close();
