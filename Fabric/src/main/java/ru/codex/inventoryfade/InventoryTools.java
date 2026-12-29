package ru.codex.inventoryfade;
import java.util.*;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.inventory.Slot;
import net.minecraft.core.component.DataComponents;

import ru.codex.inventoryfade.mixin.*;

public final class InventoryTools {
    static int style;
    static boolean same,flip,search=true,historyEnabled=true;
    static String rows="0123";
    static final String[] themes={"Исходная","Тема InterfaceFlow","Графит","Лагуна","Закат","Светлая"};
    static final int[] bg={0,0,0x24252d,0x102c38,0x361f30,0xe9e4dd};
    static final int[] edge={0,0,0xb6bbce,0x64ead1,0xffad75,0x70578c};
    static int panel(){return style<=1?Themes.shade(0):0xff000000|bg[style];}
    static int accent(){return style<=1?Themes.accent():0xff000000|edge[style];}
    static int read(Properties p,String k,int max){
        try{return Math.clamp(Integer.parseInt(p.getProperty("studio."+k)),0,max);}catch(Exception e){return 0;}
    }
    static void load(Properties p){
        historyEnabled=!"0".equals(p.getProperty("studio.history"));same="1".equals(p.getProperty("studio.same"));style=read(p,"style",5);search=!"0".equals(p.getProperty("studio.search"));flip=read(p,"flip",1)>0;
        rows=p.getProperty("studio.rows","0123");
        if(rows.length()!=4||rows.chars().distinct().count()!=4||!rows.matches("[0-3]+"))rows="0123";
    }
    static void save(Properties p){
        p.setProperty("studio.style",""+style);p.setProperty("studio.search",search?"1":"0");
        p.setProperty("studio.history",historyEnabled?"1":"0");p.setProperty("studio.rows",rows);
        p.setProperty("studio.flip",flip?"1":"0");p.setProperty("studio.same",same?"1":"0");
    }
    static boolean matches(ItemStack s){
        if(s.isEmpty())return false;
        for(String word:Extras.query.split(" +")){
            if(word.isEmpty())continue;
            if(word.startsWith("#")){
                String q=word.substring(1);
                var ench=s.getOrDefault(DataComponents.STORED_ENCHANTMENTS,s.getEnchantments());
                if(ench.keySet().stream().noneMatch(h->h.value().description().getString().toLowerCase(Locale.ROOT).contains(q)))return false;
            }else if(!s.getHoverName().getString().toLowerCase(Locale.ROOT).contains(word)&&!Extras.id(s).contains(word))return false;
        }
        return true;
    }
    static void highlights(AbstractContainerScreen<?> screen,GuiGraphicsExtractor g,Slot hovered,int left,int top){
        if(!same)return;
        for(var slot:screen.getMenu().slots){
            if(!slot.isActive()||!slot.hasItem())continue;
            int x=left+slot.x,y=top+slot.y;

            if(same&&hovered!=null&&hovered.hasItem()&&ItemStack.isSameItem(slot.getItem(),hovered.getItem())){
                g.fill(x,y,x+16,y+16,0x44000000|(accent()&0xffffff));
                g.outline(x,y,16,16,accent());
            }
        }
    }
    static int rowY(int n){return n==3?142:84+n*18;}
    static int modelX(){return flip?7:26;}
    static final Map<Slot,int[]> original=new IdentityHashMap<>();
    static void restore(){
        original.forEach((slot,p)->{var m=(SlotPosition)slot;m.flowX(p[0]);m.flowY(p[1]);});
        original.clear();
    }
    static void layout(InventoryScreen screen){
        restore();
        if(style==0)return;
        for(var slot:screen.getMenu().slots){
            int x=slot.x,y=slot.y;
            if(slot.index>=9&&slot.index<45)y=rowY(rows.indexOf('0'+(slot.index-9)/9));
            if(flip&&slot.index>=5&&slot.index<=8)x+=51;
            if(x==slot.x&&y==slot.y)continue;
            original.put(slot,new int[]{slot.x,slot.y});
            var m=(SlotPosition)slot;m.flowX(x);m.flowY(y);
        }
    }
    public static void background(GuiGraphicsExtractor g,AbstractContainerScreen<?> screen){
        var a=(ContainerAccess)screen;
        int x=a.flow$getLeftPos(),y=a.flow$getTopPos(),w=a.flow$getImageWidth(),h=a.flow$getImageHeight();
        boolean player=screen instanceof InventoryScreen;
        if(style==0||(!player&&!(screen instanceof ContainerScreen)&&!(screen instanceof ShulkerBoxScreen)))return;
        g.fill(x,y,x+w,y+h,panel());
        InventoryArt.INSTANCE.draw(g,x+2,y+2,w-4,h-4);
        g.outline(x,y,w,h,accent());
        if(player){
            g.fill(x+modelX(),y+7,x+modelX()+50,y+79,0x60000000);
            g.outline(x+modelX(),y+7,50,72,accent());
            g.text(Minecraft.getInstance().font,"→",x+140,y+31,accent());
        }
        for(var slot:screen.getMenu().slots)if(slot.isActive())cell(g,x+slot.x,y+slot.y);
    }
    static int control(GuiGraphicsExtractor g,int x,int y,int w,int h,boolean active){
        if(style==0){
            g.fill(x,y,x+w,y+h,0xff494949);
            g.fill(x,y,x+w-1,y+h-1,0xffffffff);
            g.fill(x+1,y+1,x+w-1,y+h-1,active?0xff777ea5:0xffa6a6a6);
            return active?0xffffffff:0xff303030;
        }
        g.fill(x,y,x+w,y+h,panel());
        g.fill(x,y,x+w,y+h,((active?0x4a:0x16)<<24)|(accent()&0xffffff));
        g.outline(x,y,w,h,(active?0xff000000:0x88000000)|(accent()&0xffffff));
        return accent();
    }
    static void cell(GuiGraphicsExtractor g,int x,int y){
        g.fill(x,y,x+16,y+16,0x85090d15);
        g.outline(x-1,y-1,18,18,0x66000000|(accent()&0xffffff));
    }
    public static boolean custom(){return style!=0;}
    public static int shift(){return style!=0&&flip?-19:0;}
}





