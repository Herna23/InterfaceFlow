package ru.codex.inventoryfade;

import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import static ru.codex.inventoryfade.InventoryFade.Client.*;

/** One continuous magnification envelope per visible slot. Coordinates are local to the hotbar. */
final class HotbarDock {
    boolean enabled;
    int zoom=145, radius=2, duration=160, lift=2, gap=1;
    private final float[] from=new float[9], weight=new float[9], scale=new float[9], center=new float[9];
    private int count, selected=-1;
    private long start;
    private float extent;

    void bind(SettingsMenu menu){
        menu.toggle(70,"dock.enabled",false,()->enabled,n->{enabled=n;reset();});
        menu.add(71,"dock.zoom",100,200,145,()->zoom,n->zoom=n);
        menu.add(72,"dock.radius",0,4,2,()->radius,n->radius=n);
        menu.add(73,"dock.duration",0,800,160,()->duration,n->duration=n);
        menu.add(74,"dock.lift",0,12,2,()->lift,n->lift=n);
        menu.add(75,"dock.gap",0,5,1,()->gap,n->gap=n);
    }
    void read(Properties p){
        enabled=Boolean.parseBoolean(p.getProperty("dock.enabled"));
        zoom=number(p,"zoom",100,200,145);
        radius=number(p,"radius",0,4,2);
        duration=number(p,"duration",0,800,160);
        lift=number(p,"lift",0,12,2);
        gap=number(p,"gap",0,5,1);
        reset();
    }
    private int number(Properties p,String name,int lo,int hi,int fallback){
        try{return Math.clamp(Integer.parseInt(p.getProperty("dock."+name)),lo,hi);}
        catch(NumberFormatException ex){return fallback;}
    }
    void write(Properties p){
        p.setProperty("dock.enabled",Boolean.toString(enabled));
        p.setProperty("dock.zoom",Integer.toString(zoom));
        p.setProperty("dock.radius",Integer.toString(radius));
        p.setProperty("dock.duration",Integer.toString(duration));
        p.setProperty("dock.lift",Integer.toString(lift));
        p.setProperty("dock.gap",Integer.toString(gap));
    }
    void reset(){count=0;selected=-1;start=0;}
    int size(){return count;}
    int focus(){return selected;}
    float center(int i){return center[i];}
    float scale(int i){return scale[i];}
    float extent(){return extent;}
    private float height(int i){return 10*(scale[i]-1)+lift*weight[i];}
    private float target(int i){
        if(selected<0)return 0;
        float distance=Math.abs(i-selected)/(radius+1f);
        return distance>=1?0:1-distance*distance*(3-2*distance);
    }
    private void advance(long now){
        float t=timing.elapsed((now-start)/1e6f,duration);
        for(int i=0;i<count;i++)weight[i]=from[i]+(target(i)-from[i])*t;
    }
    void layout(int n,int focus,long now){
        if(count!=n||start==0){
            count=n;selected=focus;start=now;
            for(int i=0;i<n;i++)from[i]=target(i);
        }else if(selected!=focus){
            advance(now);
            System.arraycopy(weight,0,from,0,count);
            selected=focus;
            start=now;
        }
        advance(now);
        float length=0;
        for(int i=0;i<n;i++){
            scale[i]=1+(zoom-100)*.01f*weight[i];
            if(i>0)length+=gap*Math.max(weight[i-1],weight[i]);
            center[i]=length+10*scale[i];
            length+=20*scale[i];
        }
        extent=length/2;
        for(int i=0;i<n;i++)center[i]-=extent;
    }

    void draw(GuiGraphicsExtractor g,Minecraft mc,long now,boolean dynamic,boolean vertical,
              float cx,float cy,float sx,float sy,boolean left){
        var inv=mc.player.getInventory();
        int n=dynamic?visibleIcons.size():9;
        int focus=dynamic?visibleIcons.indexOf(selectedIcon):inv.getSelectedSlot();
        layout(n,focus,now);
        ItemStack off=mc.player.getOffhandItem();
        boolean attack=mc.options.attackIndicator().get()==net.minecraft.client.AttackIndicatorStatus.HOTBAR;
        float outer=extent;
        if(dynamic)for(BarIcon icon:icons){
            int i=visibleIcons.indexOf(icon);
            float pos=icon.position(now)+(i<0?0:center[i]-icon.target);
            outer=Math.max(outer,Math.abs(pos)+10*icon.scale(now)*(i<0?1:scale[i]));
        }
        float min=-outer-(left?off.isEmpty()?0:24:attack?16:0);
        float max=outer+(left?attack?16:0:off.isEmpty()?0:24);
        float cross=20*zoom/100f-10+lift;
        float along=vertical?sy:sx;
        float fit=Math.min(1,(vertical?g.guiHeight()-2:g.guiWidth()-2)/Math.max(1,(max-min)*along));
        sx*=fit;sy*=fit;
        if(vertical){
            cx=inside(cx,10*sx,g.guiWidth()-cross*sx);
            cy=inside(cy,-min*sy,g.guiHeight()-max*sy);
        }else{
            cx=inside(cx,-min*sx,g.guiWidth()-max*sx);
            cy=inside(cy,cross*sy,g.guiHeight()-10*sy);
        }
        g.pose().pushMatrix();
        try{
            g.pose().translate(cx,cy);
            g.pose().scale(sx,sy);
            if(dynamic)for(BarIcon icon:icons)if(!icon.used)
                drawIcon(g,mc,icon.stack,icon.amount,icon.position(now),icon.scale(now),false,icon.slot);
            // The focused tile is painted last while icons are crossing.
            for(int j=0;j<=n;j++){
                int i=j==n?focus:j;
                if(i<0||j<n&&i==focus)continue;
                BarIcon icon=dynamic?visibleIcons.get(i):null;
                ItemStack stack=dynamic?icon.stack:inv.getItem(i);
                float pos=center[i]+(dynamic?icon.position(now)-icon.target:0);
                float k=scale[i]*(dynamic?icon.scale(now):1);
                float rise=height(i);
                g.pose().pushMatrix();
                g.pose().translate(vertical?rise:0,vertical?0:-rise);
                drawIcon(g,mc,stack,dynamic?icon.amount:stack.getCount(),pos,k,i==focus,i==focus?inv.getSelectedSlot():dynamic?icon.slot:i);
                g.pose().popMatrix();
            }
            if(!off.isEmpty())drawIcon(g,mc,off,off.getCount(),(left?-1:1)*(outer+14),1,false,-1);
            float strength=mc.player.getAttackStrengthScale(0);
            if(attack&&strength<1&&n>0){
                int pos=Math.round((left?1:-1)*(outer+12));
                int x=vertical?0:pos,y=vertical?pos:0;
                g.fill(x-3,y-9,x+3,y+9,0xbb111111);
                g.fill(x-2,y+9-(int)(18*strength),x+2,y+9,0xffffffff);
            }
        }finally{g.pose().popMatrix();}
    }
    private static float inside(float pos,float min,float max){
        return min>max?(min+max)/2:Math.clamp(pos,min,max);
    }

    void preview(GuiGraphicsExtractor g,int x,int y,int w,int h){
        long now=System.nanoTime();
        int step=(int)(now/950_000_000L%8);
        int focus=step>4?8-step:step;
        layout(5,enabled?focus:-1,now);
        float k=Math.min((w-4)/(extent*2),h/(enabled?20*zoom/100f+lift:20));
        g.pose().pushMatrix();
        try{
            g.pose().translate(x+w/2f,y+h-10*k);
            g.pose().scale(k,k);
            for(int i=0;i<5;i++){
                g.pose().pushMatrix();
                g.pose().translate(center[i],-height(i));
                g.pose().scale(scale[i],scale[i]);
                g.fill(-10,-10,10,10,i==focus?0xff77e3cd:0xff52657b);
                g.fill(-9,-9,9,9,0xff202b3c);
                var player=Minecraft.getInstance().player;
                var item=player==null?ItemStack.EMPTY:player.getInventory().getItem(i);
                if(item.isEmpty())g.text(Minecraft.getInstance().font,Integer.toString(i+1),-3,-4,0xffedf3ff);
                else g.item(item,-8,-8);
                g.pose().popMatrix();
            }
        }finally{g.pose().popMatrix();}
    }
}



