package ru.codex.inventoryfade;

import java.awt.Color;
import java.util.Locale;
import java.util.function.IntConsumer;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static ru.codex.inventoryfade.InventoryFade.Client.tr;

final class ColorPicker {
    private static final Identifier MAP=Identifier.fromNamespaceAndPath("inventoryfade","color_spectrum");
    private static boolean uploaded;
    private final int original;
    private final IntConsumer accept;
    private float hue,saturation,value;
    private int color,field=0,drag,x,y,size;
    private String input;
    private boolean replace=true;
    ColorPicker(int rgb,IntConsumer accept){
        original=rgb&0xffffff;
        this.accept=accept;
        set(original);
        select(0);
    }
    private void set(int rgb){
        color=rgb&0xffffff;
        float[] h=Color.RGBtoHSB(color>>16,color>>8&255,color&255,null);
        if(h[1]>0)hue=h[0];
        saturation=h[1];value=h[2];
    }
    private String format(int i){
        return i==0?String.format(Locale.ROOT,"%06X",color):Integer.toString((color>>((3-i)*8))&255);
    }
    private void select(int i){field=i;input=format(i);replace=true;}
    private boolean valid(){return field==0?input.length()==6:!input.isEmpty()&&Integer.parseInt(input)<=255;}
    private void parse(){
        if(!valid())return;
        if(field==0)set(Integer.parseInt(input,16));
        else{
            int shift=(3-field)*8;
            set((color&~(255<<shift))|(Integer.parseInt(input)<<shift));
        }
    }
    void type(String c){
        if(!c.matches(field==0?"[a-fA-F0-9]":"[0-9]"))return;
        if(replace)input="";
        replace=false;
        if(input.length()<(field==0?6:3))input+=c.toUpperCase(Locale.ROOT);
        parse();
    }
    boolean key(KeyEvent event){
        int k=event.key();
        if(k==KEY_ESCAPE)return true;
        if(k==KEY_RETURN||k==KEY_NUMPADENTER)return apply();
        if(k==KEY_TAB)select((field+1)%4);
        if(k==KEY_BACKSPACE){input=replace?"":input.substring(0,Math.max(0,input.length()-1));replace=false;parse();}
        if(event.hasControlDown()){
            var keyboard=Minecraft.getInstance().keyboardHandler;
            if(k==KEY_A)replace=true;
            if(k==KEY_C)keyboard.setClipboard((field==0?"#":"")+input);
            if(k==KEY_V){
                String s=keyboard.getClipboard().strip().replaceFirst("^#","");
                if(s.matches(field==0?"[A-Fa-f0-9]{6}":"[0-9]{1,3}")){
                    input=s.toUpperCase(Locale.ROOT);replace=true;parse();
                }
            }
        }
        return false;
    }
    private boolean apply(){if(!valid())return false;accept.accept(color);return true;}
    void release(){drag=0;}
    void move(double mx,double my){
        if(drag==0)return;
        float fy=Math.clamp((float)(my-y)/(size-1),0,1);
        if(drag==1){
            hue=Math.clamp((float)(mx-x)/(size-1),0,1);
            saturation=1-fy;
            if(value==0)value=1;
        }else value=1-fy;
        color=Color.HSBtoRGB(hue,saturation,value)&0xffffff;
        select(field);
    }
    private static void spectrum(){
        if(uploaded)return;
        var image=new NativeImage(256,256,false);
        for(int row=0;row<256;row++)for(int col=0;col<256;col++)
            image.setPixel(col,row,Color.HSBtoRGB(col/255f,1-row/255f,1));
        Minecraft.getInstance().getTextureManager().register(MAP,new DynamicTexture(()->"InterfaceFlow palette",image));
        uploaded=true;
    }
    boolean panel(GuiGraphicsExtractor g,Font f,int width,int height,double mx,double my){
        size=Math.clamp(Math.min(width-156,height-58),82,186);
        x=(width-size-128)/2;y=(height-size)/2;
        int right=x+size+26,by=y+size+6;
        if(g==null){
            if(my>=by&&my<by+16){
                if(mx>=right+28&&mx<right+102)return apply();
                if(mx>=right-50&&mx<right+24)return true;
            }
            if(mx>=x&&mx<x+size+21&&my>=y&&my<y+size){
                drag=mx<x+size?1:2;move(mx,my);
            }else if(mx>=right&&mx<right+102&&my>=y&&my<y+size){
                int row=(int)((my-y)/16);
                if(row<4)select(row);
                else if(row>=4&&mx<right+48){set(original);select(0);}
            }
            return false;
        }
        spectrum();
        g.fill(0,0,width,height,0xc0080c14);
        g.fill(x-9,y-23,right+111,by+22,0xff1a2331);
        g.text(f,tr("palette.title"),x,y-16,0xfff0f4ff);
        g.blit(RenderPipelines.GUI_TEXTURED,MAP,x,y,0,0,size,size,256,256,256,256,0xffffffff);
        int cx=x+Math.round(hue*(size-1)),cy=y+Math.round((1-saturation)*(size-1));
        g.outline(cx-3,cy-3,7,7,0xff101010);g.outline(cx-2,cy-2,5,5,0xffffffff);
        for(int i=0;i<size;i++)g.fill(x+size+7,y+i,x+size+18,y+i+1,Color.HSBtoRGB(hue,saturation,1-i/(float)(size-1)));
        int mark=y+Math.round((1-value)*(size-1));
        g.outline(x+size+5,mark-2,15,5,0xff101010);
        g.outline(x+size+6,mark-1,13,3,0xffffffff);
        for(int i=0;i<4;i++){
            int b=y+i*16;
            g.text(f,i==0?"HEX":"RGB".substring(i-1,i),right,b+3,0xffc3cfdf);
            g.fill(right+24,b,right+102,b+14,0xff0b1220);
            if(i==field)g.outline(right+24,b,78,14,valid()?0xff75e9ce:0xffff7878);
            g.text(f,(i==0?"#":"")+(i==field?input+(replace?"":"_"):format(i)),right+29,b+3,0xffffffff);
        }
        g.fill(right,y+65,right+49,y+size,0xff000000|original);
        g.fill(right+52,y+65,right+102,y+size,0xff000000|color);
        g.fill(right-50,by,right+24,by+16,0xff354459);
        g.fill(right+28,by,right+102,by+16,valid()?0xff25695f:0xff48494e);
        g.centeredText(f,tr("be.cancel"),right-13,by+4,0xffffffff);
        g.centeredText(f,tr("apply"),right+65,by+4,0xffffffff);
        return false;
    }
}
