const { fixtureContext, fixturePage, canonicalFixturePath } = require("./support/fixture-context.cts");
const {chromium}:typeof import("playwright")=require("playwright");
const assert=require("node:assert/strict"),fs=require("node:fs"),path=require("node:path");
const base=process.env.FRONTEND_TEST_URL||((process.env.FRONTEND_TEST_URL || "http://127.0.0.1:13006"));
const out=path.resolve(__dirname,"../test-results/button-alignment");fs.mkdirSync(out,{recursive:true});
(async()=>{const browser=await chromium.launch({channel:"chrome",headless:true});try{
const p=await fixturePage(browser, );const errors:string[]=[];p.on("pageerror",e=>errors.push(e.message));
const date=(n:number)=>new Date(Date.now()+86400000*n).toISOString().slice(0,10);
const trip=new URLSearchParams({city:"Đà Nẵng",checkIn:date(1),checkOut:date(2),adults:"2",children:"0",rooms:"1",propertyType:"HOTEL"});
const meta={page:0,pageSize:10,totalElements:1,totalPages:1};
const property={id:7,name:"Chỗ nghỉ kiểm tra",city:"Đà Nẵng",address:"Đường ven biển",description:"Thông tin chỗ nghỉ",propertyType:"HOTEL",starRating:3,latitude:16.05,longitude:108.24};
const room={id:11,propertyId:7,name:"Phòng đôi",description:"Thông tin phòng",maxAdults:2,maxChildren:1,basePrice:500000};
await p.route("**/api/v1/auth/*/refresh",r=>r.fulfill({status:401,json:{message:"Guest fixture"}}));
await p.route("**/api/search?**",r=>r.fulfill({json:{data:{meta,content:[{...property,primaryImageUrl:null,totalPrice:500000,nights:1,quantity:1,roomTypeId:11,ratePlanId:21,minRoomsAvailable:3}]}}}));
await p.route("**/api/properties/7?**",r=>r.fulfill({json:{property,rooms:{meta,content:[room]}}}));
const rows:any[]=[];
async function inspect(label:string){
 const metrics=await p.locator('.blue-button,.outline-button,.danger-button,.white-button,.search-submit,.filter-chips button,.stepper button,.dialog-close,.pagination button').evaluateAll(elements=>elements.filter(e=>e.getBoundingClientRect().width>0).map(el=>{const style=getComputedStyle(el),rect=el.getBoundingClientRect();const icons=Array.from(el.querySelectorAll(':scope > svg')).map(svg=>{const b=(svg as Element).getBoundingClientRect();return Math.abs((b.top+b.bottom)/2-(rect.top+rect.bottom)/2)});return {text:el.textContent?.trim(),display:style.display,align:style.alignItems,justify:style.justifyContent,height:rect.height,width:rect.width,scrollWidth:el.scrollWidth,clientWidth:el.clientWidth,icons}}));
 assert(metrics.length>0,label);
 for(const m of metrics){assert.equal(m.align,'center',label+': '+m.text);assert.equal(m.justify,'center',label+': '+m.text);assert(m.scrollWidth<=m.clientWidth+1,label+' clipped: '+m.text);for(const delta of m.icons)assert(delta<=1.1,label+' icon offset: '+m.text)}
 assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),label+' page overflow');
 rows.push({label,controls:metrics.length});
}
for(const width of [390,768,1440]){
 await p.setViewportSize({width,height:1000});
 await p.goto(base);await p.getByRole('heading',{name:'Khám phá chỗ nghỉ theo điểm đến'}).waitFor();await inspect('home-'+width);
 await p.locator('.guest-trigger').click();await inspect('guest-'+width);await p.getByRole('button',{name:'Xong',exact:true}).click();
 await p.goto(base+'/search?'+trip);await p.getByRole('heading',{name:/^Chỗ nghỉ kiểm tra/}).waitFor();await inspect('search-'+width);
 await p.screenshot({path:path.join(out,'search-'+width+'.png'),fullPage:true});
 await p.goto(base+'/properties/7?'+trip);await p.getByRole('heading',{name:/^Chỗ nghỉ kiểm tra/}).waitFor();await inspect('property-'+width);
 await p.getByRole('button',{name:'Xem chi tiết loại phòng',exact:true}).click();await inspect('dialog-'+width);await p.getByRole('button',{name:'Đóng Phòng đôi',exact:true}).click();
 await p.goto(base+'/login');await p.getByRole('button',{name:'Đăng nhập',exact:true}).waitFor();await inspect('login-'+width);
}
await p.route("**/api/v1/**",route=>{
 const ep=canonicalFixturePath(new URL(route.request().url()).pathname);let data:any={};
 if(ep.endsWith("auth/refresh"))data={accessToken:"fixture",user:{id:1,role:"GUEST",fullName:"Khách kiểm tra",email:"guest@example.test"},expiresIn:900};
 else if(ep.endsWith("public/properties/7"))data=property;
 else if(ep.endsWith("room-types/11"))data=room;
 else if(ep.endsWith("rate-plans/21"))data={id:21,roomTypeId:11,name:"Gói linh hoạt",isRefundable:true,referenceNightlyPrice:500000,cancellationPolicy:{name:"Linh hoạt",freeCancelBeforeHours:24,penaltyPercent:50}};
 else if(ep.endsWith("bookings/6"))data={id:6,status:"PENDING",totalPrice:500000};
 else data={bookingId:6,acceptedPaymentId:null,attempts:{meta,content:[]}};
 return route.fulfill({json:{data}});
});
for(const width of [390,768,1440]){
 await p.setViewportSize({width,height:1000});
 await p.goto(base+"/checkout?"+trip+"&propertyId=7&roomTypeId=11&ratePlanId=21");
 await p.getByRole('heading',{name:/^Chỗ nghỉ kiểm tra/}).waitFor();await inspect('checkout-'+width);
 await p.screenshot({path:path.join(out,'checkout-'+width+'.png'),fullPage:true});
 await p.goto(base+"/payment/return?bookingId=6");
 await p.getByRole('heading',{name:'Đang chờ xác nhận thanh toán',exact:true}).waitFor();await inspect('payment-return-'+width);
}
assert.deepEqual(errors,[]);fs.writeFileSync(path.join(out,'report.json'),JSON.stringify({status:'PASS',rows},null,2));console.log('PASS: '+rows.length+' page/state/viewport checks; centered content/icons; no clipping or page overflow');
}finally{await browser.close()}})().catch(e=>{console.error(e);process.exitCode=1});
