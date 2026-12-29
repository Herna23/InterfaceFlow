package ru.codex.inventoryfade;

import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.*;






import static ru.codex.inventoryfade.InventoryFade.Client.tr;
import static ru.codex.inventoryfade.InspectHud.Field.*;

public final class ChestPreview {
    static KeyMapping key;
    static boolean enabled=true;
    static int scale=100;
    record Target(BlockPos pos,Block block,int size){}
    record Snapshot(List<ItemStack> items){}
    private static final LinkedHashMap<Target,Snapshot> cache=new LinkedHashMap<>();
    private static Object world;
    private static Target pending,opened,target;
    private static int openingTick,token;
    private static long next,received;
    private static List<ItemStack> live;
    private static AbstractContainerMenu menu;
    public static void register(){
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(ChestNetwork.Answer.TYPE,(a,ctx)->{
            if(a.token()==token&&target!=null){
                live=a.items().size()==target.size?a.items():List.of();
                received=System.nanoTime();
            }
        });
    }
    static Target identify(Minecraft mc,BlockPos pos){
        pos=pos.immutable();
        var state=mc.level.getBlockState(pos);
        Block block=state.getBlock();
        if(block instanceof ChestBlock){
            var type=state.getValue(ChestBlock.TYPE);
            if(type==ChestType.LEFT)pos=pos.relative(ChestBlock.getConnectedDirection(state));
            return new Target(pos,block,type==ChestType.SINGLE?27:54);
        }
        return block instanceof BarrelBlock||block instanceof ShulkerBoxBlock?new Target(pos,block,27):null;
    }
    public static void clicked(BlockPos pos){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null)return;
        pending=identify(mc,pos);
        openingTick=mc.player.tickCount;
    }
    private static void capture(){
        if(opened==null||menu==null)return;
        var stacks=new ArrayList<ItemStack>(opened.size);
        for(int i=0;i<opened.size;i++)stacks.add(menu.slots.get(i).getItem().copy());
        cache.remove(opened);cache.put(opened,new Snapshot(stacks));
        if(cache.size()>64)cache.remove(cache.keySet().iterator().next());
        opened=null;
    }
    static void tick(Minecraft mc){
        if(world!=mc.level){
            world=mc.level;cache.clear();pending=opened=target=null;menu=null;live=null;token++;
        }
        if(mc.player==null||mc.level==null)return;
        var current=mc.player.containerMenu;
        if(current!=menu){
            capture();
            menu=current;
            if(pending!=null&&mc.player.tickCount-openingTick<40&&
                (pending.block instanceof ShulkerBoxBlock?menu instanceof ShulkerBoxMenu:menu instanceof ChestMenu)
                &&menu.slots.size()==pending.size+36)opened=pending;
            pending=null;
        }
        boolean down=key!=null&&(key.isUnbound()?mc.options.keyShift.isDown():key.isDown());
        BlockPos pos=enabled&&down&&mc.gui.screen()==null&&!mc.gui.hud.isHidden()&&mc.hitResult instanceof BlockHitResult b
            &&b.getType()==HitResult.Type.BLOCK?b.getBlockPos():null;
        Target hit=pos==null?null:identify(mc,pos);
        if(!Objects.equals(hit,target)){
            live=null;target=hit;token++;
        }
        long now=System.nanoTime();
        if(hit==null||now<next)return;
        next=now+500_000_000L;
        if(mc.getConnection()!=null&&net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.canSend(ChestNetwork.Ask.TYPE.id()))
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new ChestNetwork.Ask(pos.immutable(),token));
    }
    static Snapshot cached(Target t){return cache.get(t);}
    static List<ItemStack> current(){return live==null?List.of():live;}
    static void draw(GuiGraphicsExtractor g){
        var mc=Minecraft.getInstance();
        if(target==null||mc.gui.screen()!=null||mc.gui.hud.isHidden()||mc.level!=world)return;
        var data=cache.get(target);
        boolean fresh=live!=null&&!live.isEmpty()&&System.nanoTime()-received<1500000000L;
        List<ItemStack> stacks=fresh?live:data==null?List.of():data.items;
        String label=fresh?tr("peek.live"):data==null?tr("peek.open"):tr("peek.cache");
        int rows=stacks.size()/9,w=176,h=22+18*rows;
        int gw=g.guiWidth(),gh=g.guiHeight();
        var hud=InspectHud.INSTANCE;
        float k=Math.min(scale/100f,Math.min((gw-6f)/w,(gh-6f)/h));
        int top=Math.round(3+(gh-6-36*hud.get(SCALE)/100f)*hud.get(Y)/100f);
        int y=top+Math.round(40*hud.get(SCALE)/100f);
        if(y+h*k>gh-3)y=Math.max(3,top-(int)(h*k)-4);
        g.pose().pushMatrix();
        try{
            g.pose().translate(3+(gw-6-w*k)*hud.get(X)/100f,y);
            g.pose().scale(k,k);
            g.fill(0,0,w,h,(hud.get(ALPHA)*255/100<<24)|Themes.background(hud.get(BG)));
            if(hud.on(STYLE))for(int i=0;i<hud.get(WIDTH);i++)g.outline(i,i,w-2*i,h-2*i,Themes.accent(0xff000000|hud.get(BORDER)));
            int accent=fresh?0xff94ebcd:0xffffd475;
            g.fill(7,7,11,11,accent);
            g.text(mc.font,mc.font.plainSubstrByWidth(label,122),15,5,0xffedf3ff);
            if(!stacks.isEmpty()){
                String count=stacks.size()+"";
                g.text(mc.font,count,w-8-mc.font.width(count),5,accent);
            }
            for(int i=0;i<stacks.size();i++){
                int x=8+i%9*18,sy=18+i/9*18;
                g.fill(x,sy,x+16,sy+16,0x29ffffff);
                var item=stacks.get(i);
                if(!item.isEmpty()){g.item(item,x,sy);g.itemDecorations(mc.font,item,x,sy);}
            }
        }finally{g.pose().popMatrix();}
    }

    static int page;
    static void history(GuiGraphicsExtractor g,int x,int y){
        var font=Minecraft.getInstance().font;
        record Row(String title,List<ItemStack> stacks){}
        var rows=new java.util.ArrayList<Row>();
        int index=0;
        for(var entry:cache.reversed().entrySet()){
            index++;
            var items=entry.getValue().items().stream().filter(Extras::matches).toList();
            for(int i=0;i<items.size();i+=8)
                rows.add(new Row("#"+index+" "+entry.getKey().block().getName().getString(),items.subList(i,Math.min(i+8,items.size()))));
        }
        int size=Math.max(1,(g.guiHeight()-y-16)/34),pages=Math.max(1,(rows.size()+size-1)/size);
        page=Math.clamp(page,0,pages-1);
        g.fill(x,y,x+165,y+15+34*Math.min(size,rows.size()-size*page),0xff151c29);
        g.text(font,rows.isEmpty()?tr("noChest"):"←  "+(page+1)+" / "+pages+"  →",x+4,y+3,0xffffffff);
        y+=15;
        for(var row:rows.subList(size*page,Math.min(rows.size(),size*(page+1)))){
            g.text(font,font.plainSubstrByWidth(row.title(),155),x+4,y,Themes.accent());
            int a=x+5;
            for(var item:row.stacks){g.item(item,a,y+11);g.itemDecorations(font,item,a,y+11);a+=20;}
            y+=34;
        }
    }
}
