const { fixtureContext, fixturePage, canonicalFixturePath } = require("./support/fixture-context.cts");
const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs"),
  path = require("node:path");
const base = process.env.FRONTEND_TEST_URL || ((process.env.FRONTEND_TEST_URL || "http://127.0.0.1:13006"));
const out = path.resolve(__dirname, "../test-results/frontend-parity");
fs.mkdirSync(out, { recursive: true });
const pageOf = (content) => ({
  meta: {
    page: 0,
    pageSize: 10,
    totalElements: content.length,
    totalPages: content.length ? 1 : 0,
  },
  content,
});
const date = (n) =>
  new Date(Date.now() + n * 86400000).toISOString().slice(0, 10);
const guest = {
  id: 1,
  email: "guest@example.test",
  fullName: "Khách Fixture",
  role: "GUEST",
  avatarUrl: null,
};
const admin = {
  ...guest,
  id: 9,
  email: "admin@example.test",
  fullName: "Admin Fixture",
  role: "ADMIN",
};
const png = Buffer.from(
  "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+j4l8AAAAASUVORK5CYII=",
  "base64",
);
(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  const checks = [];
  const errors = [];
  async function context(user, handler) {
    const context = await fixtureContext(browser, {
      viewport: { width: 1440, height: 1000 },
      locale: "vi-VN",
    });
    let current = { ...user };
    await context.route("**/api/**", async (route) => {
      const req = route.request(),
        url = new URL(req.url()),
        endpoint =
          url.pathname === "/api/search"
            ? "properties/search"
            : canonicalFixturePath(url.pathname).replace("/api/v1/", "");
      const reply = async (data, status = 200, message = "OK") =>
        route.fulfill({
          status,
          contentType: "application/json",
          body: JSON.stringify({ statusCode: status, data, message }),
        });
      if (endpoint === "auth/refresh")
        return reply({ accessToken: "fixture", user: current });
      if (endpoint === "auth/me") return reply(current);
      if (endpoint === "media/81")
        return route.fulfill({ contentType: "image/png", body: png });
      const handled = await handler({
        route,
        req,
        url,
        endpoint,
        reply,
        current,
        setUser: (u) => {
          current = { ...u };
        },
      });
      if (!handled) return reply(null, 404, "Fixture endpoint unavailable");
    });
    const page = await context.newPage();
    page.on("pageerror", (e) => errors.push(e.message));
    return { context, page };
  }
  try {
    {
      let saved;
      const upload = [];
      const { context: c, page } = await context(
        guest,
        async ({ req, endpoint, reply, current, setUser }) => {
          if (endpoint === "users/me") {
            saved = req.postDataJSON();
            assert.deepEqual(Object.keys(saved), ["fullName"]);
            setUser({ ...current, fullName: saved.fullName });
            await reply({ ...current, fullName: saved.fullName });
            return true;
          }
          if (endpoint === "users/me/avatar") {
            if (req.method() === "POST") {
              assert.match(
                req.headers()["content-type"],
                /^multipart\/form-data;/,
              );
              upload.push(req.postDataBuffer());
              setUser({ ...current, avatarUrl: "/api/v1/media/81" });
              await reply({ ...current, avatarUrl: "/api/v1/media/81" });
            } else {
              assert.equal(req.method(), "DELETE");
              setUser({ ...current, avatarUrl: null });
              await reply({ ...current, avatarUrl: null });
            }
            return true;
          }
        },
      );
      await page.goto(base + "/account");
      await page
        .getByLabel("Họ và tên", { exact: true })
        .fill("Tên Sau Khi Lưu");
      await page
        .getByRole("button", { name: "Lưu thay đổi", exact: true })
        .click();
      await page
        .getByRole("status")
        .filter({ hasText: "Đã lưu thông tin cá nhân." })
        .waitFor();
      assert.equal(saved.fullName, "Tên Sau Khi Lưu");
      assert.equal(saved.role, undefined);
      await page
        .getByLabel("Chọn ảnh đại diện")
        .setInputFiles({
          name: "avatar.png",
          mimeType: "image/png",
          buffer: png,
        });
      await page
        .getByRole("button", { name: "Bỏ ảnh đại diện", exact: true })
        .waitFor();
      assert.equal(upload.length, 1);
      await page
        .getByRole("button", { name: "Bỏ ảnh đại diện", exact: true })
        .click();
      await page
        .getByRole("status")
        .filter({ hasText: "Đã bỏ ảnh đại diện." })
        .waitFor();
      await page
        .getByLabel("Chọn ảnh đại diện")
        .setInputFiles({
          name: "bad.txt",
          mimeType: "text/plain",
          buffer: Buffer.from("bad"),
        });
      await page
        .getByRole("alert")
        .filter({ hasText: "Chọn ảnh JPEG" })
        .waitFor();
      assert.equal(upload.length, 1);
      await page.setViewportSize({ width: 390, height: 844 });
      await page.screenshot({
        path: path.join(out, "account-mobile.png"),
        fullPage: true,
      });
      assert.ok(
        await page.evaluate(
          () => document.documentElement.scrollWidth <= innerWidth + 1,
        ),
      );
      await c.close();
      checks.push(
        "profile/avatar multipart/clear/session sync/invalid image/mobile",
      );
    }
    {
      let rows = [
        {
          ...admin,
          status: "ACTIVE",
          createdAt: "2026-11-01T00:00:00",
          updatedAt: null,
        },
        {
          ...guest,
          status: "ACTIVE",
          createdAt: "2026-11-01T00:00:00",
          updatedAt: null,
        },
        {
          ...guest,
          id: 2,
          email: "host@example.test",
          fullName: "Partner Fixture",
          role: "PARTNER",
          status: "ACTIVE",
        },
      ];
      const writes = [];
      const { context: c, page } = await context(
        admin,
        async ({ req, url, endpoint, reply }) => {
          if (endpoint === "admin/users") {
            if (req.method() === "POST") {
              const body = req.postDataJSON();
              writes.push(body);
              rows.push({ ...body, id: 20, status: "ACTIVE" });
              await reply(rows.at(-1), 201);
            } else
              await reply(
                pageOf(
                  rows.filter(
                    (u) =>
                      (!url.searchParams.get("role") ||
                        u.role === url.searchParams.get("role")) &&
                      (!url.searchParams.get("status") ||
                        u.status === url.searchParams.get("status")),
                  ),
                ),
              );
            return true;
          }
          if (endpoint.startsWith("admin/users/")) {
            const id = Number(endpoint.split("/")[2]),
              row = rows.find((r) => r.id === id);
            if (req.method() === "PATCH") {
              const body = req.postDataJSON();
              writes.push(body);
              Object.assign(row, body);
            }
            await reply(row);
            return true;
          }
        },
      );
      await page.goto(base + "/admin/users");
      await page
        .getByRole("heading", { name: "Người dùng", exact: true })
        .waitFor();
      const own = page
        .getByRole("row")
        .filter({ hasText: "admin@example.test" });
      assert.equal(
        await own
          .getByRole("button", { name: "Đổi quyền", exact: true })
          .isDisabled(),
        true,
      );
      await page
        .getByRole("row")
        .filter({ hasText: "guest@example.test" })
        .getByRole("button", { name: "Đổi trạng thái", exact: true })
        .click();
      await page.getByLabel(/^Trạng thái mới/).selectOption("LOCKED");
      await page
        .getByRole("button", { name: "Lưu thông tin", exact: true })
        .click();
      await page
        .getByRole("status")
        .filter({ hasText: "Đã cập nhật" })
        .waitFor();
      assert.deepEqual(writes.at(-1), { status: "LOCKED" });
      await page
        .getByRole("button", { name: "Tạo người dùng", exact: true })
        .click();
      await page.getByLabel(/^Họ và tên/).fill("Khách Mới");
      await page.getByLabel(/^Email/).fill("new@example.test");
      await page
        .getByLabel("Mật khẩu ban đầu", { exact: false })
        .fill("PassFixture123!");
      await page
        .getByRole("button", { name: "Lưu thông tin", exact: true })
        .click();
      await page.getByRole("status").filter({ hasText: "Đã tạo" }).waitFor();
      assert.equal(writes.at(-1).role, "GUEST");
      assert.equal(writes.at(-1).password, "PassFixture123!");
      await page.screenshot({
        path: path.join(out, "admin-users.png"),
        fullPage: true,
      });
      await c.close();
      checks.push("admin users create/status payload/self protection");
    }
    {
      let promo;
      const { context: c, page } = await context(
        admin,
        async ({ req, endpoint, reply }) => {
          if (endpoint === "promotions") {
            if (req.method() === "POST") {
              promo = { ...req.postDataJSON(), id: 4, usedCount: 0 };
              await reply(promo, 201);
            } else await reply(pageOf(promo ? [promo] : []));
            return true;
          }
          if (endpoint === "promotions/4") {
            promo = { ...promo, ...req.postDataJSON() };
            await reply(promo);
            return true;
          }
        },
      );
      await page.goto(base + "/admin/promotions");
      await page
        .getByRole("button", { name: "Tạo mã giảm giá", exact: true })
        .click();
      await page.getByLabel("Mã giảm giá", { exact: false }).fill("save10");
      await page.getByLabel("Giá trị giảm", { exact: false }).fill("10");
      await page
        .getByRole("button", { name: "Lưu thông tin", exact: true })
        .click();
      await page.getByRole("status").filter({ hasText: "Đã lưu" }).waitFor();
      assert.equal(promo.code, "SAVE10");
      assert.equal(promo.minBookingAmount, 0);
      await page
        .getByRole("button", { name: "Chỉnh sửa", exact: true })
        .click();
      assert.equal(
        await page
          .getByLabel("Mã giảm giá", { exact: false })
          .getAttribute("readonly"),
        "",
      );
      await page.getByLabel("Giá trị giảm", { exact: false }).fill("101");
      await page
        .getByRole("button", { name: "Lưu thông tin", exact: true })
        .click();
      await page
        .getByRole("alert")
        .filter({ hasText: "Phần trăm giảm không vượt quá 100." })
        .waitFor();
      assert.equal(promo.value, 10);
      await page.screenshot({
        path: path.join(out, "admin-promotions.png"),
        fullPage: true,
      });
      await c.close();
      checks.push(
        "promotion CRUD form/normalization/immutable code/invalid percent",
      );
    }
    {
      const calls = [];
      const { context: c, page } = await context(
        guest,
        async ({ req, endpoint, reply }) => {
          if (endpoint === "public/properties/1") {
            await reply({ id: 1, name: "Fixture Property" });
            return true;
          }
          if (endpoint === "room-types/2") {
            await reply({ id: 2, name: "Fixture Room", propertyId: 1 });
            return true;
          }
          if (endpoint === "rate-plans/3") {
            await reply({ id: 3, name: "Fixture Rate", roomTypeId: 2 });
            return true;
          }
          if (endpoint === "bookings" && req.method() === "POST") {
            calls.push({
              body: req.postDataJSON(),
              key: req.headers()["idempotency-key"],
            });
            await reply(
              calls.length === 1 ? null : { id: 42 },
              calls.length === 1 ? 503 : 201,
              calls.length === 1 ? "Temporary error" : "OK",
            );
            return true;
          }
        },
      );
      const params = new URLSearchParams({
        propertyId: "1",
        roomTypeId: "2",
        ratePlanId: "3",
        checkIn: date(2),
        checkOut: date(3),
        adults: "2",
        children: "0",
        rooms: "1",
        draft: "parity-coupon",
      });
      await page.goto(base + "/checkout?" + params);
      await page
        .getByLabel("Số điện thoại", { exact: true })
        .fill("0900000000");
      await page
        .getByLabel("Mã giảm giá (không bắt buộc)", { exact: false })
        .fill("save10");
      await page
        .getByRole("button", { name: "Tạo đơn & xem tổng tiền", exact: true })
        .click();
      await page
        .getByRole("alert")
        .filter({ hasText: "Temporary error" })
        .waitFor();
      assert.equal(
        await page
          .getByLabel("Mã giảm giá (không bắt buộc)", { exact: false })
          .getAttribute("readonly"),
        "",
      );
      await page.getByRole("button", { name: /Thử lại|Tạo đơn/ }).click();
      await page.waitForURL("**/bookings/42");
      assert.equal(calls.length, 2);
      assert.deepEqual(calls[0], calls[1]);
      assert.equal(calls[0].body.promotionCode, "SAVE10");
      await c.close();
      checks.push("checkout coupon included in stable idempotent retry");
    }
    {
      const calls = [];
      const { context: c, page } = await context(
        guest,
        async ({ url, endpoint, reply }) => {
          if (endpoint === "properties/search") {
            calls.push(url.searchParams.get("sort"));
            await reply(pageOf([]));
            return true;
          }
        },
      );
      await page.goto(
        base +
          "/search?" +
          new URLSearchParams({
            city: "Hanoi",
            checkIn: date(2),
            checkOut: date(3),
            adults: "2",
            rooms: "1",
            page: "3",
          }),
      );
      await page
        .getByLabel("Sắp xếp chỗ nghỉ")
        .selectOption("reviewRating,desc");
      await page.waitForURL(/sort=reviewRating/);
      await page
        .getByText("Đánh giá cao nhất trước", { exact: false })
        .first()
        .waitFor();
      assert.ok(calls.includes("reviewRating,desc"));
      assert.equal(new URL(page.url()).searchParams.has("page"), false);
      await c.close();
      checks.push("review sort sent to API and resets pagination");
    }
    {
      const { context: c, page } = await context(guest, async () => false);
      await page.goto(base + "/admin/users");
      await page.waitForURL("**/admin/login?next=*");
      await page.getByRole("heading", { name: "Đăng nhập quản trị" }).waitFor();
      await c.close();
      checks.push("Guest admin role gate");
    }
    assert.deepEqual(errors, []);
    fs.writeFileSync(
      path.join(out, "report.json"),
      JSON.stringify(
        {
          status: "PASS",
          checks,
          limitations: [
            "HTTP fixtures test frontend behavior; live API acceptance is separate",
          ],
        },
        null,
        2,
      ),
    );
    fs.rmSync(path.join(out, "failure.txt"), { force: true });
    console.log(JSON.stringify({ status: "PASS", checks }));
  } catch (error) {
    fs.writeFileSync(
      path.join(out, "failure.txt"),
      String(error.stack || error),
    );
    throw error;
  } finally {
    await browser.close();
  }
})().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
