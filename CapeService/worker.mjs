const indexKey="wardrobe/index.json";
const identity=/^[a-f0-9]{64}$/;
const playerName=/^[a-z0-9_]{1,16}$/i;
async function digestCode(value){
 return Array.from(new Uint8Array(await crypto.subtle.digest("SHA-256",new TextEncoder().encode(value))),x=>x.toString(16).padStart(2,"0")).join("");
}
function randomCode(){
 const alphabet="ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
 return Array.from(crypto.getRandomValues(new Uint8Array(20)),x=>alphabet[x%32]).join("").match(/.{5}/g).join("-");
}
async function wardrobe(req,env,url){
 const path=url.pathname,method=req.method;
 const db=env.CAPES;
 if(method==="GET"&&path.startsWith("/v2/image/")){
   const id=path.slice(10);
   if(!uuid.test(id))return reply(400,"id");
   const obj=await db.get("wardrobe/images/"+id);
   return obj?new Response(obj.body,{headers:{"Content-Type":"application/octet-stream","Cache-Control":"public,max-age=86400"}}):reply(404,"missing");
 }
 const read=method==="GET"&&path==="/v2/catalog";
 const wear=method==="PUT"&&path==="/v2/wear";
 const redeem=method==="PUT"&&path==="/v2/redeem";
 if(!read){
   if(req.headers.has("Origin")&&req.headers.get("Origin")!==url.origin)return reply(403,"Origin");
   if(!wear&&!redeem&&!await authorized(req,env.CAPE_ADMIN_KEY))return reply(401,"Проверь ключ владельца");
 }
 const obj=await db.get(indexKey);
 const state=obj?await obj.json():{items:[],players:[]};
 const {items,players}=state;
 const tickets=state.tickets??=[];
 const issued=[];
 const allowed=(c,id)=>!c.allow||c.allow.includes(id)||tickets.some(t=>t.item===c.id&&t.owner===id&&id);
 if(read){
   const viewer=url.searchParams.get("id");
   return Response.json({items:items.map(({allow,...item})=>({...item,personal:!!allow,available:!!allowed({id:item.id,allow},viewer)})),
     players:players.filter(p=>p.item).map(({name,item})=>({name,item}))},{headers:{"Cache-Control":"no-store"}});
 }
 let discarded,issueFor;
 if(wear||redeem){
   const token=req.headers.get("X-Player-Key")||"";
   const name=url.searchParams.get("name")||"";
   let item=url.searchParams.get("item")||"";
   if(!identity.test(token)||!playerName.test(name))return reply(400,"profile");
   const owner=await digestCode(token);
   let ticket;
   if(redeem){
     const raw=(req.headers.get("X-Cape-Code")||"").toUpperCase().replace(/-/g,"");
     if(!/^[A-HJ-NP-Z2-9]{20}$/.test(raw))return reply(400,"invalid");
     const hash=await digestCode(raw);
     ticket=tickets.find(t=>t.hash===hash);
     if(!ticket||ticket.owner)return reply(422,"invalid");
     item=ticket.item;
   }
   const cape=items.find(c=>c.id===item);
   if(redeem){
     if(!cape?.allow||allowed(cape,owner))return reply(412,"already");
     Object.assign(ticket,{owner,name,at:new Date().toISOString()});
   }
   if(item&&(!cape||!allowed(cape,owner)))return reply(403,"locked");
   let p=players.find(p=>p.name.toLowerCase()===name.toLowerCase());
   if(p&&p.owner!==owner)return reply(403,"claimed");
   if(!p){
     if(!item)return reply(200,"ok");
     if(players.length>=1000||players.some(p=>p.owner===owner))return reply(409,"limit");
     p={name,owner,item};players.push(p);
   }else p.item=item;
   p.changed=new Date().toISOString();
 }else if(path==="/v2/issue"&&method==="POST"){
   issueFor=items.find(i=>i.id===url.searchParams.get("id"));
   if(!issueFor?.allow)return reply(400,"Выбери плащ по коду");
 }else if(path==="/v2/report"&&method==="GET"){
   return Response.json({activations:tickets.filter(t=>t.owner).map(({name,item,at})=>({name,item,at})),wearing:players.filter(p=>p.item).map(({name,item,changed})=>({name,item,changed}))},{headers:{"Cache-Control":"no-store"}});
 }else if(path==="/v2/reset"&&method==="DELETE"){
   state.players=players.filter(p=>p.name.toLowerCase()!==url.searchParams.get("name")?.toLowerCase());
 }else if(path==="/v2/item"&&["PUT","DELETE"].includes(method)){
   const id=url.searchParams.get("id");
   let c=items.find(x=>x.id===id);
   if(id&&!c)return reply(404,"Нет плаща");
   if(method==="DELETE"){
     if(!c)return reply(400,"Выбери плащ");
     state.tickets=tickets.filter(t=>t.item!==id);discarded=c.image;items.splice(items.indexOf(c),1);
   }else{
     const title=(url.searchParams.get("title")||"").trim(),description=url.searchParams.get("description")||"";
     const allow=url.searchParams.get("allow")?.trim().split(/[\s,]+/).filter(Boolean)||[];
     if(!title||title.length>40||description.length>140||allow.length>80||!allow.every(x=>identity.test(x)))return reply(400,"Проверь название и коды игроков");
     if(!c){if(items.length>=48)return reply(409,"Максимум 48 плащей");c={id:crypto.randomUUID()};items.push(c)}
     if(url.searchParams.get("replace")==="1"){
       const length=Number(req.headers.get("Content-Length"));
       if(!length||length>MAX)return reply(413,"Размер");
       const data=await req.arrayBuffer();
       if(!valid(data))return reply(400,"Формат");
       discarded=c.image;c.image=crypto.randomUUID();
       await db.put("wardrobe/images/"+c.image,data);
     }
     if(!c.image)return reply(400,"Выбери картинку");
     const locked=url.searchParams.get("access")==="code";
     Object.assign(c,{title,description,allow:locked?(c.allow||[]):allow.length?allow:null});
     if(!c.allow)state.tickets=tickets.filter(t=>t.item!==id||t.owner);
     if(locked)issueFor=c;
   }
   for(const p of players)if(p.item===id&&(method==="DELETE"||!allowed(c,p.owner)))p.item="";
 }else if(path==="/v2/admin"&&method==="GET")return Response.json(items,{headers:{"Cache-Control":"no-store"}});
 else return reply(404,"route");
 if(issueFor){
   const count=Number(url.searchParams.get("count")||0);
   if(!Number.isInteger(count)||count<0||count>50||tickets.length+count>10000)return reply(400,"Проверь количество кодов");
   for(let i=0;i<count;i++){
     const code=randomCode();
     tickets.push({item:issueFor.id,hash:await digestCode(code.replaceAll("-",""))});
     issued.push(code);
   }
 }
 const saved=await db.put(indexKey,JSON.stringify(state),{onlyIf:obj?{etagMatches:obj.etag}:{etagDoesNotMatch:"*"}});
 if(!saved)return reply(409,"Повтори запрос");
 if(discarded)await db.delete("wardrobe/images/"+discarded);
 if(issueFor)return Response.json({issued},{headers:{"Cache-Control":"no-store","X-Item-Id":issueFor.id}});
 return reply(200,"Сохранено");
}
const KEY = "owner/current.ifcape";
const MAX = 2_000_000;
const uuid = /^[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}$/i;
const text = new TextDecoder("utf-8",{fatal:true});
function valid(data){
  if(data.byteLength<60||data.byteLength>MAX)return false;
  const a=new Uint8Array(data), v=new DataView(data);
  const frames=a[5], n=a[6], offset=43+n;
  const scale=Math.sqrt(((a.length-offset)/frames-2)/8192);
  const stride=a[4]===1?40962:2+8192*scale*scale;
  if(v.getUint32(0)!==0x49464350||(a[4]!==1&&(a[4]!==2||!Number.isInteger(scale)||scale<1||scale>8))||frames<1||frames>48||n<1||n>16||
     a.length!==offset+frames*stride)return false;
  try{
    if(!uuid.test(text.decode(a.slice(7,43)))||!/^[a-z0-9_]{1,16}$/i.test(text.decode(a.slice(43,offset))))return false;
  }catch{return false}
  for(let i=offset;i<a.length;i+=stride)if(v.getUint16(i)<50||v.getUint16(i)>10000)return false;
  return true;
}
function reply(status,message){
  return new Response(message,{status,headers:{"Cache-Control":"no-store","Content-Type":"text/plain; charset=utf-8","X-Content-Type-Options":"nosniff"}});
}
async function authorized(req,key){
  if(typeof key!=="string"||key.length<32)return false;
  const digest=s=>crypto.subtle.digest("SHA-256",new TextEncoder().encode(s));
  return crypto.subtle.timingSafeEqual(await digest(req.headers.get("Authorization")||""),await digest("Bearer "+key));
}
export default {
  async fetch(req,env){
    const url=new URL(req.url), path=url.pathname;
    if(req.method==="GET"&&(path==="/"||path==="/admin")){
      const nonce=crypto.randomUUID();
      return new Response(page.replace("NONCE",nonce),{headers:{
        "Content-Type":"text/html; charset=utf-8","Cache-Control":"no-store","Referrer-Policy":"no-referrer",
        "Content-Security-Policy":"default-src 'none'; style-src 'unsafe-inline'; script-src 'nonce-"+nonce+"'; connect-src 'self'; img-src blob:; frame-ancestors 'none'; base-uri 'none'; form-action 'none'"
      }});
    }
    try{
      if(path.startsWith("/v2/"))return await wardrobe(req,env,url); if(path==="/health"&&req.method==="GET"){
        if(!env.CAPES)return Response.json({r2:"missing_binding"},{status:503});
        await env.CAPES.head(KEY);
        return Response.json({r2:"ok",version:4,upload:(env.CAPE_ADMIN_KEY?.length||0)>=32},{headers:{"Cache-Control":"no-store"}});
      }
      if(path!=="/v1/cape")return reply(404,"Not found");
      if(req.method==="GET"){
        const obj=await env.CAPES.get(KEY,{onlyIf:req.headers});
        if(!obj)return new Response(null,{status:204});
        const headers={"ETag":obj.httpEtag,"Cache-Control":"public, max-age=60","Content-Type":"application/octet-stream","X-Content-Type-Options":"nosniff"};
        return new Response(obj.body??null,{status:obj.body?200:304,headers});
      }
      if(!["PUT","DELETE"].includes(req.method))return reply(405,"Method not allowed");
      if(req.headers.has("Origin")&&req.headers.get("Origin")!==url.origin)return reply(403,"Origin");
      if(!await authorized(req,env.CAPE_ADMIN_KEY))return reply(401,"Ключ владельца не задан или неверен");
      if(req.method==="DELETE"){await env.CAPES.delete(KEY);return reply(200,"Плащ удалён");}
      const length=Number(req.headers.get("Content-Length"));
      if(!length||length>MAX)return reply(413,"Недопустимый размер");
      const data=await req.arrayBuffer();
      if(!valid(data)||new Uint8Array(data)[4]!==1)return reply(400,"Неверный формат плаща");
      await env.CAPES.put(KEY,data);
      return reply(200,"Плащ опубликован. Обновление в игре займёт до двух минут.");
    }catch{return reply(503,"Хранилище временно недоступно");}
  }
};

const page=`<!doctype html><html lang="ru"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>InterfaceFlow · Плащ</title>
<style>
*{box-sizing:border-box}body{margin:0;background:#0d1521;color:#ecf4fa;font:16px/1.5 system-ui}main{max-width:930px;margin:5vh auto;padding:26px}h1{margin:6px 0}small,output{color:#73efd0}section{display:flex;flex-wrap:wrap;gap:22px;background:#172539;padding:20px;border-radius:18px}article{flex:1;min-width:210px}canvas{width:100%;height:auto;touch-action:none;cursor:grab;border-radius:14px;background:#09111e;image-rendering:pixelated;border:1px solid #47607a}input,select,button{display:block;width:100%;padding:10px;border-radius:8px;border:1px solid #41546b;background:#101b2b;color:inherit;margin:6px 0 16px;font:inherit}button{background:#73efd0;color:#102233;font-weight:700;cursor:pointer}button+button{color:#ffa491;background:transparent}p{color:#b3c7dc}output{display:block;margin:12px 0}
aside{flex:1.2;min-width:min(100%,290px)}input[type=range]{accent-color:#73efd0;padding:0}article{min-width:min(100%,260px)}#hint{display:block}#library{max-height:260px;overflow:auto}#library button{margin:0}#library button:first-child{background:#172539;color:#ecf4fa}#library button:hover{border-color:#73efd0}#zoomValue{display:inline}section{margin:20px 0}#view{background:radial-gradient(ellipse,#334766,#101a29)}@media(max-width:600px){main{margin:0;padding:12px}}</style><main><small>INTERFACEFLOW / 26.3</small><h1>Гардероб</h1><p id="who"></p>
<label>Ключ владельца<input id="secret" type="password" autocomplete="off" placeholder="CAPE_ADMIN_KEY"></label><button id="refresh">Загрузить список для редактирования</button><select id="catalog"><option value="">＋ Новый плащ</option></select><div id="library"></div><input id="title" maxlength="40" placeholder="Название"><input id="desc" maxlength="140" placeholder="Описание"><label>Доступ<select id="access"><option value="code">По одноразовому коду</option><option value="public">Общий для всех</option></select></label>
<div id="voucher"><label>Сколько кодов выпустить при сохранении (0–50)<input id="count" type="number" min="0" max="50" value="1"></label><button id="issue">Выпустить для выбранного плаща</button></div>
<div id="result" hidden><strong>Сохрани коды сейчас. Повторно показать их нельзя.</strong><textarea style="width:100%;padding:12px" rows="5" readonly id="codes"></textarea><button id="copy">Скопировать все</button></div><section><aside><select id="mode"><option value="cape">Примерка · Плащ</option><option value="wings">Примерка · Элитры</option></select>
<canvas id="view" width="480" height="480"></canvas><small id="hint">Выбери картинку</small>
<label>Поворот модели<input type="range" id="yaw" min="-180" max="180" value="0"></label>
<label hidden id="flight">Раскрытие крыльев<input type="range" id="spread" min="12" max="76" value="16"></label></aside><article>
<label>Плащ или текстура из Blockbench · до 8 МБ<input id="file" type="file" accept="image/png,image/jpeg,image/gif"></label>
<label>Обработка плаща<select id="fit"><option value="cover">Заполнить с обрезкой</option><option value="contain">Вписать целиком</option><option value="stretch">Растянуть</option><option value="atlas">Blockbench · Cape + Elytra</option></select></label>
<small>Для полной развёртки выбери Blockbench. Размер 64×32 или кратный. Для GIF разрешение зависит от числа кадров.</small>
<label>Заменить рисунок крыла · необязательно<input type="file" id="wing" accept="image/png,image/jpeg"></label>
<label>Источник рисунка<select id="sourceWing"><option value="keep">Как в исходной текстуре</option><option value="standard">Стандартные элитры</option><option value="restore">Вернуть исходные элитры</option><option value="cape">Из рисунка плаща</option><option value="atlas">Из элитр Blockbench</option><option value="file">Отдельный файл</option></select></label>
<select id="wingFit"><option value="cover">Заполнить с обрезкой</option><option value="contain">Вписать целиком</option><option value="stretch">Растянуть</option></select>
<div id="cropWing">
<label>Масштаб <output id="zoomValue">100%</output><input type="range" id="zoomWing" min="100" max="400" value="100"></label>
<label>По горизонтали<input type="range" id="xWing" value="50"></label>
<label>По вертикали<input type="range" id="yWing" value="50"></label>
</div>
<small>При обрезке без отдельного файла используется доступная текстура элитр или рисунок плаща. Для сохранённых скинов доступна только опубликованная область.</small>
<button id="clearWing">Вернуть стандартные элитры</button><small>Обе стороны и торцы сохраняются. Отключение рисунка элитр для полной развёртки требует InterfaceFlow Fabric 1.2.0-rc.4.31 или новее.</small>

<button id="put">Опубликовать</button></article></section>
<output id="status" role="status"></output>
<button id="report">Активации и выбранные плащи</button><div id="stats" style="white-space:pre-wrap;overflow-wrap:anywhere"></div><button id="reset">Освободить ник</button><p>Здесь нужен CAPE_ADMIN_KEY. Для личного плаща отправь каждому игроку отдельный код. При переводе в общий доступ неиспользованные коды отменяются. Рисунки видны всем.</p><script nonce="NONCE">
const $=id=>document.getElementById(id),params=new URLSearchParams(location.hash.slice(1));
$("who").textContent="Управление коллекцией • PNG / JPG / GIF";const atlas=document.createElement("canvas"),ac=atlas.getContext("2d",{willReadFrequently:true});
const view=$("view"),ctx=view.getContext("2d");
let frames=[],timer,version=0,base=[],current=0;
function paint(){
 const frame=frames[current]||base[current];
 const wings=$("mode").value==="wings";
 const turn=Number($("yaw").value)*Math.PI/180;
 const C=Math.cos(turn),S=Math.sin(turn);
 ctx.clearRect(0,0,480,480);ctx.imageSmoothingEnabled=false;
 const faces=[];
 function point(x,y,z){return [240+(wings?9:12)*(x*C+z*S),46+12*y+1.2*(z*C-x*S),z*C-x*S]}
 function face(a,b,c,color,uv){
   const u=point(...a),v=point(...b),w=point(...c);
   faces.push({depth:(v[2]+w[2])/2,draw(){
     ctx.save();ctx.transform(v[0]-u[0],v[1]-u[1],w[0]-u[0],w[1]-u[1],u[0],u[1]);
     if(uv&&frame){
       const k=atlas.width/64;
       ctx.drawImage(atlas,...uv.map(t=>t*k),0,0,1,1);
     }else{ctx.fillStyle=color;ctx.fillRect(0,0,1,1)}
     ctx.restore();
   }});
 }
 function box(x,y,z,w,h,d,front,side,back=front){
   const X=x+w,Z=z+d,Y=y+h;
   face([x,y,Z],[X,y,Z],[x,Y,Z],back);
   face([X,y,z],[x,y,z],[X,Y,z],front);
   face([x,y,z],[x,y,Z],[x,Y,z],side);
   face([X,y,Z],[X,y,z],[X,Y,Z],side);
   face([x,y,z],[X,y,z],[x,y,Z],side);
 }
 box(-4,0,-4,8,8,8,"#ad7860","#704a3a","#51392e");
 box(-4,8,-2,8,12,4,"#46858e","#346470");
 for(const x of [-8,4]){box(x,8,-2,4,5,4,"#52959e","#35636e");box(x,13,-2,4,7,4,"#bd886a","#956448")}
 for(const x of [-4,0]){box(x,20,-2,3.97,10,4,"#454e73","#303b56");box(x,30,-2,3.97,2,4,"#273044","#1b2535")}
 if(!wings){
   face([-5,8,3],[5,8,3],[-5,24,5],"#7087a5",[1,1,10,16]);
   face([5,8,2],[-5,8,2],[5,24,4],"#536788",[12,1,10,16]);
   for(const x of [-5,5])face([x,8,2],[x,8,3],[x,24,4],"#455678",[x<0?0:11,1,1,16]);
 }else for(const dir of [-1,1]){
   const r=Number($("spread").value)*Math.PI/180;
   function p(u,v,z){return [dir*(5-u*Math.cos(r)+v*Math.sin(r)),8+u*Math.sin(r)+v*Math.cos(r),z+v*.17]}
   const custom=frame&&!frame.standard&&frame.p.width!==80;
   face(p(0,0,5),p(10,0,5),p(0,20,5),"#78819c",custom?[36,2,10,20]:null);
   face(p(10,0,3),p(0,0,3),p(10,20,3),"#555f7d",custom?[24,2,10,20]:null);
   face(p(0,0,3),p(0,0,5),p(0,20,3),"#414c69",custom?[22,2,2,20]:null);
 }
 faces.sort((a,b)=>a.depth-b.depth).forEach(f=>f.draw());
}
function show(i){
 clearTimeout(timer);
 const list=frames.length?frames:base;
 current=i;
 const f=list[i];
 if(f){
   if(f.p.width===80){
     atlas.width=512;atlas.height=256;
     ac.putImageData(f.p,8,8);ac.putImageData(f.p,96,8);
   }else{atlas.width=f.p.width;atlas.height=f.p.height;ac.putImageData(f.p,0,0)}
   if(list.length>1)timer=setTimeout(()=>show((i+1)%list.length),f.delay);
 }
 $("hint").textContent=!f?"Выбери картинку":f.standard?"Весь плащ · стандартные элитры · Fabric 4.31+":f.p.width===80?"Только плащ · крылья стандартные":"Плащ + элитры · "+f.p.width+" × "+f.p.height;
 paint();
}
$("mode").onchange=()=>{$("flight").hidden=$("mode").value!=="wings";paint()};
$("yaw").oninput=$("spread").oninput=paint;
view.onpointerdown=e=>view.setPointerCapture(e.pointerId);
view.onpointermove=e=>{if(view.hasPointerCapture(e.pointerId)){$("yaw").value=Number($("yaw").value)+e.movementX;paint()}};
paint();
function surface(w,h){
 const c=document.createElement("canvas");c.width=w;c.height=h;
 const g=c.getContext("2d",{willReadFrequently:true});g.imageSmoothingEnabled=false;return g;
}
function drawFit(g,image,w,h,tw,th,fit){
 const scale=fit==="contain"?Math.min(tw/w,th/h):Math.max(tw/w,th/h);
 if(fit==="stretch"){w=tw;h=th}else{w*=scale;h*=scale}
 g.drawImage(image,(tw-w)/2,(th-h)/2,w,h);
}
function render(image,w,h,delay,count=1){
 if(w*h>16000000||!w||!h)throw Error("Слишком большое изображение");
 const fit=$("fit").value;
 let g;
 if(fit==="atlas"){
   if(w!==2*h||w%64)throw Error("Для Blockbench нужен PNG или GIF 64×32 либо кратного размера 2:1");
   const s=Math.min(8,w/64,Math.floor(Math.sqrt(240/count)));
   g=surface(64*s,32*s);g.drawImage(image,0,0,64*s,32*s);
 }else{
   g=surface(80,128);g.imageSmoothingEnabled=true;drawFit(g,image,w,h,80,128,fit);
 }
 return {p:g.getImageData(0,0,g.canvas.width,g.canvas.height),delay:Math.min(10000,Math.max(50,Math.round(delay||100)))};
}
async function combine(list){
 const source=$("sourceWing").value,wing=source==="file"?$("wing").files[0]:null;
 if(source==="keep")return list;
 if(source==="file"&&!wing)throw Error("Выбери файл крыла");
 if(!list.length)throw Error("Сначала выбери плащ");
 if(source==="standard"||source==="restore"){
   if(source==="restore"&&list[0].p.width===80)throw Error("В этом плаще нет текстуры элитр");
   return list.map(frame=>({...frame,standard:source==="standard"&&frame.p.width!==80}));
 }
 if(wing&&(wing.size>8388608||!["image/png","image/jpeg"].includes(wing.type)))throw Error("Для крыльев нужен PNG или JPG до 8 МБ");
 const img=wing?await createImageBitmap(wing):null;
 try{
   if(img&&img.width*img.height>16000000)throw Error("Слишком большое изображение");
   const s=Math.min(8,Math.floor(Math.sqrt(240/list.length)));
   const panel=surface(10*s,20*s);
   function crop(image,x,y,w,h){
     const fit=$("wingFit").value,tw=10*s,th=20*s;
     panel.clearRect(0,0,tw,th);
     panel.imageSmoothingEnabled=!!img;
     if(fit==="cover"){
       const sw=Math.min(w,h/2)*100/Number($("zoomWing").value),sh=2*sw;
       panel.drawImage(image,x+(w-sw)*$("xWing").value/100,y+(h-sh)*$("yWing").value/100,sw,sh,0,0,tw,th);
     }else{
       const scale=Math.min(tw/w,th/h),dw=fit==="contain"?scale*w:tw,dh=fit==="contain"?scale*h:th;
       panel.drawImage(image,x,y,w,h,(tw-dw)/2,(th-dh)/2,dw,dh);
     }
   }
   if(img)crop(img,0,0,img.width,img.height);
   return list.map(({p,delay})=>{
     const g=surface(64*s,32*s),src=surface(p.width,p.height);
     src.putImageData(p,0,0);
     if(p.width===80){
       for(const x of [1,12])g.drawImage(src.canvas,x*s,s,10*s,16*s);
       for(const x of [0,11])g.drawImage(src.canvas,x?79:0,0,1,128,x*s,s,s,16*s);
       for(const x of [1,11])g.drawImage(src.canvas,0,x===1?0:127,80,1,x*s,0,10*s,s);
     }else g.drawImage(src.canvas,0,0,64*s,32*s);
     g.clearRect(22*s,0,24*s,22*s);
     const unit=p.width/64;
     if(source==="atlas"&&p.width===80)throw Error("Нужна развёртка Cape + Elytra");
     if(source==="cape"){
       if(p.width===80)crop(src.canvas,0,0,80,128);
       else crop(src.canvas,unit,unit,10*unit,16*unit);
     }
     for(const x of [24,36]){
       if(source==="atlas")crop(src.canvas,x*unit,2*unit,10*unit,20*unit);
       g.drawImage(panel.canvas,x*s,2*s);
     }
     for(const x of [22,34])g.drawImage(panel.canvas,x===22?0:10*s-1,0,1,20*s,x*s,2*s,2*s,20*s);
     for(const x of [24,34])g.drawImage(panel.canvas,0,x===24?0:20*s-1,10*s,1,x*s,0,10*s,2*s);
     return {p:g.getImageData(0,0,64*s,32*s),delay};
   });
 }finally{img?.close()}
}
async function existing(id){
 const r=await fetch("/v2/image/"+id);if(!r.ok)throw Error("Не удалось загрузить плащ");
 const b=new DataView(await r.arrayBuffer()),count=b.getUint8(5),start=43+b.getUint8(6);
 const size=(b.byteLength-start)/count-2,w=b.getUint8(4)===1?80:Math.sqrt(size/2);
 return Array.from({length:count},(_,i)=>{
   const pos=start+i*(size+2);
   return {standard:b.getUint8(4)===2&&new TextDecoder().decode(new Uint8Array(b.buffer,43,b.getUint8(6)))==="CapeOnly",delay:b.getUint16(pos),p:new ImageData(new Uint8ClampedArray(b.buffer,pos+2,size),w,size/(4*w))};
 });
}
let cachedSource=null,working=false;
async function load(){
  clearTimeout(pending);working=true;
  const standard=$("sourceWing").value==="standard";
  $("wingFit").disabled=standard||$("sourceWing").value==="restore";
  $("cropWing").hidden=$("wingFit").disabled||$("wingFit").value!=="cover";
  const ready=standard?"Стандартные элитры · нажми «Опубликовать» для сохранения":"Готово к публикации";
  const id=++version;clearTimeout(timer);frames=[];base=[];show(0);
  const file=$("file").files[0];
  try{
    if(file&&cachedSource?.file===file&&cachedSource.fit===$("fit").value){
      base=cachedSource.list;const out=await combine(base);if(id!==version)return;
      frames=out;show(0);$("status").textContent=ready+" · кадров "+frames.length;return;
    }
    if(!file){
      const item=items.find(c=>c.id===select.value);
      const list=item?(cachedSource?.id===item.image?cachedSource.list:await existing(item.image)):[];
      if(id!==version)return;
      if(item)cachedSource={id:item.image,list};base=list;
      const out=await combine(list);
      if(id!==version)return;
      if(out!==list){frames=out;$("status").textContent=ready;}
      show(0);return;
    }
    if(file.size>8388608||!["image/gif","image/png","image/jpeg"].includes(file.type))throw Error("Выбери PNG, JPEG или GIF до 8 МБ");
    const result=[];
    if(file.type==="image/gif"){
      if(!window.ImageDecoder)throw Error("Для GIF открой эту страницу в Chrome или Edge");
      const dec=new ImageDecoder({data:await file.arrayBuffer(),type:file.type});
      try{
        await dec.tracks.ready;const count=dec.tracks.selectedTrack.frameCount;
        if(count>48)throw Error("GIF должен содержать не более 48 кадров");
        for(let i=0;i<count;i++){
          const {image}=await dec.decode({frameIndex:i});
          try{if(id!==version)return;result.push(render(image,image.displayWidth,image.displayHeight,image.duration/1000,count));}
          finally{image.close()}
        }
      }finally{dec.close()}
    }else{
      const img=await createImageBitmap(file);
      try{if(id!==version)return;result.push(render(img,img.width,img.height,100));}finally{img.close()}
    }
    if(id!==version)return;
    cachedSource={file,fit:$("fit").value,list:result};base=result;const out=await combine(result);if(id!==version)return;frames=out;show(0);$("status").textContent=ready+" · кадров "+frames.length;
  }catch(e){if(id===version){$("status").textContent=e.message;$("hint").textContent=e.message}}finally{if(id===version)working=false}
}
function resetWing(){
 $("wing").value="";$("sourceWing").value="keep";$("wingFit").value="cover";
 $("zoomWing").value=100;$("zoomValue").textContent="100%";$("xWing").value=$("yWing").value=50;$("cropWing").hidden=false;
}
let pending;
function adjustWing(){
 $("mode").value="wings";$("mode").onchange();
 if($("sourceWing").value==="keep")$("sourceWing").value=base[0]&&base[0].p.width!==80?"atlas":"cape";
 $("cropWing").hidden=$("wingFit").value!=="cover";
 $("zoomValue").textContent=$("zoomWing").value+"%";
 clearTimeout(pending);++version;working=true;pending=setTimeout(load,70);
}
$("file").onchange=$("fit").onchange=load;
$("wingFit").onchange=adjustWing;
for(const name of ["zoomWing","xWing","yWing"])$(name).oninput=adjustWing;
$("sourceWing").onchange=()=>{$("sourceWing").value==="keep"?load():adjustWing()};
$("wing").onchange=()=>{$("sourceWing").value="file";adjustWing()};
$("clearWing").onclick=()=>{
 resetWing();$("sourceWing").value="standard";
 $("mode").value="wings";$("mode").onchange();
 return load();
};
const select=$("catalog");
let items=[];
async function request(path,method="GET",body){
 const key=$("secret").value.trim();
 if(!key)throw Error("Введи ключ владельца");
 const r=await fetch(path,{method,body,headers:{Authorization:"Bearer "+key},redirect:"error"});
 if(!r.ok)throw Error(await r.text());
 return r;
}
function choose(){
 const item=items.find(c=>c.id===select.value);
 $("title").value=item?.title||"";
 $("desc").value=item?.description||"";
 $("access").value=!item||item.allow?"code":"public";
 $("count").value=item?"0":"1";
 $("voucher").hidden=$("access").value==="public";
 $("issue").hidden=!item?.allow;
 cachedSource=null;$("file").value="";resetWing();base=[];frames=[];show(0);load();
 $("status").textContent=item?"Оставь файл пустым, чтобы сохранить рисунок":"Новый плащ";
}
async function refresh(){
 items=await (await request("/v2/admin")).json();
 $("library").replaceChildren(...items.map(item=>{
   const row=document.createElement("div"),edit=document.createElement("button"),del=document.createElement("button");
   row.style.cssText="display:flex;gap:8px;margin:6px 0";
   edit.style.cssText="flex:1;min-width:0;overflow-wrap:anywhere;text-align:left";
   edit.textContent=item.title+(item.allow?" · личный":" · общий");
   edit.onclick=()=>{select.value=item.id;choose();$("title").scrollIntoView({block:"center"})};
   del.style.cssText="width:auto;color:#ff929d";del.textContent="Удалить";
   del.onclick=async()=>{
     if(!confirm("Удалить «"+item.title+"»? Плащ исчезнет у игроков, коды активации перестанут работать."))return;
     del.disabled=true;
     try{
       await request("/v2/item?id="+encodeURIComponent(item.id),"DELETE");
       items=items.filter(c=>c.id!==item.id);row.remove();
       const active=select.value===item.id;
       Array.from(select.options).find(o=>o.value===item.id)?.remove();
       if(active){select.value="";choose()}
       if($("result").dataset.item===item.id){$("codes").value="";$("result").hidden=true}
       $("stats").textContent="";
       $("status").textContent="Удалено · "+item.title;
     }catch(e){del.disabled=false;$("status").textContent=e.message}
     $("status").scrollIntoView({block:"nearest"});
   };
   row.append(edit,del);return row;
 }));
 select.replaceChildren(new Option("＋ Новый плащ",""),...items.map(c=>new Option(c.title+(c.allow?" • личный":""),c.id)));
 choose();
}
function bind(id,fn){$(id).onclick=async()=>{$(id).disabled=true;try{await fn()}catch(e){$("status").textContent=e.message;$("status").scrollIntoView()}finally{$(id).disabled=false}}}
select.onchange=choose;
$("access").onchange=()=>{$("voucher").hidden=$("access").value==="public"};
function showCodes(codes,itemId=select.value){
 if(!codes.length)return;
 $("result").dataset.item=itemId; $("result").hidden=false;
 $("codes").value=codes.join("\\n");
 $("result").scrollIntoView({block:"center"});
}
bind("copy",async()=>{await navigator.clipboard.writeText($("codes").value);$("status").textContent="Скопировано"});
bind("issue",async()=>{
 const count=Number($("count").value)||1;
 const r=await request("/v2/issue?"+new URLSearchParams({id:select.value,count}),"POST");
 showCodes((await r.json()).issued);
});
bind("report",async()=>{
 const list=await (await request("/v2/admin")).json();
 const data=await (await request("/v2/report")).json();
 const line=(p)=>p.name+" · "+list.find(i=>i.id===p.item)?.title+" · "+(p.at||p.changed?new Date(p.at||p.changed).toLocaleString("ru-RU"):"—");
 $("stats").textContent=["АКТИВАЦИИ ("+data.activations.length+")",...data.activations.reverse().map(line),"","ВЫБРАННЫЕ ПЛАЩИ ("+data.wearing.length+")",...data.wearing.map(line)].join("\\n");
});
bind("refresh",refresh);
bind("reset",async()=>{
 const name=prompt("Освободить ник после смены ПК? Выбор игрока будет удалён. Введи ник");
 if(name) $("status").textContent=await (await request("/v2/reset?"+new URLSearchParams({name}),"DELETE")).text();
});
async function change(method){
 const q=new URLSearchParams({id:select.value,title:$("title").value,description:$("desc").value,access:$("access").value,count:$("count").value});
 let body;
 if(working)throw Error("Дождись обработки файла");
 if(frames.length){
   const tag=frames[0].standard?"CapeOnly":"Catalog";
   body=new Uint8Array(43+tag.length+(frames[0].p.data.length+2)*frames.length);
   body.set([73,70,67,80,frames[0].p.width===80?1:2,frames.length,tag.length]);body.set(new TextEncoder().encode("00000000-0000-0000-0000-000000000000"+tag),7);
   let offset=43+tag.length;
   for(const f of frames){new DataView(body.buffer).setUint16(offset,f.delay);body.set(f.p.data,offset+2);offset+=f.p.data.length+2}
   q.set("replace","1");
 }else if($("file").files.length||$("sourceWing").value!=="keep")throw Error("Проверь рисунок и параметры обрезки");
 const response=await request("/v2/item?"+q,method,body);
 let message="Сохранено";
 if(response.headers.get("content-type").includes("json"))showCodes((await response.json()).issued,response.headers.get("X-Item-Id")||select.value);
 else message=await response.text();
 await refresh();$("status").textContent=message;
}
bind("put",()=>change("PUT"));
</script></main></html>`;

