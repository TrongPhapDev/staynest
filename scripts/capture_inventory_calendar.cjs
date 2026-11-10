const { chromium } = require('playwright');
const path = require('path');

const artifactDir = 'C:/Users/Admin/.gemini/antigravity/brain/a918221a-e2d3-49e5-814c-355c154abb93';

async function run() {
  const browser = await chromium.launch({
    headless: true,
    executablePath: 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe'
  });
  const context = await browser.newContext({
    viewport: { width: 1440, height: 900 }
  });
  const page = await context.newPage();

  console.log('1. Navigating to partner login...');
  await page.goto('http://127.0.0.1:3000/partner/login', { waitUntil: 'networkidle' });

  console.log('2. Logging in...');
  await page.fill('input[name="email"]', 'demo.host@example.test');
  await page.fill('input[name="password"]', 'DemoPass123!');
  await page.click('button.blue-button');

  await page.waitForTimeout(2000);
  console.log('Current URL after login:', page.url());

  console.log('3. Navigating to Rates & Availability (Inventory Calendar) for Property #3...');
  await page.goto('http://127.0.0.1:3000/partner/inventory?propertyId=3', { waitUntil: 'networkidle' });
  await page.waitForTimeout(2500);

  const defaultPath = path.join(artifactDir, 'cal-calendar-overview.png');
  await page.screenshot({ path: defaultPath, fullPage: true });
  console.log('Saved cal-calendar-overview.png');

  console.log('4. Selecting a date range on the YCS calendar...');
  // Select dates 10 Nov to 13 Nov
  const dateCells = await page.$$('.cal-date-cell:not(.other-month):not(.past-day)');
  if (dateCells.length > 5) {
    await dateCells[2].click();
    await page.waitForTimeout(400);
    await dateCells[5].click();
    await page.waitForTimeout(1000);

    const selectedPath = path.join(artifactDir, 'cal-calendar-drawer-open.png');
    await page.screenshot({ path: selectedPath, fullPage: true });
    console.log('Saved cal-calendar-drawer-open.png');
  }

  console.log('5. Navigating to Bookings View for Property #3...');
  await page.goto('http://127.0.0.1:3000/partner/bookings?propertyId=3', { waitUntil: 'networkidle' });
  await page.waitForTimeout(2500);

  const bookingsPath = path.join(artifactDir, 'partner-bookings-list.png');
  await page.screenshot({ path: bookingsPath, fullPage: true });
  console.log('Saved partner-bookings-list.png');

  await browser.close();
  console.log('All screenshots captured successfully.');
}

run().catch((err) => {
  console.error('Capture failed:', err);
  process.exit(1);
});
