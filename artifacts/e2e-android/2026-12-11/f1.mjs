import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];

const consoleLines = [];
const netLines = [];
page.on('console', (m) => {
  const t = m.text();
  if (/42804|PGRST|RPC|fetchWorkoutsWithSets|Postgrest|error/i.test(t)) {
    consoleLines.push(`[${m.type()}] ${t}`);
  }
});
page.on('pageerror', (e) => consoleLines.push(`[pageerror] ${e.message}`));
page.on('response', (r) => {
  const u = r.url();
  if (/rest\/v1|rpc|42804|PGRST/i.test(u)) {
    netLines.push(`${r.status()} ${r.request().method()} ${u}`);
  }
});

const step = process.argv[2];

if (step === 'history') {
  await page.getByRole('link', { name: 'Historial' }).click();
  await page.waitForTimeout(3500);
  await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F1_history.png' });
  console.log('---HISTORY TEXT---');
  console.log((await page.evaluate(() => document.body.innerText)).slice(0, 3000));
  console.log('---NET---');
  console.log(netLines.join('\n'));
  console.log('---CONSOLE---');
  console.log(consoleLines.join('\n'));
} else if (step === 'stats') {
  await page.getByRole('link', { name: 'Estadísticas' }).click();
  await page.waitForTimeout(4000);
  await page.screenshot({ path: 'artifacts/e2e-android/2026-12-11/F1_stats.png' });
  console.log('---STATS TEXT---');
  console.log((await page.evaluate(() => document.body.innerText)).slice(0, 3000));
  console.log('---NET---');
  console.log(netLines.join('\n'));
  console.log('---CONSOLE---');
  console.log(consoleLines.join('\n'));
}

await browser.close();
