const { fixtureContext, fixturePage, canonicalFixturePath } = require("./support/fixture-context.cts");
const {chromium}=require('playwright');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const out='test-results/ui-refresh';fs.mkdirSync(out,{recursive:true});
(async()=>{const browser=await chromium.launch({channel:'chrome',headless:true});const checks=[];try{
for(const role of ['ADMIN','GUEST','PARTNER']){
const context=await fixtureContext(browser, {viewport:{width:1440,height:1000}});
const user={id:1,fullName:'Nguyễn Minh Anh',email:'ui@example.test',role,avatarUrl:null};
await context.route('**/api/**',async route=>{const u=new URL(route.request().url());let data=null;let status=200;
if(u.pathname.includes('/auth/'))data=u.pathname.endsWith('/me')?user:{accessToken:'fixture',user};
else if(u.pathname.includes('admin/stats'))data={grossPaid:1500000,refundsPaid:0,netCollected:1500000,statusAsOf:new Date().toISOString(),bookingCountByStatus:{CONFIRMED:1,PENDING:0}};
else if(u.pathname.includes('bookings'))data={meta:{page:0,pageSize:10,totalPages:1,totalElements:1},content:[{id:42,propertyId:1,status:'CONFIRMED',checkInDate:'2026-11-20',checkOutDate:'2026-11-22',adults:2,children:0,totalPrice:1500000}]};
else if(u.pathname.endsWith('/properties/1'))data={name:'Khách sạn bên biển',city:'Đà Nẵng'};
else if(u.pathname.includes('experience'))data={photos:[]};
else data={meta:{page:0,totalPages:0,totalElements:0,pageSize:10},content:[]};
await route.fulfill({status,contentType:'application/json',body:JSON.stringify({statusCode:status,data,message:'OK'})});});
const page=await context.newPage();const errors=[];page.on('pageerror',e=>errors.push(e.message));
await page.goto(((process.env.FRONTEND_TEST_URL || "http://127.0.0.1:13006"))+(role==='ADMIN'?'/admin':role==='PARTNER'?'/partner/bookings':'/bookings'));
await page.locator(role==='GUEST'?'.guest-trip-list':'.workspace-shell').waitFor();
if(role==='ADMIN'){await page.getByText('Đơn phòng gần đây',{exact:true}).waitFor();assert.equal(await page.locator('.metric-grid .metric').count(),4);await page.getByLabel('Tìm trang quản lý').fill('người dùng');await page.locator('.workspace-search-results').getByRole('link',{name:'Người dùng'}).click();await page.waitForURL('**/admin/users');checks.push('Admin navigation search opens real user management route');await page.goto(((process.env.FRONTEND_TEST_URL || "http://127.0.0.1:13006") + '/admin'));await page.locator('.metric-grid').waitFor();}
if(role==='GUEST'){await page.getByRole('heading',{name:'Khách sạn bên biển'}).waitFor();assert.equal(await page.getByRole('link',{name:'Xem chi tiết đơn',exact:true}).getAttribute('href'),'/bookings/42');await page.getByRole('button',{name:'Đã xác nhận',exact:true}).click();assert.equal(await page.getByRole('button',{name:'Đã xác nhận',exact:true}).getAttribute('aria-pressed'),'true');checks.push('Guest API property title, booking detail link and status filter');}
await page.screenshot({path:`${out}/${role}-desktop.png`,fullPage:true});
await page.setViewportSize({width:390,height:844});
if(role==='ADMIN'){await page.getByLabel('Mở menu quản lý').click();await page.locator('dialog[open]').waitFor();await page.keyboard.press('Escape');assert.equal(await page.locator('dialog[open]').count(),0);checks.push(role+' mobile drawer opens and Escape closes');}
await page.screenshot({path:`${out}/${role}-mobile.png`,fullPage:true});
assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1),role+' horizontal overflow');assert.deepEqual(errors,[]);checks.push(role+' desktop/mobile render without JS errors or horizontal overflow');await context.close();
}fs.writeFileSync(out+'/result.json',JSON.stringify({status:'PASS',checks},null,2));console.log(JSON.stringify({status:'PASS',checks}));}finally{await browser.close();}})().catch(e=>{console.error(e);process.exitCode=1});

