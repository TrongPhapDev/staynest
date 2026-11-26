                                                                                                     
const fs = require('node:fs');
const path = require('node:path');
const base = process.env.STAYNEST_SEED_URL || 'http://127.0.0.1:8080';
const url = new URL(base);
if (!['127.0.0.1', 'localhost'].includes(url.hostname) || !['8080', '8081', '18080'].includes(url.port) || url.protocol !== 'http:') throw new Error('Demo seed is restricted to the known local backends.');
const adminEmail = process.env.STAYNEST_SEED_ADMIN_EMAIL;
const adminPassword = process.env.STAYNEST_SEED_ADMIN_PASSWORD;
const planOnly = process.argv.includes('--plan');
if (!planOnly && (!adminEmail || !adminPassword)) throw new Error('Set STAYNEST_SEED_ADMIN_EMAIL and STAYNEST_SEED_ADMIN_PASSWORD; credentials are never saved in the manifest.');
const password = 'DemoPass123!';
const directory = path.resolve(__dirname, '../target/demo-seed');
if (!planOnly) fs.mkdirSync(directory, {recursive:true});
const manifestPath = path.join(directory, `manifest-${url.port}.json`);
const state = !planOnly && fs.existsSync(manifestPath) ? JSON.parse(fs.readFileSync(manifestPath,'utf8')) : {version:1,base,ids:{},properties:[],bookings:[]};
if (state.base !== base || state.version !== 1) throw new Error('Seed manifest belongs to another dataset or URL.');
const save=()=>fs.writeFileSync(manifestPath,JSON.stringify(state,null,2));
const today = new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Ho_Chi_Minh',year:'numeric',month:'2-digit',day:'2-digit'}).format(new Date());
const date = offset => new Date(Date.parse(today)+offset*86400000).toISOString().slice(0,10);

class ApiError extends Error {constructor(status,message){super(message);this.status=status;}}
async function api(endpoint,{method='GET',body,token,key}={}){
  const response=await fetch(`${base}/api/v1/${endpoint}`,{method,headers:{...(body===undefined?{}:{'Content-Type':'application/json'}),...(token?{Authorization:`Bearer ${token}`} :{}),...(key?{'Idempotency-Key':key}:{})},body:body===undefined?undefined:JSON.stringify(body),signal:AbortSignal.timeout(30000)});
  const result=await response.json();if(!response.ok)throw new ApiError(response.status,`${method} ${endpoint}: ${result.message}`);return result.data;
}
async function all(endpoint,token){const content=[];for(let page=0;page<1000;page++){const separator=endpoint.includes('?')?'&':'?';const result=await api(`${endpoint}${separator}page=${page}&size=50`,{token});content.push(...result.content);if(page+1>=result.meta.totalPages)return content;}throw new Error('Unexpected catalog size; stopped before unbounded requests.');}
async function login(email,secret=password,portal="guest"){return api(`auth/${portal}/login`,{method:'POST',body:{email,password:secret}});}
async function account(email,fullName){try{await api('auth/guest/register',{method:'POST',body:{email,fullName,password}});}catch(error){if(error.status!==409)throw error;}const result=await login(email);if(result.user.role==='ADMIN')throw new Error(`Refusing to reuse ADMIN account ${email} as demo Guest/Partner`);return result;}
function cleanLabel(value){return value.replace(/ *\[demo\] */gi,' ').trim();}
function find(rows,key,name){return rows.find(row=>row.id===state.ids[key] && cleanLabel(row.name)===cleanLabel(name)) || rows.find(row=>cleanLabel(row.name)===cleanLabel(name));}

const properties = [
  {key:'dalat-pine',name:'Thông Xanh Retreat',city:'Đà Lạt',type:'HOTEL',stars:3,lat:11.9416,lng:108.4383,base:450000,host:0,area:'Khu đồi thông'},
  {key:'dalat-home',name:'Nhà Bên Dốc Homestay',city:'Đà Lạt',type:'HOMESTAY',stars:null,lat:11.9541,lng:108.4419,base:280000,host:1,area:'Khu phố dốc',limited:true},
  {key:'danang-sea',name:'Biển Sáng Hotel',city:'Đà Nẵng',type:'HOTEL',stars:4,lat:16.0561,lng:108.2463,base:650000,host:0,area:'Khu ven biển'},
  {key:'danang-resort',name:'Mây Trắng Resort',city:'Đà Nẵng',type:'RESORT',stars:5,lat:16.0092,lng:108.2628,base:1600000,host:1,area:'Khu nghỉ dưỡng'},
  {key:'hanoi-old',name:'Phố Nhỏ Boutique',city:'Hà Nội',type:'HOTEL',stars:3,lat:21.0352,lng:105.8502,base:520000,host:0,area:'Khu phố cổ'},
  {key:'hanoi-home',name:'Góc Hồ Homestay',city:'Hà Nội',type:'HOMESTAY',stars:null,lat:21.0582,lng:105.8243,base:380000,host:1,area:'Khu ven hồ'},
  {key:'hcm-city',name:'Sài Gòn City Stay',city:'Hồ Chí Minh',type:'HOTEL',stars:4,lat:10.7761,lng:106.7008,base:720000,host:0,area:'Khu trung tâm'},
  {key:'hcm-garden',name:'Vườn Trong Phố',city:'Hồ Chí Minh',type:'HOMESTAY',stars:null,lat:10.7931,lng:106.6882,base:350000,host:1,area:'Khu vườn yên tĩnh'},
  {key:'vungtau-blue',name:'Sóng Xanh Villa',city:'Vũng Tàu',type:'VILLA',stars:null,lat:10.3372,lng:107.0918,base:1200000,host:0,area:'Khu biệt thự ven biển'},
  {key:'vungtau-sunset',name:'Nắng Chiều Hotel',city:'Vũng Tàu',type:'HOTEL',stars:3,lat:10.3452,lng:107.0841,base:480000,host:1,area:'Khu gần bờ biển'},
  {key:'dalat-veranda',name:'Hiên Đồi Guesthouse',city:'Đà Lạt',type:'HOMESTAY',stars:null,lat:11.939,lng:108.425,base:390000,host:0,area:'Khu đồi phía tây'},
  {key:'dalat-studio',name:'Sương Mai Suites',city:'Đà Lạt',type:'HOMESTAY',stars:null,lat:11.96,lng:108.447,base:890000,host:1,area:'Khu dân cư phía bắc'},
  {key:'nhatrang-studio',name:'Căn hộ Vịnh Sớm',city:'Nha Trang',type:'HOMESTAY',stars:null,lat:12.242,lng:109.195,base:770000,host:0,area:'Khu ven vịnh',limited:true},
  {key:'phuquoc-garden',name:'Vườn Sim Retreat',city:'Phú Quốc',type:'RESORT',stars:4,lat:10.17,lng:103.98,base:1340000,host:1,area:'Khu vườn gần biển'},
  {key:'dalat-free',name:'Trải Nghiệm Miễn Phí — Test Booking 0đ',city:'Đà Lạt',type:'HOMESTAY',stars:null,lat:11.945,lng:108.445,base:300000,host:0,area:'Khu thử nghiệm',free:true},
];

if (new Set(properties.map(row => row.key)).size !== properties.length ||
  new Set(properties.map(row => row.name)).size !== properties.length) {
  throw new Error('Demo property keys and names must be unique.');
}
if (planOnly) {
  console.log(JSON.stringify({ properties: properties.length, byCity: Object.groupBy(properties, row => row.city) }, null, 2));
  process.exit(0);
}

(async()=>{
  const admin=await login(adminEmail,adminPassword,"admin");if(admin.user.role!=='ADMIN')throw new Error('Provided account is not ADMIN.');
  const adminToken=admin.accessToken;
  const hosts=[];
  const partnerList=await all('admin/partners',adminToken);
  for(const [email,name,company] of [['demo.host@example.test','Chủ Cơ Sở Demo A','[DEMO] Nhóm Chỗ Nghỉ A'],['demo.host2@example.test','Chủ Cơ Sở Demo B','[DEMO] Nhóm Chỗ Nghỉ B']]){
    let partner=partnerList.find(row=>cleanLabel(row.companyName)===cleanLabel(company));
    if(!partner){const owner=await account(email,name);partner=await api('admin/partners',{method:'POST',body:{userId:owner.user.id,companyName:cleanLabel(company)},token:adminToken});partner=await api(`admin/partners/${partner.id}`,{method:'PATCH',body:{status:'ACTIVE'},token:adminToken});}
    if(partner.status!=='ACTIVE')throw new Error(`${email} has ${partner.status} Partner profile; seed will not overwrite a manual status change.`);
    const owner=await login(email,password,"partner");hosts.push({...owner,partner});
  }
  const guest=await account('demo.guest@example.test','Khách Du Lịch Demo');
  if(guest.user.role!=='GUEST')throw new Error('Demo guest email is already used by another role.');
  const guest2=await account('demo.guest2@example.test','Khách Thứ Hai Demo');
  if(guest2.user.role!=='GUEST')throw new Error('Second guest email is already used by another role.');
  const existingPolicies=await all('admin/cancellation-policies',adminToken);
  const policies=[];
  for(const [key,name,hours,penalty] of [['flex','[DEMO] Linh hoạt — miễn phí trước 24 giờ',24,50],['nonref','[DEMO] Tiết kiệm — không hoàn tiền',0,100]]){
    let policy=find(existingPolicies,`policy:${key}`,name);
    if(!policy){policy=await api('admin/cancellation-policies',{method:'POST',body:{name:cleanLabel(name),freeCancelBeforeHours:hours,penaltyPercent:penalty,status:'ACTIVE'},token:adminToken});existingPolicies.push(policy);}
    if(policy.status!=='ACTIVE')throw new Error('Demo policy is inactive; refusing to silently reactivate.');
    policies.push(policy);state.ids[`policy:${key}`]=policy.id;save();
  }
  const catalogs=await Promise.all(hosts.map(host=>all('partner/properties/mine',host.accessToken)));
  const seeded=[];
  for(const spec of properties){
    const host=hosts[spec.host],name=spec.name,propertyKey=`property:${spec.key}`;
    let property=find(catalogs[spec.host],propertyKey,name);
    if(!property){property=await api('partner/properties',{method:'POST',token:host.accessToken,body:{name,propertyType:spec.type,starRating:spec.stars,city:spec.city,address:`Địa chỉ dữ liệu mẫu — ${spec.area}, ${spec.city} (không phải cơ sở có thật)`,latitude:spec.lat,longitude:spec.lng,description:`Chỗ nghỉ hư cấu để thử StayNest. ${spec.free?'Gói giá 0đ dành riêng cho thử xác nhận đơn không qua cổng thanh toán.':spec.limited?'Chỉ mở 1 phòng mỗi loại mỗi đêm, phù hợp thử trường hợp hết phòng.':'Có phòng đôi và phòng gia đình, giá cuối tuần thay đổi theo ngày.'} Thông tin, địa chỉ và giá đều là dữ liệu demo.`}});catalogs[spec.host].push(property);}
    if (property.status === 'PENDING') {await api(`admin/properties/${property.id}/approve`,{method:'POST',token:adminToken});property.status='ACTIVE';}
    state.ids[propertyKey]=property.id;save();
    const existingRooms=await all(`partner/room-types/mine?propertyId=${property.id}`,host.accessToken);const roomRecords=[];
    for(const [kind,roomName,adults,children,price]of [['double','Phòng đôi',2,1,spec.base],['family','Phòng gia đình',4,2,spec.base*2]]){
      const roomKey=`room:${spec.key}:${kind}`;let room=find(existingRooms,roomKey,roomName);
      if(!room){room=await api('partner/room-types',{method:'POST',token:host.accessToken,body:{propertyId:property.id,name:roomName,description:'Phòng demo; chưa có ảnh thật trong module File/RoomImage.',maxAdults:adults,maxChildren:children,basePrice:price,status:'ACTIVE'}});}
      state.ids[roomKey]=room.id;save();
      const plans=await all(`partner/rate-plans/mine?roomTypeId=${room.id}`,host.accessToken);const rateRecords=[];
      for(const [kindRate,title,refundable,modifier,index]of [['flex',spec.free?'Gói demo miễn phí 0đ':'Gói linh hoạt',true,spec.free?-100:0,0],['saving','Gói tiết kiệm không hoàn tiền',false,-10,1]]){
        const rateKey=`rate:${spec.key}:${kind}:${kindRate}`;let rate=find(plans,rateKey,title);
        if(!rate){rate=await api('partner/rate-plans',{method:'POST',token:host.accessToken,body:{roomTypeId:room.id,cancellationPolicyId:policies[index].id,name:title,isRefundable:refundable,priceModifierPercent:modifier,status:'ACTIVE'}});}
        state.ids[rateKey]=rate.id;rateRecords.push(rate);save();
      }
      const stock=await api(`partner/availability/mine?${new URLSearchParams({roomTypeId:String(room.id),from:date(0),to:date(45)})}`,{token:host.accessToken});const existingDays=new Set(stock.map(row=>row.stayDate));
      const missing=Array.from({length:45},(_,offset)=>{const day=date(offset);const weekday=new Date(day+'T12:00:00Z').getUTCDay();return {stayDate:day,totalRooms:spec.limited?1:kind==='family'?4:8,priceOverride:weekday===5||weekday===6?Math.round(price*1.25):null,expectedVersion:null};}).filter(row=>!existingDays.has(row.stayDate));
      if(missing.length)await api('partner/availability/bulk',{method:'PUT',token:host.accessToken,body:{roomTypeId:room.id,items:missing}});
      roomRecords.push({id:room.id,name:room.name,basePrice:room.basePrice,rates:rateRecords.map(rate=>({id:rate.id,name:rate.name}))});
    }
    seeded.push({key:spec.key,id:property.id,name:property.name,city:spec.city,status:property.status,ownerEmail:host.user.email,rooms:roomRecords});state.properties=seeded;state.from=date(0);state.toExclusive=date(45);save();
    console.log(`Seeded ${seeded.length}/${properties.length}: ${spec.city} — ${name}`);
  }
                                                                                                   
  const pendingName='Hồ sơ chờ duyệt — Chủ cơ sở B';
  let pending=find(catalogs[1],'property:pending',pendingName);
  if(!pending)pending=await api('partner/properties',{method:'POST',token:hosts[1].accessToken,body:{name:pendingName,propertyType:'HOMESTAY',city:'Đà Lạt',address:'Địa chỉ mẫu chờ quản trị viên kiểm tra',description:'Hồ sơ demo để thử duyệt hoặc từ chối, chưa hiển thị public.'}});
  state.ids['property:pending']=pending.id;save();
  const samples=[{kind:'pending',property:seeded.find(row=>row.key==='dalat-pine'),checkIn:date(1),checkOut:date(3)},{kind:'cancelled',property:seeded.find(row=>row.key==='danang-sea'),checkIn:date(4),checkOut:date(6)},{kind:'confirmed-free',property:seeded.find(row=>row.key==='dalat-free'),checkIn:date(1),checkOut:date(2)}];
  const booked=[];
  for(const sample of samples){const room=sample.property.rooms[0],rate=room.rates[0];const key=`demo-v1-${sample.kind}-${today}`;
    const booking=await api('guest/bookings',{method:'POST',token:guest.accessToken,key,body:{propertyId:sample.property.id,roomTypeId:room.id,ratePlanId:rate.id,quantity:1,adults:2,children:0,checkInDate:sample.checkIn,checkOutDate:sample.checkOut,contactName:'Khách Du Lịch Demo',contactEmail:guest.user.email,contactPhone:'0900000000'}});
    if(sample.kind==='cancelled'&&['PENDING','CONFIRMED'].includes(booking.status))await api(`guest/bookings/${booking.id}/cancel`,{method:'POST',token:guest.accessToken,body:{reason:'Đơn demo để thử màn hình lịch sử hủy'}});
    const current=await api(`guest/bookings/${booking.id}`,{token:guest.accessToken});booked.push({id:current.id,status:current.status,totalPrice:current.totalPrice,kind:sample.kind});state.bookings=booked;save();
  }
                                                                             
  const searches=[];
  for(const city of new Set(properties.map(spec => spec.city))){const result=await api(`public/properties/search?${new URLSearchParams({city,checkIn:date(1),checkOut:date(3),adults:'2',children:'0',rooms:'1'})}`);if(!result.content.some(row=>seeded.some(property=>property.id===row.id)))throw new Error(`No demo search results for ${city}`);searches.push({city,total:result.meta.totalElements});}
  state.accounts={admin:admin.user.email,guest:guest.user.email,guest2:guest2.user.email,hosts:hosts.map(host=>host.user.email)};state.searches=searches;state.updatedAt=new Date().toISOString();save();
  console.log(JSON.stringify({status:'PASS',base,publicProperties:seeded.length,roomTypes:seeded.reduce((sum,row)=>sum+row.rooms.length,0),ratePlans:seeded.reduce((sum,row)=>sum+row.rooms.reduce((n,room)=>n+room.rates.length,0),0),inventoryNights:45,from:state.from,toExclusive:state.toExclusive,pendingPropertyId:pending.id,bookings:booked,searches,manifest:manifestPath},null,2));
})().catch(error=>{save();console.error(error.message);process.exitCode=1;});

