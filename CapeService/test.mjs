import api from './worker.mjs';
import {timingSafeEqual} from 'node:crypto';
import {writeFileSync} from 'node:fs';
import assert from 'node:assert/strict';
Object.defineProperty(crypto.subtle,'timingSafeEqual',{value:timingSafeEqual});
let body;
const key=crypto.randomUUID(),env={CAPE_ADMIN_KEY:key,CAPES:{
 head(){},get(k,{onlyIf}){return body?{httpEtag:'"abc"',body:onlyIf.has("If-None-Match")?undefined:body}:null},
 put(k,b){body=b},delete(){body=null}
}};
const call=(method='GET',token='',data,path='/v1/cape',headers={})=>api.fetch(new Request('https://example.org'+path,{method,headers:{Authorization:'Bearer '+token,'Content-Length':String(data?.length||0),...headers},body:data}),env);
const html=await (await call('GET','',undefined,'/admin')).text();
new Function(html.split(/<script[^>]*>/)[1].split('</script>')[0]);
assert.equal((await call()).status,204);
let b=Buffer.alloc(49+2*40962);
b.write('IFCP');b[4]=1;b[5]=2;b[6]=6;b.write('12345678-aaaa-4444-bbbb-123456789012Tester',7);
for(let i=0;i<2;i++){
 let o=49+i*40962;b.writeUInt16BE(400,o);
 for(let y=0;y<128;y++)for(let x=0;x<80;x++){
 let d=Math.abs(x-40)+Math.abs(y-60)*.65;
 b.writeUInt32BE(d>20&&d<28||x<4||x>75||y>121?0xffcd46ff:i?0x415adeff:0x6632aaff,o+2+4*(y*80+x));
 }
}
assert.equal((await call('PUT','bad',b)).status,401);
assert.equal((await call('PUT',key,b.subarray(2))).status,400);
assert.equal((await call('PUT',key,b)).status,200);
assert.equal((await call('DELETE')).status,401);
assert.deepEqual(Buffer.from(await (await call()).arrayBuffer()),b);
assert.equal((await call('GET','',undefined,'/v1/cape',{'If-None-Match':'"abc"'})).status,304);
assert.equal((await call('DELETE',key)).status,200);
assert.equal((await call()).status,204);
if(process.argv[2])writeFileSync(process.argv[2],b);
console.log('cape tests OK');
const store=new Map();
env.CAPES={
 get(k){let body=store.get(k);return body?{body,json:()=>JSON.parse(body),etag:'abc'}:null},
 put(k,v){store.set(k,v);return {}},delete(k){store.delete(k)}
};
const admin=(path,body)=>call("PUT",key,body,"/v2/item?"+path);
const catalog=async()=>await (await call("GET","",null,"/v2/catalog")).json();
const secret="1".repeat(64);
const code=Buffer.from(await crypto.subtle.digest("SHA-256",new TextEncoder().encode(secret))).toString("hex");
const wear=(item,token=secret)=>call("PUT","",null,"/v2/wear?name=Tester&item="+item,{"X-Player-Key":token});
assert.equal((await call("GET","",null,"/v2/admin")).status,401);
assert.equal((await admin("title=Aurora&replace=1",b)).status,200);
assert.equal((await admin("title=Solar&replace=1&allow="+code,b)).status,200);
const [a,s]=(await catalog()).items;
assert.equal((await wear(s.id,"2".repeat(64))).status,403);
assert.equal((await wear(a.id)).status,200);
assert.equal((await wear(a.id,"2".repeat(64))).status,403);
assert.equal((await wear(s.id)).status,200);
assert.equal((await catalog()).players[0].item,s.id);
assert.equal((await admin("title=Solar&id="+s.id+"&allow="+"3".repeat(64))).status,200);
assert.equal((await catalog()).players.length,0);
assert.equal((await call("GET","",null,"/v2/image/"+a.image)).status,200);
assert.equal((await call("DELETE",key,null,"/v2/item?id="+s.id)).status,200);
assert.equal((await catalog()).items.length,1);
console.log("Wardrobe ACL OK");
const upload=await admin("title=Prism&access=code&count=3&replace=1",b);
const {issued}=await upload.json();
assert.equal(new Set(issued).size,3);
const prism=(await catalog()).items.at(-1);
assert.equal(prism.available,false);
const redeem=(code,name="Tester",token=secret)=>call("PUT","",null,"/v2/redeem?name="+name,{"X-Player-Key":token,"X-Cape-Code":code});
assert.equal((await redeem(issued[0])).status,200);
assert.equal((await redeem(issued[0],"Other","2".repeat(64))).status,422);
assert.equal((await redeem(issued[1])).status,412);
assert.equal((await redeem(issued[1],"Other","2".repeat(64))).status,200);
assert.equal((await wear("")).status,200);
assert.equal((await wear(prism.id)).status,200);
assert.equal((await call("GET","",null,"/v2/report")).status,401);
const report=await (await call("GET",key,null,"/v2/report")).json();
assert.equal(report.activations.length,2);
assert.equal(report.wearing.length,2);
assert.equal(JSON.stringify(await catalog()).includes("activations"),false);
assert.equal((await call("POST",key,null,"/v2/issue?id="+prism.id+"&count=2")).status,200);
console.log("Redemption OK");
const atlas=Buffer.alloc(51+8192);
b.copy(atlas,0,0,51);atlas[4]=2;atlas[5]=1;
assert.equal((await admin("title=Atlas&replace=1",atlas)).status,200);
assert.equal((await admin("title=Broken&replace=1",atlas.subarray(0,-4))).status,400);
const imagePath="/v2/image/"+(await catalog()).items.at(-1).image;
assert.deepEqual(Buffer.from(await (await call("GET","",null,imagePath)).arrayBuffer()),atlas);
console.log("Cape + Elytra OK");
const delPath="/v2/item?id="+prism.id;
assert.equal((await call("DELETE","",null,delPath)).status,401);
assert.equal((await call("DELETE",key,null,delPath)).status,200);
assert.equal(store.has("wardrobe/images/"+prism.image),false);
const state=JSON.parse(store.get("wardrobe/index.json"));
for(const list of [state.players,state.tickets,state.items])assert(!list.some(c=>c.item===prism.id||c.id===prism.id));
assert.equal((await call("GET","",null,imagePath)).status,200);
assert.equal((await call("DELETE",key,null,delPath)).status,404);
console.log("Delete OK");
