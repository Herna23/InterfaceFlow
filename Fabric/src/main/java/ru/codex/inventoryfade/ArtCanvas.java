package ru.codex.inventoryfade;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import static ru.codex.inventoryfade.InventoryFade.Client.tr;

final class ArtCanvas {
    final Runnable undo;
    private final InventoryArt art;
    private int left,top,w,h,handleX,handleY,sx,sy,sw,sh;
    private double startX,startY;
    private boolean resize;
    boolean dragging;

    ArtCanvas(InventoryArt a){
        art=a;
        int m=a.mode,x=a.x,y=a.y,width=a.wide,height=a.tall,z=a.zoom;
        boolean enabled=a.enabled;
        undo=()->{a.mode=m;a.x=x;a.y=y;a.wide=width;a.tall=height;a.zoom=z;a.enabled=enabled;};
        if(m!=3){
            var r=a.currentBounds(172,162);
            a.x=Math.clamp(Math.round((r.x()+r.w()/2f)*100/172),0,100);
            a.y=Math.clamp(Math.round((r.y()+r.h()/2f)*100/162),0,100);
            a.wide=Math.clamp(Math.round(r.w()*100f/172),10,300);
            a.tall=Math.clamp(Math.round(r.h()*100f/162),10,300);
            a.zoom=100;
        }
        a.mode=3;a.enabled=true;
    }
    void reset(){art.x=art.y=50;art.wide=art.tall=art.zoom=100;}
    void zoom(double dy){art.zoom=Math.clamp(art.zoom+(int)Math.signum(dy)*5,25,300);}
    int toolbar(){return Math.max(4,top-24);}
    int inset(int width){return Math.max(5,(width-Math.max(420,w))/2);}
    void draw(GuiGraphicsExtractor g,Font font,int width,int height){
        float k=Math.min(2.25f,Math.min((width-28)/172f,(height-58)/162f));
        w=Math.max(1,Math.round(k*172));h=Math.max(1,Math.round(k*162));
        left=(width-w)/2;top=(height-h)/2-1;
        g.fill(0,0,width,height,0xf509101a);
        g.fill(left,top,left+w,top+h,0xff303944);
        boolean loaded=art.draw(g,left,top,w,h);
        var player=net.minecraft.client.Minecraft.getInstance().player;
        g.pose().pushMatrix();
        g.pose().translate(left,top);
        g.pose().scale(w/172f,h/162f);
        try{
            g.fill(23,5,74,77,0x80303944);
            g.outline(23,5,51,72,0xff7790a6);
            if(player!=null){
                for(var slot:player.inventoryMenu.slots){
                    if(!slot.isActive())continue;
                    int u=slot.x-2,v=slot.y-2;
                    art.cell(g,u,v);
                    if(slot.hasItem()){
                        g.item(slot.getItem(),u,v);
                        g.itemDecorations(font,slot.getItem(),u,v);
                    }
                }
            }
            g.text(font,net.minecraft.network.chat.Component.translatable("container.crafting").getString(),95,5,0xfff0f4ff);
            g.fill(132,33,141,35,0xffdceafa);
            for(int i=0;i<5;i++)g.fill(139+i,29+i,140+i,39-i,0xffdceafa);
        }finally{g.pose().popMatrix();}
        if(player!=null){
            int l=left+Math.round(23*k),t=top+Math.round(5*k);
            net.minecraft.client.gui.screens.inventory.InventoryScreen.extractEntityInInventoryFollowsMouse(
                g,l,t,left+Math.round(74*k),top+Math.round(77*k),Math.round(30*k),0.0625f,
                l+25*k,t+30*k,player);
        }
        if(!loaded){
            String hint=art.error.isEmpty()?tr("art.drop"):tr("art."+art.error);
            int mid=left+Math.round(132*k),v=top+Math.round(64*k);
            float scale=Math.min(1,72*k/Math.max(1,font.width(hint)));
            g.pose().pushMatrix();g.pose().translate(mid,v);g.pose().scale(scale,scale);
            g.centeredText(font,hint,0,0,0xff8ff8df);g.pose().popMatrix();
        }
        g.outline(left-1,top-1,w+2,h+2,0xff7d899f);
        var r=art.bounds(w,h,1,1);
        int x=left+r.x(),y=top+r.y();
        g.enableScissor(left-2,top-2,left+w+2,top+h+2);
        g.outline(x,y,r.w(),r.h(),0xff69f4c7);
        g.disableScissor();
        handleX=Math.min(left+w,x+r.w());handleY=Math.min(top+h,y+r.h());
        g.fill(handleX-5,handleY-5,handleX+5,handleY+5,0xff10212c);
        g.fill(handleX-3,handleY-3,handleX+3,handleY+3,0xff69f4c7);
        g.centeredText(font,art.wide+"% × "+art.tall+"%   •   "+art.zoom+"%",width/2,toolbar()+4,0xffeefaff);
        g.centeredText(font,tr("art.guide"),width/2,top+h+6,0xffc7d5dd);
        g.centeredText(font,"X "+art.x+"%   Y "+art.y+"%   •   Esc",width/2,top+h+17,0xff69f4c7);
    }
    void start(double x,double y){
        resize=Math.abs(x-handleX)<=7&&Math.abs(y-handleY)<=7;
        dragging=resize||x>=left&&x<=left+w&&y>=top&&y<=top+h;
        startX=x;startY=y;sx=art.x;sy=art.y;sw=art.wide;sh=art.tall;
    }
    void drag(double x,double y){
        if(!dragging)return;
        double dx=(x-startX)*100/w,dy=(y-startY)*100/h;
        if(resize){
            art.wide=Math.clamp(Math.round(sw+dx*200/art.zoom),10,300);
            art.tall=Math.clamp(Math.round(sh+dy*200/art.zoom),10,300);
        }else{
            art.x=Math.clamp(Math.round(sx+dx),0,100);
            art.y=Math.clamp(Math.round(sy+dy),0,100);
        }
    }
}



