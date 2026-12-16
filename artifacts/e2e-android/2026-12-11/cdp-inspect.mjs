import { chromium } from '@playwright/test';

const browser = await chromium.connectOverCDP('http://127.0.0.1:9222');
const contexts = browser.contexts();
for (const [ci, ctx] of contexts.entries()) {
  for (const [pi, page] of ctx.pages().entries()) {
    console.log(JSON.stringify({ context: ci, page: pi, url: page.url() }));
    try {
      const title = await page.title();
      console.log('TITLE:', title);
    } catch (e) {
      console.log('TITLE_ERR:', e.message);
    }
  }
}
await browser.close();
