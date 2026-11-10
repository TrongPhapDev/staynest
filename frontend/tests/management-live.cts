const {roleEndpoint, loginPath} = require("./support/live-routes.cts");
const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
const fs = require("node:fs"), path = require("node:path");
if (process.env.STAYNEST_E2E_WRITE !== "isolated") throw new Error("Isolated opt-in required");
const run = fs.readFileSync(path.resolve(__dirname, "../../target/sandbox-verification-current.txt"), "utf8").trim();
assert.match(run, /[\\/]target[\\/]sandbox-live-[a-f0-9]+$/);
const fixture = JSON.parse(fs.readFileSync(path.join(run, "fixture.json"), "utf8"));
assert.equal(fixture.base, "http://127.0.0.1:18080/api/v1/");
const front = "http://127.0.0.1:13006";
const out = path.resolve(__dirname, "../test-results/management-live");
fs.mkdirSync(out, { recursive: true });
async function api(endpoint, method = "GET", body = undefined, token = undefined) {
  const r = await fetch(fixture.base + roleEndpoint(endpoint, method, body, token), {method, signal: AbortSignal.timeout(20000), headers: {
    ...(body === undefined ? {} : {"Content-Type":"application/json"}), ...(token ? {Authorization:`Bearer ${token}`} : {})
  }, body: body === undefined ? undefined : JSON.stringify(body)});
  const j = await r.json();
  assert.ok(r.ok, `${method} ${endpoint}: ${r.status} ${j.message}`);
  return j.data;
}
(async () => {
  const browser = await chromium.launch({channel:"chrome", headless:true});
  const checks = [], errors = [];
  let bookingId;
  const stamp = Date.now(), email = `parity-${stamp}@example.test`, code = `UI${stamp}`;
  async function session(email, password, next) {
    const c = await browser.newContext({viewport:{width:1440,height:1000}, locale:"vi-VN"});
    const p = await c.newPage();
    p.on("pageerror", e => errors.push(e.message));
    await p.goto(front + loginPath(next) + "?next=" + encodeURIComponent(next));
    await p.getByLabel("Email", {exact:true}).fill(email);
    await p.getByLabel("Mật khẩu", {exact:true}).fill(password);
    await p.getByRole("button", {name:"Đăng nhập", exact:true}).click();
    await p.waitForURL(front + next);
    return {c,p};
  }
  const adminToken = (await api("auth/login","POST",{email:"admin@staynest.vn",password:"Password123!"})).accessToken;
  try {
    const {c:adminContext,p:admin} = await session("admin@staynest.vn","Password123!","/admin/users");
    await admin.getByRole("button",{name:"Tạo người dùng",exact:true}).click();
    await admin.getByLabel(/^Họ và tên/).fill("Khách nghiệm thu");
    await admin.getByLabel(/^Email/).last().fill(email);
    await admin.getByLabel(/^Mật khẩu ban đầu/).fill("PassFixture123!");
    await admin.getByRole("button",{name:"Lưu thông tin",exact:true}).click();
    await admin.getByRole("status").filter({hasText:"Đã tạo"}).waitFor();
    const row = admin.getByRole("row").filter({hasText:email});
    for (let attempt=0; attempt<50 && !(await row.count()); attempt++) {
      const next = admin.getByRole("button", {name:"Trang sau",exact:true});
      assert(await next.isEnabled(), "Created user must be present in paginated list");
      const changed=admin.waitForResponse(r=>r.url().includes("/api/v1/admin/users?") && r.request().method()==="GET");
      await next.click(); await changed;
      await admin.locator("table").waitFor();
    }
    for (const state of ["LOCKED","ACTIVE"]) {
      await row.getByRole("button",{name:"Đổi trạng thái",exact:true}).click();
      await admin.getByLabel(/^Trạng thái mới/).selectOption(state);
      await admin.getByRole("button",{name:"Lưu thông tin",exact:true}).click();
      await admin.getByLabel(/^Trạng thái mới/).waitFor({state:"detached"});
    }
    for (const role of ["ADMIN","GUEST"]) {
      await row.getByRole("button",{name:"Đổi quyền",exact:true}).click();
      await admin.getByLabel(/^Quyền mới/).selectOption(role);
      await admin.getByRole("button",{name:"Lưu thông tin",exact:true}).click();
      await admin.getByLabel(/^Quyền mới/).waitFor({state:"detached"});
    }
    const created = (await api("admin/users?size=50","GET",undefined,adminToken)).content.find(u => u.email === email);
    assert.equal(created.status,"ACTIVE"); assert.equal(created.role,"GUEST");
    checks.push("Real Admin UI create, lock/unlock and role changes; API verifies disposable user");
    await admin.screenshot({path:path.join(out,"users.png"),fullPage:true});
    await admin.goto(front+"/admin/promotions");
    await admin.getByRole("button",{name:"Tạo mã giảm giá",exact:true}).click();
    await admin.getByLabel(/^Mã giảm giá/).fill(code.toLowerCase());
    await admin.getByLabel(/^Giá trị giảm/).fill("10");
    await admin.getByRole("button",{name:"Lưu thông tin",exact:true}).click();
    await admin.getByRole("status").filter({hasText:"Đã lưu"}).waitFor();
    const coupon = (await api("promotions?size=50","GET",undefined,adminToken)).content.find(p=>p.code===code);
    assert.ok(coupon); assert.equal(coupon.usedCount,0);
    checks.push("Real Admin UI creates active 10% promotion and normalizes code");
    await admin.screenshot({path:path.join(out,"promotions.png"),fullPage:true});
    await adminContext.close();
    const {c,p} = await session(email,"PassFixture123!","/account");
    await p.getByLabel("Họ và tên",{exact:true}).fill("Khách nghiệm thu cập nhật");
    await p.getByRole("button",{name:"Lưu thay đổi",exact:true}).click();
    await p.getByRole("status").filter({hasText:"Đã lưu thông tin"}).waitFor();
    const token = (await api("auth/login","POST",{email,password:"PassFixture123!"})).accessToken;
    assert.equal((await api("auth/me","GET",undefined,token)).fullName,"Khách nghiệm thu cập nhật");
    await p.setViewportSize({width:390,height:844});
    assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth <= innerWidth),true);
    await p.screenshot({path:path.join(out,"account-mobile.png"),fullPage:true});
    checks.push("Real Guest profile update persists, mobile layout fits 390px");
    await p.setViewportSize({width:1440,height:1000});
    const q = new URLSearchParams({propertyId:String(fixture.propertyId),roomTypeId:String(fixture.roomTypeId),ratePlanId:String(fixture.ratePlanId),checkIn:fixture.checkInDate,checkOut:fixture.checkOutDate,adults:"2",children:"0",rooms:"1",draft:String(stamp)});
    await p.goto(front+"/checkout?"+q);
    await p.getByLabel("Số điện thoại",{exact:true}).fill("0900000000");
    await p.locator('[name="promotionCode"]').fill(code.toLowerCase());
    await p.getByRole("button",{name:"Tạo đơn & xem tổng tiền",exact:true}).click();
    await p.waitForURL(/\/bookings\/\d+$/);
    bookingId = Number(p.url().split("/").at(-1));
    const booking = await api(`bookings/${bookingId}`,"GET",undefined,token);
    assert.equal(Number(booking.totalPrice),9000);
    await p.screenshot({path:path.join(out,"booking-coupon.png"),fullPage:true});
    checks.push("Real Guest checkout applies promotion; server total is 9000 VND from 10000 VND");
    await p.getByRole("button",{name:"Yêu cầu hủy đơn",exact:true}).click();
    await p.getByLabel("Lý do hủy",{exact:true}).fill("Kết thúc nghiệm thu frontend trên DB cô lập");
    await p.getByRole("button",{name:"Xác nhận hủy đơn",exact:true}).click();
    await p.getByRole("status").filter({hasText:"Đã hủy"}).waitFor().catch(async()=>{
      await p.getByText("Đã hủy",{exact:true}).first().waitFor();
    });
    assert.equal((await api(`bookings/${bookingId}`,"GET",undefined,token)).status,"CANCELLED");
    assert.equal((await api(`promotions/${coupon.id}`,"GET",undefined,adminToken)).usedCount,0);
    checks.push("Real cancellation releases promotion usage; no gateway payment initiated");
    await p.goto(front+"/admin/users");
    await p.waitForURL("**/admin/login?next=*");
    await p.getByRole("heading",{name:"Đăng nhập quản trị"}).waitFor();
    checks.push("Real Guest session cannot open Admin management");
    await c.close();
    const {c:pc,p:pp} = await session("partner@staynest.vn","Password123!","/partner");
    await pp.getByRole("heading").first().waitFor();
    await pp.goto(front+"/admin/promotions");
    await pp.waitForURL("**/admin/login?next=*");
    await pp.getByRole("heading",{name:"Đăng nhập quản trị"}).waitFor();
    checks.push("Real Partner portal loads and refuses Admin promotions");
    await pc.close();
    assert.deepEqual(errors,[]);
    fs.writeFileSync(path.join(out,"report.json"),JSON.stringify({stage:"PASS",checks,bookingId,email,code,limitations:["Avatar storage integration not tested; object storage is not running"],pageErrors:errors},null,2));
    fs.rmSync(path.join(out,"failure.txt"), {force:true});
    fs.rmSync(path.join(out,"failure.png"), {force:true});
    console.log(JSON.stringify({stage:"PASS",checks},null,2));
  } catch(e) {
    fs.writeFileSync(path.join(out,"failure.txt"),String(e.stack));
    for(const c of browser.contexts()) for(const p of c.pages()) await p.screenshot({path:path.join(out,"failure.png"),fullPage:true}).catch(()=>{});
    throw e;
  } finally { await browser.close(); }
})().catch(e=>{console.error(e);process.exitCode=1;});
