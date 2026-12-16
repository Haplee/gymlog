import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const page = browser.contexts()[0].pages()[0];

const info = await page.evaluate(() => {
  const main = document.querySelector('main') ?? document.body;
  const headings = Array.from(document.querySelectorAll('h1,h2,h3,h4,[role="heading"]')).map((h) => ({
    tag: h.tagName,
    text: (h.textContent ?? '').trim().slice(0, 80),
  }));
  const inputs = Array.from(document.querySelectorAll('input')).map((i) => ({
    id: i.id,
    ph: i.placeholder,
    value: i.value,
    aria: i.getAttribute('aria-label'),
  }));
  return { headings, inputs, html: main.innerHTML.slice(0, 4000) };
});
console.log(JSON.stringify(info, null, 1));
await browser.close();
