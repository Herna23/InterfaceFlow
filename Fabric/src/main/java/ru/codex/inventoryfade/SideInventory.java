package ru.codex.inventoryfade;

import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import static ru.codex.inventoryfade.InventoryFade.Client.*;

final class SideInventory {
    enum Option {
        ENABLED("enabled",1), ACTIVATION("activation",0,1,0), POSITION("position",0,4,1),
        SCALE("scale",50,200,100), OPACITY("opacity",0,100,100),
        BACKGROUND("background",1), FILL("fill",0,0xffffff,0x101925), ALPHA("alpha",0,100,85),
        BORDER("border",1), LINE("line",0,0xffffff,0x77e3cd), WIDTH("width",1,5,1),
        EFFECT("effect",0,2,0), TIME("time",0,1000,180), EMPTY("empty",1),
        BAR("bar",0), ARMOR("armor",0), HAND("hand",0), COLUMNS("columns",1,12,9);
        final String key;
        final int min,max,initial;
        final boolean toggle;
        Option(String name,int initial){this(name,0,1,initial,true);}
        Option(String name,int min,int max,int initial){this(name,min,max,initial,false);}
        Option(String name,int min,int max,int initial,boolean toggle){
            key="side."+name;this.min=min;this.max=max;this.initial=initial;this.toggle=toggle;
        }
    }
    private static final Option[] OPTIONS=Option.values();
    private final int[] values=new int[OPTIONS.length];
    private final ItemStack[] slots=new ItemStack[41];
    private int px=5000,py=5000;
    private boolean target;
    private float progress;
    private long last;
    private int grabX,grabY;
    private Box drag;
    record Box(int x,int y,int w,int h,float scale){
        boolean contains(double mx,double my){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    }

    SideInventory(){read(new Properties());}
    int get(Option option){return values[option.ordinal()];}
    private boolean on(Option option){return get(option)!=0;}
    void set(Option option,int n){
        values[option.ordinal()]=Math.clamp(n,option.min,option.max);
        if(option==Option.ACTIVATION||option==Option.ENABLED)hide();
    }
    void bind(SettingsMenu menu){
        for(Option o:OPTIONS){
            int id=41+o.ordinal();
            if(o.toggle)menu.toggle(id,o.key,o.initial==1,()->on(o),b->set(o,b?1:0));
            else menu.add(id,o.key,o.min,o.max,o.initial,()->get(o),n->set(o,n));
        }
        menu.info(59,()->tr("side.key")+"  "+sideKey.getTranslatedKeyMessage().getString());
        menu.info(60,()->tr("side.move"));
    }
    private int number(Properties p,String key,int fallback){
        try{return Integer.parseInt(p.getProperty(key));}
        catch(NumberFormatException ex){return fallback;}
    }
    void read(Properties p){
        for(Option o:OPTIONS)set(o,number(p,o.key,o.initial));
        px=Math.clamp(number(p,"side.x",5000),0,10000);
        py=Math.clamp(number(p,"side.y",5000),0,10000);
        drag=null;
    }
    void write(Properties p){
        for(Option o:OPTIONS)p.setProperty(o.key,Integer.toString(get(o)));
        p.setProperty("side.x",Integer.toString(px));
        p.setProperty("side.y",Integer.toString(py));
    }
    private void hide(){target=false;progress=0;last=0;}
    void tick(Minecraft mc){
        if(sideKey==null)return;
        int presses=0;
        while(sideKey.consumeClick())presses++;
        if(!available(mc)){hide();return;}
        update(sideKey.isDown(),presses);
    }
    void update(boolean held,int presses){
        if(!on(Option.ACTIVATION))target=held;
        else if((presses&1)!=0)target=!target;
    }
    private boolean available(Minecraft mc){
        return on(Option.ENABLED)&&mc.player!=null&&mc.level!=null&&mc.gui.screen()==null
                &&mc.isWindowActive()&&!mc.gui.hud.isHidden();
    }
    float animate(long now){
        int ms=timing.ms(target?get(Option.TIME):timing.close);
        if(ms==0||get(Option.EFFECT)==2)progress=target?1:0;
        else if(last!=0)progress=Math.clamp(progress+(target?1:-1)*(now-last)/(ms*1_000_000f),0f,1f);
        last=now;
        return timing.ease(progress);
    }
    boolean visible(){return progress>0;}
    void render(GuiGraphicsExtractor g){
        Minecraft mc=Minecraft.getInstance();
        if(!available(mc)){hide();return;}
        if(!on(Option.ACTIVATION))target=sideKey!=null&&sideKey.isDown();
        if(!target&&progress==0){last=0;return;}
        float t=animate(System.nanoTime());
        if(t==0)return;
        int count=collect(mc,false);
        if(count==0)return;
        Box b=layout(g.guiWidth(),g.guiHeight(),count);
        float x=b.x,y=b.y;
        if(get(Option.EFFECT)==0){
            int edge=get(Option.POSITION);
            if(edge==4)edge=px<5000?0:1;
            if(edge<2)x+=(1-t)*(edge==0?-b.w-b.x:g.guiWidth()-b.x);
            else y+=(1-t)*(edge==2?-b.h-b.y:g.guiHeight()-b.y);
        }
        draw(g,count,x,y,b.scale,get(Option.EFFECT)==1?t:1);
    }

    int collect(Minecraft mc,boolean preview){
        int n=0;
        for(int i=0;i<41;i++){
            if(i>=27&&i<36&&!on(Option.BAR)||i>=36&&i<40&&!on(Option.ARMOR)||i==40&&!on(Option.HAND))continue;
            int index=i<36?(i+9)%36:i<40?75-i:40;
            ItemStack item=mc.player==null?ItemStack.EMPTY:mc.player.getInventory().getItem(index);
            if(item.isEmpty()&&!on(Option.EMPTY))continue;
            slots[n++]=item;
        }
        if(n==0&&preview)slots[n++]=new ItemStack(Items.COBBLESTONE);
        java.util.Arrays.fill(slots,n,slots.length,null);
        return n;
    }
    private int columns(int count){return Math.min(get(Option.COLUMNS),count);}
    private int width(int count){return 12+18*columns(count);}
    private int height(int count){return 12+18*Math.ceilDiv(count,columns(count));}
    Box layout(int screenW,int screenH,int count){
        int w=width(count),h=height(count);
        float k=Math.min(get(Option.SCALE)/100f,Math.min((screenW-8f)/w,(screenH-8f)/h));
        int bw=(int)Math.ceil(w*k),bh=(int)Math.ceil(h*k);
        int dx=screenW-bw,dy=screenH-bh;
        int x=dx/2,y=dy/2;
        switch(get(Option.POSITION)){
            case 0 -> x=Math.min(6,dx);
            case 1 -> x=Math.max(0,dx-6);
            case 2 -> y=Math.min(6,dy);
            case 3 -> y=Math.max(0,dy-28);
            case 4 -> {x=Math.round(px*dx/10000f);y=Math.round(py*dy/10000f);}
        }
        return new Box(x,y,bw,bh,k);
    }
    boolean begin(int w,int h,double x,double y){
        Box b=layout(w,h,collect(Minecraft.getInstance(),true));
        if(!b.contains(x,y))return false;
        drag=b;grabX=(int)x-b.x;grabY=(int)y-b.y;
        return true;
    }
    void move(int w,int h,double x,double y){
        if(drag==null)return;
        set(Option.POSITION,4);
        px=Math.clamp((int)Math.round((x-grabX)*10000/Math.max(1,w-drag.w)),0,10000);
        py=Math.clamp((int)Math.round((y-grabY)*10000/Math.max(1,h-drag.h)),0,10000);
    }
    void end(){if(drag!=null){drag=null;saveConfig();}}
    void positionPreview(GuiGraphicsExtractor g){
        int count=collect(Minecraft.getInstance(),true);
        Box b=layout(g.guiWidth(),g.guiHeight(),count);
        draw(g,count,b.x,b.y,b.scale,1);
        g.outline(b.x,b.y,b.w,b.h,0xffefffff);
    }
    void sample(GuiGraphicsExtractor g,int x,int y,int w,int h){
        int n=collect(Minecraft.getInstance(),true);
        float k=Math.min(get(Option.SCALE)/100f*.48f,Math.min((float)w/width(n),(float)h/height(n)));
        draw(g,n,x+(w-width(n)*k)/2,y+(h-height(n)*k)/2,k,1);
    }
    private void draw(GuiGraphicsExtractor g,int count,float x,float y,float scale,float fade){
        float opacity=get(Option.OPACITY)*fade/100f;
        if(opacity<=0)return;
        float old=activeHudOpacity.get();
        activeHudOpacity.set(old*opacity);
        g.pose().pushMatrix();
        try{
            g.pose().translate(x,y);
            g.pose().scale(scale,scale);
            int w=width(count),h=height(count),cols=columns(count);
            if(on(Option.BACKGROUND)&&get(Option.ALPHA)>0)
                g.fill(0,0,w,h,(get(Option.ALPHA)*255/100<<24)|Themes.background(get(Option.FILL)));
            if(on(Option.BORDER))for(int i=0;i<get(Option.WIDTH);i++)
                g.outline(i,i,w-2*i,h-2*i,Themes.accent(0xff000000|get(Option.LINE)));
            for(int i=0;i<count;i++){
                int sx=7+i%cols*18,sy=7+i/cols*18;
                if(on(Option.BACKGROUND)&&get(Option.ALPHA)>0)
                    g.fill(sx,sy,sx+16,sy+16,(get(Option.ALPHA)*36/100<<24)|0xffffff);
                if(slots[i].isEmpty())continue;
                g.item(slots[i],sx,sy);
                g.itemDecorations(Minecraft.getInstance().font,slots[i],sx,sy);
            }
        }finally{
            g.pose().popMatrix();
            activeHudOpacity.set(old);
        }
    }
}
