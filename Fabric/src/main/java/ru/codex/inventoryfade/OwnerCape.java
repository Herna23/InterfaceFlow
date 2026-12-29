package ru.codex.inventoryfade;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import java.net.*;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

public final class OwnerCape {
    private static final String HOST="https://interfaceflow-capes.hernaberjuck.workers.dev";
    private final Identifier ID;
    private final ClientAsset.ResourceTexture ASSET;
    OwnerCape(String key){ID=Identifier.fromNamespaceAndPath("inventoryfade","cape_"+key);ASSET=new ClientAsset.ResourceTexture(ID,ID);}
    void release(){if(texture!=null)Minecraft.getInstance().getTextureManager().release(ID);}
    private static final OwnerCape legacy=new OwnerCape("legacy");
    private static boolean enabled=true, busy;
    private static long poll; private long advance;
    private static String tag;
    private Cape active;
    private DynamicTexture texture;
    private int frame=-1;
    private record Cape(UUID uuid,String name,int[][] pixels,int[] delays,int scale){}
    static void load(Properties p){enabled=Boolean.parseBoolean(p.getProperty("ownerCape","true"));}
    static void save(Properties p){p.setProperty("ownerCape",String.valueOf(enabled));}
    static void bind(SettingsMenu m){
        m.info(2030,()->InventoryFade.Client.tr("cape.upload"));
        m.toggle(2031,"cape.enabled",true,()->enabled,v->enabled=v);
    }
    static URI link(Minecraft mc){
        var profile=mc.player==null?mc.getGameProfile():mc.player.getGameProfile();
        return URI.create(HOST+"/admin#name="+URLEncoder.encode(profile.name(),StandardCharsets.UTF_8)+"&uuid="+profile.id());
    }
    static void open(){var gui=Minecraft.getInstance().gui;gui.setScreen(new Wardrobe(gui.screen()));}

    static void tick(Minecraft mc){
        if(enabled&&mc.player!=null)Wardrobe.refresh(false); if(!enabled||mc.player==null||busy||System.currentTimeMillis()<poll)return;
        busy=true;
        poll=System.currentTimeMillis()+120000;
        String etag=tag;
        CompletableFuture.supplyAsync(()->fetch(etag)).whenComplete((result,error)->mc.execute(()->{
            busy=false;
            if(error!=null){System.err.println("InterfaceFlow cape unavailable: "+error.getCause());return;}
            if(result!=null){
                legacy.active=result.cape;
                tag=result.etag;
                legacy.frame=-1;
            }
        }));
    }
    private record Result(Cape cape,String etag){}
    private static Result fetch(String etag){
        try{
            HttpURLConnection c=(HttpURLConnection)URI.create(HOST+"/v1/cape").toURL().openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            if(etag!=null)c.setRequestProperty("If-None-Match",etag);
            try{
                int status=c.getResponseCode();
                if(status==304)return null;
                if(status==204)return new Result(null,null);
                if(status!=200)throw new IOException("HTTP "+status);
                try(var in=c.getInputStream()){
                    return new Result(decode(in.readNBytes(2000001)),c.getHeaderField("ETag"));
                }
            }finally{c.disconnect();}
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    static void install(byte[] data){
        legacy.active=decode(data);
        legacy.frame=-1;
        poll=System.currentTimeMillis()+120000;
    }
    private static Cape decode(byte[] data){
        ByteBuffer b=ByteBuffer.wrap(data);
        if(data.length<44||b.getInt()!=0x49464350)throw new IllegalArgumentException();
        int format=b.get(),count=b.get(),n=b.get();
        if(count<1||count>48||n<1||n>16||data.length>2000000||format<1||format>2)throw new IllegalArgumentException();
        int scale=format==1?0:(int)Math.sqrt(((data.length-43-n)/count-2)/8192);
        if(format==2&&(scale<1||scale>8))throw new IllegalArgumentException();
        int size=format==1?80*128:2048*scale*scale;
        if(data.length!=43+n+count*(size*4+2))throw new IllegalArgumentException();
        UUID id=UUID.fromString(new String(data,7,36,StandardCharsets.US_ASCII));
        String name=new String(data,43,n,StandardCharsets.US_ASCII);
        if(!name.matches("[A-Za-z0-9_]+"))throw new IllegalArgumentException();
        b.position(43+n);
        int[][] pixels=new int[count][size];
        int[] delays=new int[count];
        for(int i=0;i<count;i++){
            delays[i]=b.getShort();
            if(delays[i]<50||delays[i]>10000)throw new IllegalArgumentException();
            for(int j=0;j<pixels[i].length;j++)pixels[i][j]=Integer.rotateRight(b.getInt(),8);
        }
        return new Cape(id,name,pixels,delays,scale);
    }
    static boolean matches(UUID id,String name){
        Cape active=legacy.active;return enabled&&active!=null&&(active.uuid.equals(id)||active.name.equalsIgnoreCase(name));
    }
    public static void apply(AbstractClientPlayer player,AvatarRenderState state){
        var p=player.getGameProfile();
        if(!enabled)return;
        var cape=Wardrobe.equipped(p.name());
        if(cape!=null)cape.paint(state);
        else if(matches(p.id(),p.name()))legacy.paint(state);
    }
    void loadImage(byte[] data){active=decode(data);}
    boolean wings(){return active.scale>0 && !(active.uuid.equals(new UUID(0,0)) && active.name.equals("CapeOnly"));}
    void paint(AvatarRenderState state){
        if(!wings()&&state.chestEquipment.is(net.minecraft.world.item.Items.ELYTRA))return;
        update();
        var old=state.skin;
        state.skin=new PlayerSkin(old.body(),ASSET,wings()?ASSET:old.elytra(),old.model(),old.secure());
        state.showCape=true;
    }
    Identifier update(){
        long now=System.currentTimeMillis();
        if(frame<0||active.pixels.length>1&&now>=advance){
            frame=(frame+1)%active.pixels.length;
            advance=now+active.delays[frame];
            draw(active.pixels[frame]);
        }
        return ID;
    }
    private void draw(int[] rgba){
        NativeImage img=texture==null?new NativeImage(512,256,true):texture.getPixels();
        if(active.scale>0){
            int s=active.scale;
            for(int y=0;y<256;y++)for(int x=0;x<512;x++)
                img.setPixel(x,y,rgba[(y*s/8)*64*s+x*s/8]);
        }else drawLegacy(img,rgba);
        if(texture==null){
            texture=new DynamicTexture(()->"InterfaceFlow cape",img);
            Minecraft.getInstance().getTextureManager().register(ID,texture);
        }else texture.upload();
    }
    private void drawLegacy(NativeImage img,int[] rgba){
        for(int y=0;y<128;y++){
            for(int x=0;x<80;x++){
                int color=rgba[y*80+x];
                img.setPixel(8+x,8+y,color);
                img.setPixel(96+x,8+y,color);
            }
            for(int x=0;x<8;x++){
                img.setPixel(x,8+y,rgba[y*80]);
                img.setPixel(88+x,8+y,rgba[y*80+79]);
            }
        }
        for(int x=0;x<80;x++)for(int y=0;y<8;y++){
            img.setPixel(8+x,y,rgba[x]);
            img.setPixel(88+x,y,rgba[127*80+x]);
        }
    }
}

