package ru.codex.inventoryfade;

import java.util.Properties;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import static ru.codex.inventoryfade.InventoryFade.Client.*;

/** Visual timing only. Never delays Minecraft clicks, inventory updates or input. */
final class MotionTiming {
    boolean enabled=true;
    int rate=100, curve;
    int remove=220, close=180, noticeIn=220, noticeOut=220, pickup=90, place=200;

    void bind(SettingsMenu menu){
        menu.toggle(61,"anim.enabled",true,()->enabled,n->enabled=n);
        menu.add(62,"anim.rate",25,300,100,()->rate,n->rate=n);
        menu.add(63,"anim.curve",0,3,0,()->curve,n->curve=n);
        menu.add(64,"anim.remove",0,1500,220,()->remove,n->remove=n);
        menu.add(65,"anim.close",0,1500,180,()->close,n->close=n);
        menu.add(66,"anim.in",0,1500,220,()->noticeIn,n->noticeIn=n);
        menu.add(67,"anim.out",0,1500,220,()->noticeOut,n->noticeOut=n);
        menu.add(68,"anim.pickup",0,500,90,()->pickup,n->pickup=n);
        menu.add(69,"anim.place",0,1500,200,()->place,n->place=n);
    }

    private int read(Properties p,String key,int fallback,int min,int max){
        try{return Math.clamp(Integer.parseInt(p.getProperty("anim."+key)),min,max);}
        catch(NumberFormatException e){return fallback;}
    }
    void read(Properties p){
        // Existing global keys remain readable for profiles from alpha.2.
        speed=read(p,"bar",speed,0,500);
        slotMillis=read(p,"slots",slotMillis,0,500);
        dragMillis=read(p,"drag",dragMillis,0,100);
        ramp=read(p,"highlight",ramp,0,500);
        motion=Boolean.parseBoolean(p.getProperty("anim.items",Boolean.toString(motion)));
        enabled=!"false".equalsIgnoreCase(p.getProperty("anim.enabled"));
        rate=read(p,"rate",100,25,300);
        curve=read(p,"curve",0,0,3);
        remove=read(p,"remove",speed,0,1500);
        close=read(p,"close",side.get(SideInventory.Option.TIME),0,1500);
        noticeIn=read(p,"in",220,0,1500);
        noticeOut=read(p,"out",220,0,1500);
        pickup=read(p,"pickup",90,0,500);
        place=read(p,"place",slotMillis,0,1500);
    }
    void write(Properties p){
        p.setProperty("anim.bar",Integer.toString(speed));
        p.setProperty("anim.slots",Integer.toString(slotMillis));
        p.setProperty("anim.drag",Integer.toString(dragMillis));
        p.setProperty("anim.highlight",Integer.toString(ramp));
        p.setProperty("anim.items",Boolean.toString(motion));
        p.setProperty("anim.enabled",Boolean.toString(enabled));
        p.setProperty("anim.rate",Integer.toString(rate));
        p.setProperty("anim.curve",Integer.toString(curve));
        p.setProperty("anim.remove",Integer.toString(remove));
        p.setProperty("anim.close",Integer.toString(close));
        p.setProperty("anim.in",Integer.toString(noticeIn));
        p.setProperty("anim.out",Integer.toString(noticeOut));
        p.setProperty("anim.pickup",Integer.toString(pickup));
        p.setProperty("anim.place",Integer.toString(place));
    }
    int ms(int base){
        return !enabled||base<=0?0:Math.max(1,Math.round(base*100f/rate));
    }
    float ease(float t){
        t=Math.clamp(t,0f,1f);
        return switch(curve){
            case 1 -> t;
            case 2 -> 1-(1-t)*(1-t)*(1-t);
            case 3 -> t*t*t;
            default -> t*t*(3-2*t);
        };
    }
    float elapsed(float millis,int base){
        int duration=ms(base);
        return duration==0?1:ease(millis/duration);
    }
    float notice(long age,long left,int lifetime){
        float k=Math.min(1f,lifetime/(float)Math.max(1,ms(noticeIn)+ms(noticeOut)));
        return Math.min(elapsed(age/k,noticeIn),elapsed(left/k,noticeOut));
    }

    private ItemStack sample;
    private long sampleStart;
    private int sampleId=-1;
    void preview(GuiGraphicsExtractor g,int x,int y,int w,int id){
        if(sample==null)sample=new ItemStack(Items.EMERALD);
        int base=switch(id){
            case 64 -> remove;
            case 65 -> close;
            case 66 -> noticeIn;
            case 67 -> noticeOut;
            case 68 -> pickup;
            case 69 -> place;
            case 2 -> speed;
            case 15 -> ramp;
            case 40 -> dragMillis;
            case 53 -> side.get(SideInventory.Option.TIME);
            default -> slotMillis;
        };
        if(!motion&&(id==38||id==39||id==40||id==68||id==69))base=0;
        int duration=ms(base);
        long now=System.nanoTime();
        if(sampleId!=id){sampleId=id;sampleStart=now;}
        long tick=(now-sampleStart)/1_000_000L%(duration+900);
        float t=tick<250?0:duration==0?1:ease((tick-250)/(float)duration);
        boolean shrink=id==64||id==65||id==67;
        float scale=shrink?1-t:id==66?t:1;
        int end=x+w-76;
        g.fill(x,y,x+20,y+20,0xff304458);
        g.fill(x+20,y+9,end,y+11,0xff304458);
        g.fill(end,y,end+20,y+20,0xff304458);
        g.text(net.minecraft.client.Minecraft.getInstance().font,duration+" ms",end+25,y+6,0xff77e3cd);
        if(scale<=.001f)return;
        g.pose().pushMatrix();
        try{
            g.pose().translate(x+10+(end-x)*t,y+10);
            g.pose().scale(scale,scale);
            g.item(sample,-8,-8);
        }finally{g.pose().popMatrix();}
    }
}
