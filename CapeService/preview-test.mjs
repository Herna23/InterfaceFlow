import worker from './worker.mjs';
import {writeFileSync} from 'node:fs';
const html=await (await worker.fetch(new Request("https://example.org/admin"),{})).text();
writeFileSync("preview-test.html",html.replace("</script>",`
(async()=>{
 try{
  const sample=surface(64,32);
  sample.fillStyle="#e33057";sample.fillRect(0,0,22,18);
  sample.fillStyle="#49dcea";sample.fillRect(22,0,24,22);
  const photo=render(sample.canvas,64,32,100);
  if(photo.p.width!==80||$("fit").value!=="cover")throw Error("crop");
  $("fit").value="atlas";
  const tex=render(sample.canvas,64,32,100);
  if(tex.p.width!==64||tex.p.data[4*(64*3+38)]!==73)throw Error("atlas");
  frames=[tex];show(0);
  if(ctx.getImageData(240,195,1,1).data[0]!==227)throw Error("cape");
  $("mode").value="wings";$("mode").onchange();
  if(ctx.getImageData(249,210,1,1).data[0]!==73)throw Error("wing");
  const files=new DataTransfer();
  sample.fillStyle="#ffcb24";sample.fillRect(0,0,64,32);
  files.items.add(new File([await new Promise(r=>sample.canvas.toBlob(r))],"test.png",{type:"image/png"}));
  $("wing").files=files.files;$("sourceWing").value="file";
  const merged=(await combine([tex]))[0].p;
  if(merged.data[4*(512*32+32)]!==227||merged.data[4*(512*32+304)]!==255)throw Error("merge");

  resetWing();$("sourceWing").value="cape";
  for(let y=0;y<128;y++)for(let x=0;x<80;x++)photo.p.data[4*(80*y+x)]=x;
  const check=async(x,z)=>{
    $("xWing").value=x;$("zoomWing").value=z;
    const data=(await combine([photo]))[0].p.data;
    if(data[4*(512*8+8)]!==0)throw Error("cape modified");
    return data[4*(512*16+288)];
  };
  if(await check(0,100)!==0||await check(100,100)!==16||await check(50,200)!==24)throw Error("crop offsets");
  $("secret").value="test";
  let deleted=false;
  window.fetch=async(url,opt)=>{
    if(opt.method==="DELETE"){deleted=true;return new Response("ok")}
    return Response.json([{id:"abc",title:"Sample"}]);
  };
  await refresh();

  select.value="abc";items[0].image="sample";
  cachedSource={id:"sample",list:[tex,{p:tex.p,delay:200}]};
  await $("clearWing").onclick();
  if(frames.length!==2||frames[1].delay!==200||!frames[0].standard||frames[0].p.width!==64||frames[0].p.data[0]!==227||$("mode").value!=="wings"||ctx.getImageData(249,210,1,1).data[0]===73)throw Error("clear wings");
  $("sourceWing").value="keep";await load();
  if(frames.length||base[0].p.width!==64)throw Error("undo");
  await $("clearWing").onclick();
  const mock=window.fetch;
  let saved;
  window.confirm=()=>true;
  window.fetch=async(url,opt)=>{if(opt?.method==="PUT"){saved=opt.body;return new Response("OK")}return mock(url,opt)};
  await change("PUT");
  if(saved[4]!==2||saved[5]!==2)throw Error("saved format");
  window.fetch=async()=>new Response(saved);
  const loaded=await existing("sample");
  if(!loaded[0].standard||loaded[0].p.width!==64||loaded[1].delay!==200||loaded[0].p.data[0]!==227)throw Error("reload");
  for(const f of loaded)if(f.p.data.some((v,i)=>v!==tex.p.data[i]))throw Error("atlas modified");
  $("sourceWing").value="restore";
  if((await combine(loaded))[0].standard)throw Error("restore wings");
  window.fetch=mock;
  const remove=$("library").querySelector("button:last-child");
  window.confirm=()=>false;await remove.onclick();if(deleted)throw Error("cancel");
  window.confirm=()=>true;await remove.onclick();if(!deleted||items.length)throw Error("delete");
  document.title="PASS";
 }catch(e){document.title="FAIL "+e}
})();
</script>`));
