const { fixtureContext, fixturePage, canonicalFixturePath } = require("./support/fixture-context.cts");
const { chromium }: typeof import("playwright") = require("playwright");
const assert = require("node:assert/strict");
(async () => {
  const browser = await chromium.launch({channel:"chrome", headless:true});
  try {
    const page = await fixturePage(browser, );
    await page.clock.install();
    let reads = 0, confirms = true;
    const booking = {id:6,status:"PENDING",totalPrice:1260000};
    await page.route("**/api/v1/**", route => {
      const ep = canonicalFixturePath(new URL(route.request().url()).pathname);
      let data: unknown;
      if (ep.endsWith("auth/refresh")) data = {accessToken:"fixture", user:{id:1,role:"GUEST",fullName:"Test"},expiresIn:900};
      else if(ep.endsWith("bookings/6")) { reads++; data={...booking,status:confirms && reads>=8 ? "CONFIRMED":"PENDING"}; }
      else data={bookingId:6,acceptedPaymentId:confirms && reads>=8?2:null,attempts:{content:[],meta:{page:0,totalPages:0}}};
      return route.fulfill({json:{data}});
    });
    const base=process.env.FRONTEND_TEST_URL || ((process.env.FRONTEND_TEST_URL || "http://127.0.0.1:13006"));
    await page.goto(base+"/payment/return?bookingId=6&vnp_ResponseCode=00");
    await page.getByRole("heading",{name:"Đang chờ xác nhận thanh toán"}).waitFor();
    for(let i=0;i<7;i++) {
      const response=page.waitForResponse(r=>new URL(r.url()).pathname.endsWith("bookings/6"));
      await page.clock.runFor(7000); await response;
    }
    await page.getByRole("heading",{name:"Đơn đã xác nhận thanh toán"}).waitFor();
    assert.equal(reads,8);
    await page.clock.runFor(14000); assert.equal(reads,8);
    confirms=false; reads=0;
    await page.reload();
    await page.getByRole("heading",{name:"Đang chờ xác nhận thanh toán"}).waitFor();
    for(let i=0;i<17;i++) {
      const response=page.waitForResponse(r=>new URL(r.url()).pathname.endsWith("bookings/6"));
      await page.clock.runFor(7000); await response;
    }
    await page.getByText(/Đã tạm dừng kiểm tra tự động/).waitFor();
    assert.equal(reads,18);
    await page.clock.runFor(14000); assert.equal(reads,18);
    await page.getByRole("button",{name:"Kiểm tra lại",exact:true}).click();
    await page.getByText(/Tự động kiểm tra trạng thái mỗi 7 giây/).waitFor();
    assert.equal(reads,19);
    console.log("PASS: auto poll past six checks, stop on confirmation, explain two-minute limit, manual retry restarts");
  } finally { await browser.close(); }
})().catch(error=>{console.error(error);process.exitCode=1;});
