package ru.codex.inventoryfade;

import java.nio.file.Path;
import java.util.Properties;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import static ru.codex.inventoryfade.InventoryFade.Client.tr;
import static ru.codex.inventoryfade.BarStyle.*;

final class BarEditor {
    private final Properties before=new Properties();
    private int layer,slot,selected,tab,drag=-1,startX,startY,initialX,initialY,initialW,initialH;
    private int left,top,w,h,pw,ph,px,py,sliderX,sliderWidth;
    private static final int TEXT=0xffeaf0fb,MUTED=0xffacb9cf,ACCENT=0xff78ebce;
    private static final String[] NAMES={"X","Y","art.wide","art.tall","art.opacity","crop.l","crop.t","crop.r","crop.b","R","G","B"};
    BarEditor(int target){
        BarStyle.write(before);
        layer=target==2?1:0;
        var player=net.minecraft.client.Minecraft.getInstance().player;
        if(player!=null)selected=player.getInventory().getSelectedSlot();
    }
    void undo(){BarStyle.read(before);}
    private Style current(){return styles[layer][slot];}
    private Style effective(){return slot==0?current():resolved(layer,slot-1);}
    private Style editable(){
        Style s=current();
        if(s.mode()==0){
            Style parent=styles[layer][0];
            if(slot!=0){s.values=parent.values.clone();s.color(parent.color());}
            s.mode(parent.mode()==0?1:parent.mode());
        }
        return s;
    }
    ColorPicker picker(){
        return new ColorPicker(effective().color(),rgb->{
            Style s=editable();s.mode(1);s.color(rgb);tab=2;
        });
    }
    void file(Path path){
        Style s=current();
        s.image.choose(77,path);
        if(s.image.error.isEmpty()&&!s.image.file.isEmpty())s.mode(2);
    }
    private int get(int id){
        Style s=effective();
        return id<9?s.values[id]:s.color()>>((11-id)*8)&255;
    }
    private int min(int id){return id<2?-100:id<4?5:0;}
    private int max(int id){
        if(id>=9)return 255;
        if(id>=5)return 99-get(id<7?id+2:id-2);
        return id==2||id==3?400:100;
    }
    private void set(int id,int value){
        Style s=editable();
        value=Math.clamp(value,min(id),max(id));
        if(id<9)s.values[id]=value;
        else{
            int shift=(11-id)*8;
            s.color((s.color()&~(255<<shift))|(value<<shift));
            s.mode(1);
        }
    }
    void zoom(double dy){
        int delta=(int)Math.signum(dy)*5;
        set(2,get(2)+delta);set(3,get(3)+delta);
    }
    void release(){drag=-1;}
    void move(double mx,double my){
        if(drag<0)return;
        if(drag<12){
            set(drag,min(drag)+(int)Math.round((mx-sliderX)*(max(drag)-min(drag))/sliderWidth));
            return;
        }
        double dx=(mx-startX)*100.0/pw,dy=(my-startY)*100.0/ph;
        if(drag==12){set(0,initialX+(int)Math.round(dx));set(1,initialY+(int)Math.round(dy));}
        else{set(2,initialW+(int)Math.round(dx*2));set(3,initialH+(int)Math.round(dy*2));}
    }
    private static boolean inside(double x,double y,int a,int b,int width,int height){
        return x>=a&&x<a+width&&y>=b&&y<b+height;
    }
    private static boolean button(GuiGraphicsExtractor g,Font f,double x,double y,int a,int b,int width,String title,boolean active){
        boolean over=inside(x,y,a,b,width,15);
        if(g==null)return over;
        g.fill(a,b,a+width,b+15,over?0xff40526a:active?0xff21463f:0xff243145);
        if(active)g.fill(a,b+14,a+width,b+15,ACCENT);
        g.centeredText(f,f.plainSubstrByWidth(title,width-2),a+width/2,b+4,active?ACCENT:TEXT);
        return false;
    }
    // Return 1 for Apply and -1 for Cancel.
    int panel(GuiGraphicsExtractor g,Font f,int width,int height,double mx,double my){
        w=Math.min(width-8,488);h=Math.min(height-6,292);
        left=(width-w)/2;top=(height-h)/2;
        int x=left+5,y=top+4,span=w-10;
        if(g!=null){
            g.fill(0,0,width,height,0xe0070b12);
            g.fill(left,top,left+w,top+h,0xff131c2a);
            g.outline(left,top,w,h,0xff394960);
        }
        int half=(span-4)/2;
        for(int i=0;i<2;i++)if(button(g,f,mx,my,x+i*(half+4),y,half,tr(i==0?"bar.base":"bar.focus"),layer==i)){
            layer=i;release();return 0;
        }
        y+=18;
        int step=(span-59)/9;
        if(button(g,f,mx,my,x,y,56,tr("be.all"),slot==0))slot=0;
        for(int i=0;i<9;i++)if(button(g,f,mx,my,x+59+i*step,y,step-2,""+(i+1),slot==i+1)){
            selected=i;slot=i+1;
        }
        y+=18;
        int panelH=h-137;
        int scale=Math.max(1,Math.min((span-8)/182,panelH/24));
        int bx=x+(span-182*scale)/2,by=y+(panelH-22*scale)/2;
        if(g!=null){
            g.fill(x,y,x+span,y+panelH,0xff0b111c);
            g.pose().pushMatrix();
            g.pose().translate(bx,by);g.pose().scale(scale,scale);
            try{BarStyle.preview(g,0,0,selected,false);}finally{g.pose().popMatrix();}
        }
        px=layer==1?bx+(selected*20-1)*scale:slot==0?bx:bx+(1+selected*20)*scale;
        py=by-(layer==1?scale:0);
        pw=(layer==1?24:slot==0?182:20)*scale;
        ph=(layer==1?23:22)*scale;
        if(g!=null){
            g.outline(px-1,py-1,pw+2,ph+2,0xaa72d7c4);
            g.fill(px+pw-3,py+ph-3,px+pw+2,py+ph+2,ACCENT);
        }else if(inside(mx,my,x,y,span,panelH)){
            boolean corner=Math.abs(mx-px-pw)<5&&Math.abs(my-py-ph)<5;
            if(!corner&&!inside(mx,my,px,py,pw,ph)){
                selected=Math.clamp((int)((mx-bx)/scale)/20,0,8);
                if(slot!=0)slot=selected+1;
                return 0;
            }
            drag=corner?13:12;startX=(int)mx;startY=(int)my;
            initialX=get(0);initialY=get(1);initialW=get(2);initialH=get(3);
            return 0;
        }
        y+=panelH+2;
        int unit=span/4;
        for(int i=0;i<3;i++){
            String label=i==0&&slot!=0?tr("be.inherit"):tr("bar.base"+i);
            if(button(g,f,mx,my,x+i*unit,y,unit-2,label,current().mode()==i)){
                if(i==1)return 2;
                if(i!=0)editable();
                current().mode(i);tab=i==1?2:0;
            }
        }
        if(button(g,f,mx,my,x+unit*3,y,unit,tr("be.file"),false))file(null);
        y+=17;
        for(int i=0;i<3;i++)if(button(g,f,mx,my,x+i*span/3,y,span/3-2,tr("be.tab"+i),tab==i))tab=i;
        y+=17;
        for(int i=0;i<4;i++){
            int id=tab==0?i:tab==1?5+i:i==3?4:9+i;
            int a=x+(i%2)*(half+4),b=y+i/2*16;
            int n=get(id),lo=min(id),hi=max(id);
            if(g!=null){
                g.fill(a,b,a+half,b+15,0xff1e2b40);
                int length=hi==lo?0:Math.round(half*(n-lo)/(float)(hi-lo));
                g.fill(a,b+13,a+length,b+15,ACCENT);
                String label=NAMES[id];
                g.text(f,label.length()==1?label:tr(label),a+3,b+2,TEXT);
                String number=n+(id<9?"%":"");
                g.text(f,number,a+half-3-f.width(number),b+2,ACCENT);
            }else if(inside(mx,my,a,b,half,15)){
                sliderX=a;sliderWidth=half-1;drag=id;move(mx,my);return 0;
            }
        }
        y+=33;
        if(inside(mx,my,x,y,82,11)&&g==null)return 2;
        if(inside(mx,my,x+span-78,y,78,11)&&g==null)grid=!grid;
        if(g!=null){
            Style s=effective();
            String label=s.image.error.isEmpty()?(s.image.file.isEmpty()?tr("art.drop"):s.image.file):tr("art."+s.image.error);
            g.fill(x,y+1,x+9,y+10,0xff000000|s.color());
            g.text(f,String.format(java.util.Locale.ROOT,"#%06X",s.color()),x+13,y+1,ACCENT);
            g.text(f,f.plainSubstrByWidth(label,span-165),x+79,y+1,MUTED);
            g.fill(x+span-78,y,x+span,y+11,grid?0xff21463f:0xff293245);
            g.centeredText(f,tr("be.grid")+" "+tr(grid?"on":"off"),x+span-39,y+1,grid?ACCENT:TEXT);
        }
        y+=12;
        if(button(g,f,mx,my,x,y,span/3-2,tr("be.cancel"),false))return -1;
        if(button(g,f,mx,my,x+span/3,y,span/3-2,tr("art.reset"),false)){
            Style s=current();s.mode(0);s.image.file="";s.image.error="";
            s.values=DEFAULT.clone();s.color(layer==0?0x34485c:0x68ffda);
        }
        if(button(g,f,mx,my,x+2*span/3,y,span/3,tr("apply"),true))return 1;
        return 0;
    }
}

