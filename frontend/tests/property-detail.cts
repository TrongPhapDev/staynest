const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const baseUrl = process.env.FRONTEND_TEST_URL || "http://127.0.0.1:3000";
const output = path.resolve(__dirname, "../test-results");
fs.mkdirSync(output, { recursive: true });
const date = (offset) => {
  const today = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Ho_Chi_Minh",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(new Date());
  return new Date(Date.parse(today) + offset * 86400000)
    .toISOString()
    .slice(0, 10);
};
const trip = new URLSearchParams({
  city: "Đà Lạt",
  checkIn: date(1),
  checkOut: date(3),
  adults: "2",
  children: "0",
  rooms: "1",
});
const room = {
  id: 11,
  propertyId: 7,
  name: "Phòng fixture có ban công",
  description: "Dữ liệu test riêng, không ghi DB",
  maxAdults: 2,
  maxChildren: 1,
  basePrice: 700000,
};
const property = {
  id: 7,
  name: "StayNest — Chỗ nghỉ fixture",
  city: "Đà Lạt",
  address: "Địa chỉ fixture",
  description: "Mô tả lấy theo DTO public.",
  latitude: 11.94,
  longitude: 108.44,
  starRating: 3,
};
const meta = { page: 0, pageSize: 10, totalElements: 1, totalPages: 1 };
const rate = {
  id: 22,
  roomTypeId: 11,
  name: "Gói linh hoạt fixture",
  isRefundable: true,
  referenceNightlyPrice: 735000,
  cancellationPolicy: {
    name: "Hủy linh hoạt",
    freeCancelBeforeHours: 24,
    penaltyPercent: 50,
  },
};
const available = [
  { roomTypeId: 11, stayDate: date(1), roomsAvailable: 1 },
  { roomTypeId: 11, stayDate: date(2), roomsAvailable: 1 },
];

(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  const page = await browser.newPage({
    viewport: { width: 1440, height: 1050 },
  });
  const errors = [];
  page.on("pageerror", (error) => errors.push(error.message));
  const checks = [];
  let stock = available;
  let rateError = false;
  try {
    await page.route("**/api/properties/7?**", (route) =>
      route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({ property, rooms: { meta, content: [room] } }),
      }),
    );
    await page.route("**/api/room-options/11?**", (route) =>
      route.fulfill({
        status: rateError ? 503 : 200,
        contentType: "application/json",
        body: JSON.stringify(
          rateError
            ? { message: "Fixture lỗi kiểm tra phòng" }
            : { rates: { meta, content: [rate] }, availability: stock },
        ),
      }),
    );
    await page.goto(`${baseUrl}/properties/7?${trip}`, {
      waitUntil: "networkidle",
    });
    await page
      .getByRole("heading", { name: property.name, exact: true })
      .waitFor();
    assert.match(
      await page.locator(".detail-description").innerText(),
      /Mô tả lấy theo DTO/,
    );
    await page
      .getByRole("button", { name: "Xem gói giá", exact: true })
      .click();
    const choose = page.getByRole("button", {
      name: "Chọn gói này",
      exact: true,
    });
    await choose.waitFor();
    assert(await choose.isEnabled());
    assert.match(
      await page.locator(".rate-option strong").innerText(),
      /735\.000/,
    );
    await choose.click();
    await page.getByRole("heading", { name: `Đã chọn ${room.name}` }).waitFor();
    assert.match(
      await page.locator(".selection-summary").innerText(),
      /chưa tạo đơn hoặc giữ phòng/,
    );
    assert.match(
      await page.locator(".trip-summary").innerText(),
      /2 đêm · 1 phòng/,
    );
    await page.screenshot({
      path: path.join(output, "detail-desktop.png"),
      fullPage: true,
    });
    checks.push(
      "Public detail, reference price, policy and room selection without booking",
    );
    stock = [available[0]];
    await page.reload();
    await page
      .getByRole("button", { name: "Xem gói giá", exact: true })
      .click();
    await page
      .getByText("Không đủ phòng cho toàn bộ kỳ lưu trú đã chọn.", {
        exact: true,
      })
      .waitFor();
    assert(await choose.isDisabled());
    checks.push("Missing one night disables selection");
    stock = available;
    const crowded = new URLSearchParams(trip);
    crowded.set("adults", "3");
    await page.goto(`${baseUrl}/properties/7?${crowded}`);
    await page
      .getByRole("button", { name: "Xem gói giá", exact: true })
      .click();
    await page
      .getByText("Số phòng đã chọn chưa đủ sức chứa cho nhóm khách.", {
        exact: true,
      })
      .waitFor();
    assert(await choose.isDisabled());
    checks.push("Insufficient capacity disables selection");
    rateError = true;
    await page.goto(`${baseUrl}/properties/7?${trip}`);
    await page
      .getByRole("button", { name: "Xem gói giá", exact: true })
      .click();
    await page
      .getByText("Fixture lỗi kiểm tra phòng", { exact: true })
      .waitFor();
    rateError = false;
    await page
      .getByRole("button", { name: "Thử lại gói giá", exact: true })
      .click();
    await choose.waitFor();
    assert(await choose.isEnabled());
    checks.push("Rate API error and retry recovery");
    await page.setViewportSize({ width: 390, height: 844 });
    await page.screenshot({
      path: path.join(output, "detail-mobile.png"),
      fullPage: true,
    });
    assert(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    checks.push("Mobile detail and options do not overflow");
    for (const [label, target] of [
      ["Tổng quan", "tong-quan"],
      ["Vị trí", "vi-tri"],
      ["Phòng & gói giá", "loai-phong"],
      ["Thông tin cần biết", "luu-y-dat-phong"],
    ]) {
      const link = page
        .getByRole("navigation", { name: "Khám phá chỗ nghỉ" })
        .getByRole("link", { name: label, exact: true });
      await link.click();
      assert.equal(await link.getAttribute("aria-current"), "location");
      assert.equal(
        await page
          .locator("#" + target)
          .evaluate((el) => document.activeElement === el),
        true,
      );
      assert.equal(new URL(page.url()).hash, "#" + target);
    }
    checks.push(
      "Every property section link reaches content, updates selection and keyboard focus",
    );
    await page.goto(`${baseUrl}/properties/7`);
    await page
      .getByRole("button", { name: "Xem gói giá", exact: true })
      .click();
    await choose.waitFor();
    assert(await choose.isDisabled());
    checks.push("Missing dates disables selection");
    await page.unroute("**/api/properties/7?**");
    await page.route("**/api/properties/7?**", (route) =>
      route.fulfill({
        status: 404,
        contentType: "application/json",
        body: JSON.stringify({
          message: "Chỗ nghỉ không tồn tại hoặc chưa được công khai.",
        }),
      }),
    );
    await page.reload();
    await page
      .getByRole("heading", { name: "Chưa thể xem chỗ nghỉ" })
      .waitFor();
    assert.equal(await page.locator(".detail-title").count(), 0);
    checks.push("Hidden or missing property shows error without stale detail");
    assert.deepEqual(errors, []);
    console.log(
      JSON.stringify({ status: "PASS", checks, pageErrors: errors }, null, 2),
    );
  } finally {
    await browser.close();
  }
})().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
