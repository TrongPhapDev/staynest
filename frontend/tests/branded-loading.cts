const { fixtureContext, fixturePage, canonicalFixturePath } = require("./support/fixture-context.cts");
const {chromium}:typeof import("playwright")=require("playwright");
const assert=require("node:assert/strict"),fs=require("node:fs"),path=require("node:path");
const base=process.env.FRONTEND_TEST_URL||((process.env.FRONTEND_TEST_URL || "http://127.0.0.1:13006")),out=path.resolve(__dirname,"../test-results/branded-loading");fs.mkdirSync(out,{recursive:true});
(async()=>{const browser=await chromium.launch({channel:"chrome",headless:true});try{const page=await fixturePage(browser, {viewport:{width:1440,height:1000}});const errors:string[]=[];page.on('pageerror',e=>errors.push(e.message));let hold=true,fail=false;const gates:Array<()=>void>=[];
await page.route('**/api/v1/auth/*/refresh',r=>r.fulfill({status:401,json:{message:'Guest fixture'}}));
await page.route('**/api/search?**',async r=>{if(hold)await new Promise<void>(resolve=>gates.push(resolve));if(fail)return r.fulfill({status:503,json:{message:'Chưa kết nối được dịch vụ'}});return r.fulfill({json:{data:{meta:{page:0,totalElements:1,totalPages:1},content:[{id:7,name:'Chỗ nghỉ đang tìm',primaryImageUrl:null,roomTypeId:11,ratePlanId:21,totalPrice:500000,nights:1,quantity:1}]}}})});
const date=(n:number)=>new Date(Date.now()+n*86400000).toISOString().slice(0,10);const query=new URLSearchParams({city:'Đà Lạt',checkIn:date(1),checkOut:date(2),adults:'2',children:'0',rooms:'1'});
await page.goto(base+'/search?'+query);const modal=page.getByRole('dialog',{name:'Chuyến đi của bạn đang thành hình'});await modal.waitFor();assert.equal(await page.locator('.brand-dots').count(),0);
for(const width of [1440,768,390]){await page.setViewportSize({width,height:900});const bounds=await modal.boundingBox();assert(bounds && bounds.x>=0 && bounds.x+bounds.width<=width+1);await page.screenshot({path:path.join(out,'loading-'+width+'.png')});}
await page.emulateMedia({reducedMotion:'reduce'});assert.equal(await page.locator('.stay-search-loading-line span').evaluate(el=>getComputedStyle(el).animationName),'none');await page.emulateMedia({reducedMotion:'no-preference'});
gates.shift()!();await page.getByRole('heading',{name:'Chỗ nghỉ đang tìm',exact:true}).waitFor();assert.equal(await modal.isVisible(),false);
fail=true;await page.reload();await modal.waitFor();gates.shift()!();await page.getByRole('heading',{name:'Chưa thể tải kết quả'}).waitFor();assert.equal(await modal.isVisible(),false);
fail=false;await page.reload();await modal.waitFor();await page.keyboard.press('Escape');assert.equal(await modal.isVisible(),false);assert.equal(gates.length,1);gates.shift()!();await page.getByRole('heading',{name:'Chỗ nghỉ đang tìm',exact:true}).waitFor();
await page.reload();await modal.waitFor();await page.getByRole('button',{name:'Tiếp tục chỉnh tìm kiếm',exact:true}).click();assert.equal(await modal.isVisible(),false);gates.shift()!();await page.getByRole('heading',{name:'Chỗ nghỉ đang tìm',exact:true}).waitFor();
hold=false;await page.reload();await page.getByRole('heading',{name:'Chỗ nghỉ đang tìm',exact:true}).waitFor();await page.waitForTimeout(450);assert.equal(await page.locator('.stay-search-loading[open]').count(),0);assert.deepEqual(errors,[]);
console.log('PASS: responsive loading1440/768/390, reduced motion, success/error dismissal, Escape and button preserve fetch, fast responses avoid overlay, logo dots removed');
}finally{await browser.close()}})().catch(e=>{console.error(e);process.exitCode=1});
