package ru.codex.inventoryfade;

import java.util.Properties;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;


public final class BarStyle {
    static final InventoryArt bar=new InventoryArt("hotbar",false);
    static final InventoryArt selection=new InventoryArt("hotbar_selection",false);
    static boolean grid=true;
    static int base,focus,baseRgb=0x34485c,focusRgb=0x68ffda;
    static void bind(SettingsMenu menu){
        menu.info(2020,()->ru.codex.inventoryfade.InventoryFade.Client.tr("bar.editor"));
        menu.add(2014,"bar.base",0,2,0,()->base,n->base=n);
        menu.add(2015,"bar.baseRgb",0,0xffffff,0x34485c,()->baseRgb,n->baseRgb=n);
        menu.add(2016,"bar.focus",0,2,0,()->focus,n->focus=n);
        menu.add(2017,"bar.focusRgb",0,0xffffff,0x68ffda,()->focusRgb,n->focusRgb=n);
    }
    private static int num(Properties p,String k,int max,int def){
        try{return Math.clamp(Integer.parseInt(p.getProperty("bar."+k,"")),0,max);}
        catch(NumberFormatException e){return def;}
    }
    static void read(Properties p){
        grid=Boolean.parseBoolean(p.getProperty("bar.grid","true"));
        base=num(p,"base",2,0);focus=num(p,"focus",2,0);
        baseRgb=num(p,"baseRgb",0xffffff,0x34485c);
        focusRgb=num(p,"focusRgb",0xffffff,0x68ffda);
        for(Style[] group:styles)for(Style style:group)style.read(p);
        bar.file=p.getProperty("bar.file","");
        selection.file=p.getProperty("bar.selection","");
    }
    static void write(Properties p){
        for(Style[] group:styles)for(Style style:group)style.write(p);
        p.setProperty("bar.grid",""+grid);
        p.setProperty("bar.base",""+base);
        p.setProperty("bar.focus",""+focus);
        p.setProperty("bar.baseRgb",""+baseRgb);
        p.setProperty("bar.focusRgb",""+focusRgb);
        p.setProperty("bar.file",bar.file);
        p.setProperty("bar.selection",selection.file);
    }

    static final int[] DEFAULT={0,0,100,100,100,0,0,0,0};
    static final class Style {
        final int layer,slot;
        final InventoryArt image;
        int[] values=DEFAULT.clone();
        int mode,rgb;
        Style(int layer,int slot){
            this.layer=layer;this.slot=slot;
            image=slot==0?(layer==0?bar:selection):new InventoryArt("slot_"+layer+"_"+slot,false);
        }
        int mode(){return slot!=0?mode:layer==0?base:focus;}
        void mode(int n){if(slot!=0)mode=n;else if(layer==0)base=n;else focus=n;}
        int color(){return slot!=0?rgb:layer==0?baseRgb:focusRgb;}
        void color(int n){if(slot!=0)rgb=n;else if(layer==0)baseRgb=n;else focusRgb=n;}
        String prefix(){return "style."+layer+"."+slot+".";}
        void read(Properties p){
            String k=prefix();
            if(slot!=0){
                mode=num(p,k+"mode",2,0);
                rgb=num(p,k+"rgb",0xffffff,layer==0?0x34485c:0x68ffda);
                String name=p.getProperty("bar."+k+"file","");
                image.file=InventoryArt.valid(name)?name:"";
            }
            for(int i=0;i<values.length;i++){
                int min=i<2?-100:i<4?5:0;
                int max=i==7||i==8?99-values[i-2]:i>=5?99:i==2||i==3?400:100;
                try{values[i]=Math.clamp(Integer.parseInt(p.getProperty("bar."+k+i,"")),min,max);}
                catch(NumberFormatException e){values[i]=DEFAULT[i];}
            }
        }
        void write(Properties p){
            String k="bar."+prefix();
            if(slot!=0){
                p.setProperty(k+"mode",""+mode);
                p.setProperty(k+"rgb",""+rgb);
                p.setProperty(k+"file",image.file);
            }
            for(int i=0;i<values.length;i++)p.setProperty(k+i,""+values[i]);
        }
        boolean paint(GuiGraphicsExtractor g,int x,int y,int w,int h,int slice){
            if(mode()==0)return false;
            int[] a=values;
            if(a[4]==0)return true;
            int dw=Math.max(1,Math.round(w*a[2]/100f)),dh=Math.max(1,Math.round(h*a[3]/100f));
            int dx=x+Math.round((w-dw)/2f+w*a[0]/100f),dy=y+Math.round((h-dh)/2f+h*a[1]/100f);
            boolean clip=dx<x||dy<y||dx+dw>x+w||dy+dh>y+h;
            if(clip)g.enableScissor(x,y,x+w,y+h);
            try{
                if(mode()==2){
                    InventoryArt src=image;
                    if(slot!=0&&image.file.isEmpty()){
                        src=styles[layer][0].image;
                        if(layer==0)slice=slot-1;
                    }
                    return src.sprite(g,dx,dy,dw,dh,slice,this);
                }
                int c=color(),op=a[4];
                if(layer==1){
                    g.outline(dx,dy,dw,dh,(255*op/100<<24)|c);
                    if(dw>3&&dh>3)g.outline(dx+1,dy+1,dw-2,dh-2,(255*op/100<<24)|c);
                    if(dw>4&&dh>4)g.fill(dx+2,dy+2,dx+dw-2,dy+dh-2,(48*op/100<<24)|c);
                }else{
                    g.fill(dx,dy,dx+dw,dy+dh,(208*op/100<<24)|c);
                    g.outline(dx,dy,dw,dh,(255*op/100<<24)|c);
                    if(dw>2&&dh>2)g.fill(dx+1,dy+1,dx+dw-1,dy+2,80*op/100<<24|0xffffff);
                }
                return true;
            }finally{if(clip)g.disableScissor();}
        }
    }
    static final Style[][] styles=new Style[2][10];
    static {for(int i=0;i<2;i++)for(int j=0;j<=9;j++)styles[i][j]=new Style(i,j);}
    static Style resolved(int layer,int index){
        return index>=0&&index<9&&styles[layer][index+1].mode!=0?styles[layer][index+1]:styles[layer][0];
    }
    private static final Identifier BAR=Identifier.withDefaultNamespace("hud/hotbar");
    private static final Identifier FRAME=Identifier.withDefaultNamespace("hud/hotbar_selection");
    public static boolean replace(GuiGraphicsExtractor g,Identifier id,int x,int y,int w,int h){
        if(BAR.equals(id)){
            if(base==0){
                boolean any=false;
                for(int i=1;i<=9;i++)if(styles[0][i].mode!=0){any=true;break;}
                if(!any)return false;
            }
            drawBar(g,x,y,w,h);return true;
        }
        if(!FRAME.equals(id))return false;
        var player=net.minecraft.client.Minecraft.getInstance().player;
        return player!=null&&selectionFrame(g,player.getInventory().getSelectedSlot(),x,y,w,h);
    }
    private static void common(GuiGraphicsExtractor g,int x,int y,int w,int h){
        if(!styles[0][0].paint(g,x,y,w,h,-1))
            g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,BAR,x,y,w,h,0xffffffff);
    }
    static void drawBar(GuiGraphicsExtractor g,int x,int y,int w,int h){
        int cursor=x;
        for(int i=0;i<9;i++){
            Style s=styles[0][i+1];
            if(s.mode==0)continue;
            int left=x+1+i*20;
            if(left>cursor){
                g.enableScissor(cursor,y,left,y+h);
                try{common(g,x,y,w,h);}finally{g.disableScissor();}
            }
            if(!s.paint(g,left,y,20,h,-1)){
                g.enableScissor(left,y,left+20,y+h);
                try{common(g,x,y,w,h);}finally{g.disableScissor();}
            }
            cursor=left+20;
        }
        if(cursor==x)common(g,x,y,w,h);
        else if(cursor<x+w){
            g.enableScissor(cursor,y,x+w,y+h);
            try{common(g,x,y,w,h);}finally{g.disableScissor();}
        }
        // Dividers belong to the slot layout, never to the transformed artwork.
        if(grid&&(base!=0||cursor!=x)){
            g.outline(x,y,w,h,EDGE);
            g.outline(x+1,y+1,w-2,h-2,LIGHT);
            for(int i=1;i<9;i++){
                int edge=x+1+20*i;
                g.fill(edge-1,y+1,edge,y+h-1,EDGE);
                g.fill(edge,y+1,edge+1,y+h-1,LIGHT);
            }
        }
    }
    private static final int EDGE=0xed080c13,LIGHT=0xaee6efff;
    private static void highlight(GuiGraphicsExtractor g,int x,int y,Style style){
        // Fixed strokes leave the central 16x16 clear for items.
        int color=style.mode()==1?0xff000000|style.color():0xffffffff;
        g.outline(x,y,20,20,0xff070a0f);
        g.outline(x+1,y+1,18,18,color);
        for(int a=x+1;a<=x+16;a+=15){
            g.fill(a,y+1,a+3,y+2,0xffffffff);
            g.fill(a,y+18,a+3,y+19,0xffffffff);
        }
    }
    private static boolean selectionFrame(GuiGraphicsExtractor g,int slot,int x,int y,int w,int h){
        Style s=resolved(1,slot);
        if(!s.paint(g,x,y,w,h,-1))return false;
        if(grid)highlight(g,x+(w-20)/2,y+2,s);
        return true;
    }
    static void preview(GuiGraphicsExtractor g,int x,int y,int selected,boolean vertical){
        if(!vertical){
            drawBar(g,x,y,182,22);
            int sx=x+selected*20-1;
            if(!selectionFrame(g,selected,sx,y-1,24,23))
                g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,FRAME,sx,y-1,24,23,0xffffffff);
        }else for(int i=0;i<9;i++)cell(g,x+2,y+1+i*20,i,i==selected,0xff888888,0xaa161616);
    }
    static void cell(GuiGraphicsExtractor g,int x,int y,int slot,boolean selected,int frame,int inner){
        Style s=resolved(0,slot);
        boolean custom=s.paint(g,x,y,20,20,s.slot==0?slot:-1);
        if(!custom){
            g.fill(x,y,x+20,y+20,frame);
            if(frame!=inner)g.fill(x+1,y+1,x+19,y+19,inner);
        }
        if(grid){
            g.outline(x,y,20,20,EDGE);
            g.fill(x+1,y+1,x+19,y+2,LIGHT);
            g.fill(x+1,y+2,x+2,y+19,LIGHT);
        }
        if(selected){
            Style cursor=resolved(1,slot);
            boolean painted=cursor.paint(g,x-1,y-1,22,22,-1);
            if(grid)highlight(g,x,y,cursor);
            else if(!painted&&custom)g.outline(x,y,20,20,0xffffffff);
        }
    }
}



