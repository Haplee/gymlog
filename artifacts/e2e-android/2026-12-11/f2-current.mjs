import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];
await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F2_current.png' });
console.log((await page.evaluate(() => document.body.innerText)).slice(0, 1200));
await browser.close();
