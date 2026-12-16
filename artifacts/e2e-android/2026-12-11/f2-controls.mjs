import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];
const info = await page.evaluate(() => ({
  inputs: Array.from(document.querySelectorAll('input')).map((i) => ({ id: i.id, ph: i.placeholder, value: i.value })),
  serieButtons: Array.from(document.querySelectorAll('[aria-label]')).filter((b) => /serie/i.test(b.getAttribute('aria-label') ?? '')).map((b) => b.getAttribute('aria-label')),
  buttons: Array.from(document.querySelectorAll('button')).map((b) => (b.textContent ?? '').trim()).filter(Boolean).slice(0, 40),
}));
console.log(JSON.stringify(info, null, 1));
await browser.close();
