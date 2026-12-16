import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];

const els = await page.evaluate(() => {
  const kg = document.querySelector('#input-number-kg-1');
  const row = kg.closest('.flex.flex-col');
  const nodes = row ? Array.from(row.querySelectorAll('button,[role="button"],svg,[aria-label]')) : [];
  return nodes.map((n) => ({
    tag: n.tagName,
    aria: n.getAttribute('aria-label'),
    cls: String(n.getAttribute('class') ?? '').slice(0, 120),
    title: n.getAttribute('title'),
    text: (n.textContent ?? '').trim().slice(0, 40),
  }));
});
console.log(JSON.stringify(els, null, 1));
await browser.close();
