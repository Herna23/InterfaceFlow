package ru.codex.inventoryfade;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** F8-only artwork and palette. Does not participate in HUD or input layout. */
final class MenuSkin {
    private static final MenuSkin ARCTIC=new MenuSkin("arctic",0x080F1D,0x101D30,0x3BE4DB,0x58AFFF,0xE4F4FF,0x124355,0x173758,0x103148);
    private static final MenuSkin SAKURA=new MenuSkin("sakura",0x100D1B,0x21182B,0xF47CBF,0xA9DFFF,0xF7EAF5,0x612744,0x34324A,0x391E37);
    private static final MenuSkin ASTRAL=new MenuSkin("astral",0x100B24,0x21163C,0xB77BFF,0x63C9FF,0xF1E9FF,0x493079,0x293963,0x271844);
    private static final MenuSkin CRIMSON=new MenuSkin("crimson",0x170B0B,0x291313,0xFF7848,0xE43B55,0xFFEDE5,0x6B291E,0x55202B,0x411517);
    private static final MenuSkin EMERALD=new MenuSkin("emerald",0x0B1512,0x14251F,0xA5D66D,0x43C7A0,0xECF9E7,0x345931,0x1C493F,0x173D30);
    static MenuSkin current(){return switch(Themes.preset){case 0->ARCTIC;case 1->SAKURA;case 2->ASTRAL;case 3->CRIMSON;case 4->EMERALD;default->null;};}
    final int base,panel,accent,secondary,text;
    private final Identifier scene,icons;
    private final int selected,highlight,selectedEnd;
    private boolean ready;
    private MenuSkin(String name,int base,int panel,int accent,int secondary,int text,int selected,int highlight,int selectedEnd){
        this.selected=selected|0xff000000;this.highlight=highlight|0xff000000;this.selectedEnd=selectedEnd|0xff000000;
        this.base=base|0xff000000;this.panel=panel|0xff000000;this.accent=accent|0xff000000;
        this.secondary=secondary|0xff000000;this.text=text|0xff000000;
        scene=Identifier.fromNamespaceAndPath("inventoryfade","textures/"+name+".png");
        icons=Identifier.fromNamespaceAndPath("inventoryfade","icons/"+name);
    }
    private static int alpha(int c,int a){return (a<<24)|(c&0xffffff);}
    private static void image(GuiGraphicsExtractor g,Identifier id,int x,int y,int w,int h,float l,float r,float t,float b){
        var view=Minecraft.getInstance().getTextureManager().getTexture(id).getTextureView();
        g.blit(view,RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR),x,y,x+w,y+h,l,r,t,b);
    }
    void background(GuiGraphicsExtractor g,int x,int y,int w,int h,int body){
        if(this==EMERALD)image(g,scene,x,y,w,h,0,1,0,1);
        else if(this==CRIMSON){
            int split=body-x+16;
            float edge=.147f+split*941f/(h*1672f);
            image(g,scene,x,y,split,h,.147f,edge,0,1);
            image(g,scene,x+split,y,w-split,h,edge,1,0,1);
        }else if(this==ASTRAL)image(g,scene,x,y,w,h,.062f,1,.043f,.955f);
        else if(this==SAKURA)image(g,scene,x,y,w,h,.038f,1,0,.934f);
        else image(g,scene,x,y,w,h,.027f,1,.028f,.972f);
        int side=body-x;
        for(int j=0;j<side;j++){
            float t=(float)j/side;
            int a=(int)(222*Math.clamp((.81f-t)*2.6f,0f,1f)+20);
            g.fill(x+j,y,x+j+1,y+h,alpha(base,a));
        }
        for(int j=0;j<14;j++){
            g.fillGradient(body-14+j,y,body-13+j,y+h,alpha(base,128*j/14),alpha(base,219*j/14));
        }
        g.fillGradient(body,y,x+w,y+h,alpha(base,128),alpha(base,219));
        g.outline(x,y,w,h,alpha(secondary,115));
        for(int i:new int[]{x,x+w-18})for(int j:new int[]{y,y+h-1})g.fill(i,j,i+18,j+1,accent);
    }
    void card(GuiGraphicsExtractor g,int x,int y,int w,int h,boolean active,boolean hover){
        int edge=active?accent:hover?secondary:alpha(secondary,82);
        int fill=active?selected:hover?highlight:alpha(panel,229);
        g.fillGradient(x+1,y+1,x+w-1,y+h-1,fill,active?selectedEnd:alpha(base,230));
        g.fill(x+2,y,x+w-2,y+1,edge);
        g.fill(x+2,y+h-1,x+w-2,y+h,edge);
        g.fill(x,y+2,x+1,y+h-2,edge);g.fill(x+w-1,y+2,x+w,y+h-2,edge);
        for(int a:new int[]{x+1,x+w-2})for(int b:new int[]{y+1,y+h-2})g.fill(a,b,a+1,b+1,edge);
        if(active||hover)g.fill(x+1,y+2,x+3,y+h-2,active?accent:secondary);
    }
    void banner(GuiGraphicsExtractor g,int x,int y,int w,int h){
        if(this==EMERALD)image(g,scene,x,y,w,h,.411f,1,.225f,.456f);
        else if(this==ASTRAL){
            g.fill(x,y,x+w,y+h,base);
            int strip=Math.min(w,h*3);
            image(g,scene,x+w-strip,y,strip,h,.404f,1,.013f,.347f);
        }else if(this==CRIMSON){
            g.fill(x,y,x+w,y+h,base);
            int strip=Math.min(w,h*3);
            image(g,scene,x+w-strip,y,strip,h,.42f,1,.073f,.40f);
        }else if(this==SAKURA)image(g,scene,x,y,w,h,.45f,1,.016f,.141f);
        else image(g,scene,x,y,w,h,.45f,1,.13f,.255f);
        for(int i=0;i<w;i++)g.fill(x+i,y,x+i+1,y+h,alpha(base,(int)(239*Math.clamp((.93f-i/(float)w)*4f,0f,1f))));
        g.outline(x,y,w,h,alpha(accent,168));
        g.fill(x+w/2,y+8,x+w/2+1,y+h-8,alpha(secondary,102));
        icon(g,20,x+6,y+8,27);
    }
    void slider(GuiGraphicsExtractor g,int x,int y,int end,int thumb){
        g.fill(x,y,end,y+2,alpha(secondary,72));
        g.fill(x,y,thumb,y+2,accent);
        g.fill(thumb-4,y-3,thumb+4,y+5,alpha(secondary,55));
        g.fill(thumb-2,y-2,thumb+2,y+4,accent);
        g.fill(thumb-1,y-1,thumb+1,y+3,text);
    }
    void nav(GuiGraphicsExtractor g,int id,int x,int y,int w,int h,boolean active,boolean hover){
        if(active||hover)card(g,x,y,w,h,active,hover);
        icon(g,id,x+4,y+(h-11)/2,11);
    }
    void tile(GuiGraphicsExtractor g,int id,int x,int y,int w,int h,boolean hover){
        card(g,x,y,w,h,false,hover);
        icon(g,id,x+7,y+(h-16)/2,16);
        g.fill(x+28,y+6,x+29,y+h-6,alpha(secondary,80));
        icon(g,21,x+w-14,y+(h-9)/2,9);
    }
    void icon(GuiGraphicsExtractor g,int id,int x,int y,int size){
        if(!ready)bake();
        image(g,icons,x,y,size,size,(id%8)/8f,(id%8+1)/8f,(id/8)/3f,(id/8+1)/3f);
    }
    private static void line(Graphics2D g,int... p){
        var path=new Path2D.Float();path.moveTo(p[0],p[1]);
        for(int i=2;i<p.length;i+=2)path.lineTo(p[i],p[i+1]);
        g.draw(path);
    }
    // One supersampled icon sheet per palette, drawn once on the render thread.
    private void bake(){
        var sheet=new BufferedImage(384,144,BufferedImage.TYPE_INT_ARGB);
        for(int i=0;i<24;i++){
            var g=sheet.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.translate(i%8*48,i/8*48);g.scale(2,2);
            g.setStroke(new BasicStroke(1.9f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.setPaint(new GradientPaint(3,2,new Color(text),19,21,new Color(accent)));
            switch(i){
                case 0 -> {if(this==EMERALD){
                    line(g,2,20,22,20);
                    line(g,4,19,4,11,9,11,9,19);
                    line(g,9,11,9,6,15,4,15,19);
                    line(g,15,9,20,9,20,19);
                    g.setColor(new Color(secondary));line(g,12,9,12,15);
                }else if(this==CRIMSON){
                    line(g,2,4,6,5,18,5,22,4);
                    line(g,4,10,20,10);line(g,7,6,6,21);line(g,17,6,18,21);
                    line(g,12,6,12,9);
                }else if(this==ASTRAL){
                    g.drawOval(5,5,14,14);
                    g.rotate(-Math.PI/6,12,12);
                    g.drawOval(1,9,22,6);
                    g.setColor(new Color(secondary));g.fillOval(19,6,4,4);
                }else if(this==SAKURA){
                    for(int a=0;a<5;a++){
                        var petal=new Path2D.Float();petal.moveTo(12,11);petal.curveTo(8,9,6,3,10,2);petal.lineTo(12,4);petal.lineTo(14,2);petal.curveTo(18,3,16,9,12,11);g.fill(petal);g.rotate(Math.PI*2/5,12,12);
                    }
                    g.setColor(new Color(panel));g.fillOval(10,10,4,4);
                }else for(int a=0;a<6;a++){line(g,12,12,12,2);line(g,9,5,12,8,15,5);g.rotate(Math.PI/3,12,12);}}
                case 1 -> {g.drawRoundRect(2,6,20,12,3,3);g.fillRoundRect(9,8,6,8,2,2);line(g,6,10,6,14);line(g,18,10,18,14);}
                case 9 -> {g.drawRoundRect(2,3,20,15,3,3);line(g,8,21,16,21);for(int a=6;a<20;a+=6)g.fillRoundRect(a-1,8,3,5,1,1);}
                case 2 -> {g.drawRoundRect(4,6,16,15,5,5);line(g,9,6,9,3,15,3,15,6);g.drawRoundRect(7,13,10,5,2,2);line(g,9,10,15,10);}
                case 3 -> {line(g,7,3,7,21);line(g,3,17,7,21,11,17);line(g,17,21,17,3);line(g,13,7,17,3,21,7);}
                case 4 -> {g.drawRoundRect(2,5,20,14,3,3);for(int a=6;a<20;a+=4)line(g,a,9,a,10);line(g,8,15,16,15);}
                case 5 -> line(g,12,2,15,9,22,12,15,15,12,22,9,15,2,12,9,9,12,2);
                case 6 -> {line(g,3,17,6,13,6,9,8,5,12,3,16,5,18,9,18,13,21,17,3,17);line(g,10,21,14,21);}
                case 7 -> {line(g,2,12,7,6,12,5,17,6,22,12,17,18,12,19,7,18,2,12);g.drawOval(9,9,6,6);}
                case 8,23 -> line(g,12,2,15,9,22,9,17,14,18,21,12,17,6,21,7,14,2,9,9,9,12,2);
                case 10 -> {line(g,4,5,12,12,4,19);line(g,12,5,20,12,12,19);}
                case 11 -> {g.drawRoundRect(2,4,20,16,3,3);line(g,3,17,9,11,13,15,17,12,21,16);g.fillOval(13,7,4,4);}
                case 12 -> {g.drawOval(5,5,14,14);for(int a=0;a<4;a++){line(g,12,2,12,7);g.rotate(Math.PI/2,12,12);}g.fillOval(10,10,4,4);}
                case 13 -> line(g,8,3,10,6,14,6,16,3,22,7,19,12,17,11,17,21,7,21,7,11,5,12,2,7,8,3);
                case 14 -> {for(int a=0;a<5;a++){g.fillOval(9,2,6,8);g.rotate(Math.PI*2/5,12,12);}}
                case 15 -> {g.drawOval(8,3,8,8);g.drawArc(4,14,16,13,0,180);line(g,4,21,20,21);}
                case 16 -> {line(g,3,12,21,12);line(g,10,5,3,12,10,19);}
                case 17 -> {g.drawOval(3,3,13,13);line(g,15,15,21,21);}
                case 18 -> {line(g,4,4,4,10,10,10);g.drawArc(4,4,16,16,-90,250);}
                case 19 -> line(g,3,12,9,18,21,5);
                case 20 -> {g.setStroke(new BasicStroke(2.7f));line(g,3,16,3,7,12,2,21,7,21,11,12,16,8,14);line(g,12,22,21,17);line(g,8,9,12,7,16,9,12,11,12,16);}
                case 21 -> line(g,9,5,16,12,9,19);
                case 22 -> {line(g,5,5,19,19);line(g,5,19,19,5);}
            }
            g.dispose();
        }
        var pixels=new NativeImage(384,144,false);
        for(int y=0;y<144;y++)for(int x=0;x<384;x++)pixels.setPixel(x,y,sheet.getRGB(x,y));
        Minecraft.getInstance().getTextureManager().register(icons,new DynamicTexture(()->"InterfaceFlow symbols",pixels));
        ready=true;
    }
}











