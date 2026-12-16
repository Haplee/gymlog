import { chromium } from '@playwright/test';
import { execSync } from 'node:child_process';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];
const reqs = [];
page.on('request', (r) => {
  if (/rest\/v1|rpc/i.test(r.url())) reqs.push(`${r.method()} ${r.url()}`);
});

const before = reqs.length;
console.log('requests_before=' + before);

execSync('adb shell input swipe 540 430 540 1250 450');
await page.waitForTimeout(800);
await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F1_history_pull_mid.png' });
await page.waitForTimeout(2500);
await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F1_history_pull_after.png' });

const indicators = await page.evaluate(() => {
  const sel = '[class*="refresh" i],[class*="pull" i],[aria-busy="true"],[role="progressbar"]';
  return Array.from(document.querySelectorAll(sel)).map((el) => ({
    tag: el.tagName,
    cls: String(el.className).slice(0, 80),
  }));
});
console.log('indicator_elements=' + JSON.stringify(indicators));
console.log('requests_after=' + reqs.length);
console.log('new_requests=' + JSON.stringify(reqs.slice(before), null, 1));
console.log('scrollTop=' + (await page.evaluate(() => document.scrollingElement.scrollTop)));

await browser.close();
