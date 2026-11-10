const { chromium } = require('playwright');
const path = require('path');

const artifactDir = 'C:/Users/Admin/.gemini/antigravity/brain/a918221a-e2d3-49e5-814c-355c154abb93';

async function run() {
  const browser = await chromium.launch({
    headless: true,
    executablePath: 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe'
  });
  const context = await browser.newContext({
    viewport: { width: 1440, height: 960 }
  });
  const page = await context.newPage();

  console.log('1. Logging in as partner...');
  await page.goto('http://127.0.0.1:3000/partner/login', { waitUntil: 'networkidle' });
  await page.fill('input[name="email"]', 'demo.host@example.test');
  await page.fill('input[name="password"]', 'DemoPass123!');
  await page.click('button.blue-button');
  await page.waitForTimeout(2000);

  console.log('2. Navigating to Partner Overview (Performance Dashboard)...');
  await page.goto('http://127.0.0.1:3000/partner/overview?propertyId=3', { waitUntil: 'networkidle' });
  await page.waitForTimeout(2500);

  const dashPath = path.join(artifactDir, 'partner-performance-dashboard.png');
  await page.screenshot({ path: dashPath, fullPage: true });
  console.log('Saved partner-performance-dashboard.png');

  await browser.close();
  console.log('Done capturing performance dashboard.');
}

run().catch((err) => {
  console.error('Capture failed:', err);
  process.exit(1);
});

