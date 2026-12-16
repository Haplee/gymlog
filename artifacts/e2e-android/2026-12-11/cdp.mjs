import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const pages = browser.contexts()[0].pages();
const page = pages[0];

const mode = process.argv[2] ?? 'dump';

if (mode === 'dump') {
  const shot = process.argv[3];
  if (shot) await page.screenshot({ path: shot });
  const text = await page.evaluate(() => document.body.innerText);
  console.log('---URL---');
  console.log(page.url());
  console.log('---TEXT---');
  console.log(text);
  console.log('---BUTTONS---');
  const els = await page.evaluate(() => {
    const out = [];
    const nodes = document.querySelectorAll('button, a, [role="button"], [role="tab"], input');
    nodes.forEach((el, i) => {
      const r = el.getBoundingClientRect();
      out.push({
        i,
        tag: el.tagName,
        role: el.getAttribute('role'),
        text: (el.textContent ?? '').trim().slice(0, 60),
        aria: el.getAttribute('aria-label'),
        id: el.id || null,
        testid: el.getAttribute('data-testid'),
        type: el.getAttribute('type'),
        x: Math.round(r.x),
        y: Math.round(r.y),
        w: Math.round(r.width),
        h: Math.round(r.height),
      });
    });
    return out;
  });
  console.log(JSON.stringify(els, null, 1));
} else if (mode === 'eval') {
  const expr = process.argv[3];
  const result = await page.evaluate(expr);
  console.log(JSON.stringify(result, null, 2));
} else if (mode === 'shot') {
  await page.screenshot({ path: process.argv[3] });
  console.log('shot ok');
}

await browser.close();
