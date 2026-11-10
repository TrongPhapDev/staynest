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

  console.log('1. Logging in as partner...');
  await page.goto('http://127.0.0.1:3000/partner/login', { waitUntil: 'networkidle' });
  await page.fill('input[name="email"]', 'demo.host@example.test');
  await page.fill('input[name="password"]', 'DemoPass123!');
  await page.click('button.blue-button');
  await page.waitForTimeout(2000);

  console.log('2. Navigating to Rates & Availability for Property #3...');
  await page.goto('http://127.0.0.1:3000/partner/inventory?propertyId=3', { waitUntil: 'networkidle' });
  await page.waitForTimeout(2000);

  // Take screenshot 1: Calendar view with drawer open
  const dateCells = await page.$$('.cal-date-cell:not(.other-month):not(.past-day)');
  if (dateCells.length > 5) {
    await dateCells[2].click();
    await page.waitForTimeout(300);
    await dateCells[5].click();
    await page.waitForTimeout(1000);
    const shot1 = path.join(artifactDir, 'cal-advanced-drawer-rateplans.png');
    await page.screenshot({ path: shot1, fullPage: true });
    console.log('Saved cal-advanced-drawer-rateplans.png');
  }

  // Take screenshot 2: Matrix / Spreadsheet View (Timeline Grid)
  console.log('3. Switching to Matrix Spreadsheet View...');
  await page.click('button:has-text("Bảng ma trận")');
  await page.waitForTimeout(1500);
  const shot2 = path.join(artifactDir, 'cal-advanced-matrix-view.png');
  await page.screenshot({ path: shot2, fullPage: true });
  console.log('Saved cal-advanced-matrix-view.png');

  // Switch back to calendar and open Calendar Connection Modal
  console.log('4. Opening Calendar Connection Modal...');
  await page.click('button:has-text("Lịch tháng")');
  await page.waitForTimeout(1000);
  await page.click('.cal-gear-btn');
  await page.waitForTimeout(500);
  await page.click('button:has-text("Kết nối lịch (Calendar sync)")');
  await page.waitForTimeout(1000);
  const shot3 = path.join(artifactDir, 'cal-advanced-sync-modal.png');
  await page.screenshot({ path: shot3, fullPage: true });
  console.log('Saved cal-advanced-sync-modal.png');

  // Close modal and open Room Type Popover
  console.log('5. Opening Room Type Popover Dropdown...');
  await page.click('button:has-text("Đóng")');
  await page.waitForTimeout(500);
  await page.click('label:has-text("LỌC LOẠI PHÒNG") + button');
  await page.waitForTimeout(1000);
  const shot4 = path.join(artifactDir, 'cal-advanced-room-popover.png');
  await page.screenshot({ path: shot4, fullPage: true });
  console.log('Saved cal-advanced-room-popover.png');

  await browser.close();
  console.log('All advanced StayNest Rates & Availability screenshots captured successfully.');
}

run().catch((err) => {
  console.error('Capture failed:', err);
  process.exit(1);
});

