import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];
const shot = (n) => page.screenshot({ path: `artifacts/e2e-android/2026-12-11/${n}.png` });
const snapshot = () =>
  page.evaluate(() => {
    const chain = [];
    let el = document.querySelector('#input-number-kg-1');
    for (let i = 0; i < 7 && el; i++, el = el.parentElement) {
      const cs = getComputedStyle(el);
      chain.push({ tag: el.tagName, cls: String(el.className).slice(0, 140), bg: cs.backgroundColor, border: cs.borderColor, opacity: cs.opacity, transform: cs.transform });
    }
    return {
      kg2: !!document.querySelector('#input-number-kg-2'),
      kg2value: document.querySelector('#input-number-kg-2')?.value ?? null,
      valores: Array.from(document.querySelectorAll('input[id^="input-number-"]')).map((i) => ({ id: i.id, v: i.value })),
      arias: Array.from(document.querySelectorAll('[aria-label*="serie" i]')).map((b) => b.getAttribute('aria-label')),
      chain,
    };
  });

await page.locator('#input-number-kg-1').fill('80');
await page.locator('#input-number-reps-1').fill('10');
await page.waitForTimeout(300);
await shot('F2_set1_filled');

console.log('BEFORE_CHECK=' + JSON.stringify(await snapshot(), null, 1));

await page.locator('[aria-label="Completar serie"]').first().click();
await page.waitForTimeout(700);
await shot('F2_set1_completed');
console.log('AFTER_CHECK=' + JSON.stringify(await snapshot(), null, 1));

await browser.close();
