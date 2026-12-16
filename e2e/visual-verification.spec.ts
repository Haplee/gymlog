import { test, expect } from '@playwright/test';

const BASE_URL = 'http://localhost:4173';
const VIEWPORT = { width: 390, height: 844 }; // iPhone 14 / Pixel 7

const pages = [
  { path: '/', name: 'workout', mockup: 'public/screens/workout.png' },
  { path: '/cardio', name: 'cardio', mockup: 'public/screens/cardio.png' },
  { path: '/stats', name: 'stats', mockup: 'public/screens/stats.png' },
  { path: '/routines', name: 'routines', mockup: null },
  { path: '/settings', name: 'settings', mockup: null },
];

const themes = ['dark', 'light'];

test.describe('Visual verification at 390px', () => {
  for (const theme of themes) {
    for (const page of pages) {
      test(`${page.name} - ${theme} theme`, async ({ page: pwPage }) => {
        await pwPage.setViewportSize(VIEWPORT);

        // Set theme via localStorage before navigation
        await pwPage.goto(BASE_URL);
        await pwPage.evaluate((t) => localStorage.setItem('theme', t), theme);
        await pwPage.reload();

        // Navigate to target page
        await pwPage.goto(`${BASE_URL}${page.path}`);

        // Wait for hydration and animations
        await pwPage.waitForLoadState('networkidle');
        await pwPage.waitForTimeout(500);

        // Take screenshot
        const screenshotPath = `tests/screenshots/${page.name}-${theme}-390px.png`;
        await pwPage.screenshot({ path: screenshotPath, fullPage: true });

        console.warn(`Screenshot saved: ${screenshotPath}`);
      });
    }
  }

  // Test drawer open state
  test('layout - drawer open - dark theme', async ({ page: pwPage }) => {
    await pwPage.setViewportSize(VIEWPORT);
    await pwPage.goto(BASE_URL);
    await pwPage.evaluate(() => localStorage.setItem('theme', 'dark'));
    await pwPage.reload();

    // Click hamburger menu
    const hamburger = pwPage.locator('header button[aria-label="Menú"]').first();
    await expect(hamburger).toBeVisible({ timeout: 10000 });
    await hamburger.click();
    await pwPage.waitForTimeout(500);

    await pwPage.screenshot({
      path: 'tests/screenshots/layout-drawer-open-dark-390px.png',
      fullPage: true,
    });
  });

  test('layout - drawer open - light theme', async ({ page: pwPage }) => {
    await pwPage.setViewportSize(VIEWPORT);
    await pwPage.goto(BASE_URL);
    await pwPage.evaluate(() => localStorage.setItem('theme', 'light'));
    await pwPage.reload();

    const hamburger = pwPage.locator('header button[aria-label="Menú"]').first();
    await expect(hamburger).toBeVisible({ timeout: 10000 });
    await hamburger.click();
    await pwPage.waitForTimeout(500);

    await pwPage.screenshot({
      path: 'tests/screenshots/layout-drawer-open-light-390px.png',
      fullPage: true,
    });
  });
});
