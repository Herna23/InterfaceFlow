import api from './worker.mjs';
import {createServer} from 'node:http';
import {readFileSync,writeFileSync} from 'node:fs';
import {timingSafeEqual,createHash} from 'node:crypto';
Object.defineProperty(crypto.subtle,'timingSafeEqual',{value:timingSafeEqual});
const files=new Map();
const env={CAPE_ADMIN_KEY:crypto.randomUUID(),CAPES:{
 get(k){const body=files.get(k);return body?{body,json:()=>JSON.parse(body),etag:'abc'}:null},
 put(k,v){files.set(k,v);return {}},delete(k){files.delete(k)}
}};
const root='http://127.0.0.1:18570';
const code=createHash('sha256').update(readFileSync('../Fabric/wardrobetest/config/interfaceflow-player.key')).digest('hex');
for(const [title,allow] of [['Aurora',''],['Solar',code],['Ember','2'.repeat(64)]]){
 let body=readFileSync('../Fabric/wardrobetest/test.ifcape');
 if(allow)for(let off of [51,41013])for(let i=off;i<off+40960;i+=4)body[i]=240;
 if(title==='Ember'){
   const atlas=Buffer.alloc(51+8192);
   body.copy(atlas,0,0,51);atlas[4]=2;atlas[5]=1;
   for(let y=0;y<22;y++)for(let x=0;x<46;x++)
     atlas.writeUInt32BE(x<11?0xff3344ff:x<22?0x44ff55ff:x<36?(x<29?0xffaa22ff:0x2266ffff):0xee33ffff,51+4*(64*y+x));
   body=atlas;
 }
 const r=await api.fetch(new Request(root+'/v2/item?title='+title+'&replace=1&allow='+allow,{method:'PUT',body,headers:{Authorization:'Bearer '+env.CAPE_ADMIN_KEY,'Content-Length':String(body.length)}}),env);
 if(!r.ok)throw Error(await r.text());
}
for(const [n,title] of ["Saffron","Moonrise","Lagoon","Mistral","Solstice","Iris","Violet","Nord","Copper","Breeze","Olive","Flame"].entries()){
 const body=readFileSync('../Fabric/wardrobetest/test.ifcape');
 const color=[0xdc8031,0x353667,0x009d88,0x94cbbf,0x9c363b,0x9473bf,0x57409e,0x347bb1,0xb26035,0x407f87,0x608141,0xc72518][n];
 for(let off of [51,41013])for(let i=off;i<off+40960;i+=4)if(body[i]!==255)body.writeUIntBE(color,i,3);
 const r=await api.fetch(new Request(root+'/v2/item?title='+title+'&replace=1',{method:'PUT',body,headers:{Authorization:'Bearer '+env.CAPE_ADMIN_KEY,'Content-Length':String(body.length)}}),env);
 if(!r.ok)throw Error(await r.text());
}
const list=await (await api.fetch(new Request(root+'/v2/admin',{headers:{Authorization:'Bearer '+env.CAPE_ADMIN_KEY}}),env)).json();
const resp=await api.fetch(new Request(root+'/v2/issue?id='+list[2].id+'&count=1',{method:'POST',headers:{Authorization:'Bearer '+env.CAPE_ADMIN_KEY}}),env);
writeFileSync('../Fabric/wardrobetest/mock-code.txt',(await resp.json()).issued[0]);
const server=createServer(async(req,res)=>{
 const r=await api.fetch(new Request(root+req.url,{method:req.method,headers:req.headers}),env);
 console.log(req.method,req.url.split('?')[0],r.status);
 res.writeHead(r.status);res.end(Buffer.from(await r.arrayBuffer()));
});
server.listen(18570,'127.0.0.1');
setTimeout(()=>server.close(),180000).unref();










