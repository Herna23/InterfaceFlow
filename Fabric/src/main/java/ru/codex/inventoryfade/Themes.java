package ru.codex.inventoryfade;

import java.util.Properties;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

final class Themes {
    private static final int[][] COLORS={{0x55eaff,0x071329},{0xff83b7,0x200f20},{0xd27aff,0x140d29},
        {0xff9649,0x241317},{0xA5D66D,0x14251F}};
    static final net.minecraft.resources.Identifier GALLERY=net.minecraft.resources.Identifier.fromNamespaceAndPath("inventoryfade","textures/gallery.png");
    // Portrait and banner rectangles in the supplied 1536 x 1024 artwork.
    private static final int[][] ART={
        {50,70,223,337, 276,114,467,58},
        {817,71,226,337, 1046,115,468,57},
        {50,484,217,287, 270,531,473,56},
        {814,461,229,312, 1046,531,469,58},
        {147,790,190,229, 449,861,745,44}
    };
    private static final Identifier SCENERY=Identifier.fromNamespaceAndPath("inventoryfade","textures/scenery.png");
    private static final Identifier[] portraits=new Identifier[5];
    private static float fade(float t){
        t=Math.clamp(t,0f,1f);
        return t*t*(3-2*t);
    }
    // Keep controls in the original atlas sharp. Feather only the portrait layer.
    private static void loadPortraits(){
        try(var stream=Themes.class.getResourceAsStream("/assets/inventoryfade/textures/gallery.png")){
            var source=javax.imageio.ImageIO.read(stream);
            for(int n=0;n<ART.length;n++){
                int[] r=ART[n];
                int w=r[2],h=r[3];
                var pixels=new NativeImage(w,h,false);
                for(int j=0;j<h;j++)for(int i=0;i<w;i++){
                    int x=r[0]+i,y=r[1]+j;
                    float opacity=fade(i/(w*.32f))*fade((w-1-i)/(w*(n==4?.18f:.085f)))
                        *fade(j/(h*(n==3?.05f:.105f)));
                    // Mask the selected-tab corner beside the fox mask in the source sheet.
                    if(n==3)opacity*=fade((j-23+Math.max(0,i-102)*2)/32f);
                    int c=source.getRGB(x,y);
                    int out=Math.round((c>>>24)*opacity)<<24;
                    int l=source.getRGB(Math.max(r[0],x-1),y),right=source.getRGB(Math.min(r[0]+w-1,x+1),y);
                    int up=source.getRGB(x,Math.max(r[1],y-1)),down=source.getRGB(x,Math.min(r[1]+h-1,y+1));
                    for(int k=0;k<24;k+=8){
                        int value=8*((c>>k)&255)+((l>>k)&255)+((right>>k)&255)+((up>>k)&255)+((down>>k)&255);
                        out|=((value+6)/12)<<k;
                    }
                    pixels.setPixel(i,j,out);
                }
                portraits[n]=Identifier.fromNamespaceAndPath("inventoryfade","gallery/portrait_"+n);
                Minecraft.getInstance().getTextureManager().register(portraits[n],new DynamicTexture(()->"InterfaceFlow portrait",pixels));
            }
        }catch(java.io.IOException ex){throw new IllegalStateException("Cannot load InterfaceFlow portraits",ex);}
    }
    static void backdrop(GuiGraphicsExtractor g,int x,int y,int w,int h,int side){
        if(portraits[preset]==null)loadPortraits();
        var textures=Minecraft.getInstance().getTextureManager();
        var linear=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        int v=3+preset*251;
        g.blit(textures.getTexture(SCENERY).getTextureView(),linear,x,y,x+w,y+h,791f/1254,1248f/1254,v/1254f,(v+244)/1254f);
        g.fillGradient(x,y,x+w,y+h,0xac000000|panel(),0xca000000|panel());
        int[] r=ART[preset];
        float scale=Math.min(h*.84f/r[3],side*.89f/r[2]);
        int pw=Math.round(r[2]*scale),ph=Math.round(r[3]*scale);
        int end=x+side+3;
        g.blit(textures.getTexture(portraits[preset]).getTextureView(),linear,end-pw,y+h-ph,end,y+h,0,1,0,1);
    }
    static void banner(GuiGraphicsExtractor g,int x,int y,int w,int h){
        int[] r=ART[preset];
        GalleryControls.sprite(g,x,y,w,h,r[4]+1,r[5]+1,r[6]-2,r[7]-2);
    }
    static int preset,customAccent=0x77e3cd,customPanel=0x151c29;
    static int accent(){return 0xff000000|(preset==5?customAccent:COLORS[preset][0]);}
    static int panel(){return preset==5?customPanel:COLORS[preset][1];}
    static int accent(int original){return preset==0?original:accent();}
    static int background(int original){return preset==0?original:panel();}
    static int shade(int n){
        int rgb=panel(),out=0xff000000;
        for(int i=0;i<24;i+=8)out|=Math.min(255,((rgb>>i)&255)+n)<<i;
        return out;
    }
    static void bind(SettingsMenu m){
        m.info(2040,()->InventoryFade.Client.tr("style.title"));
        m.add(111,"theme.style",0,5,0,()->preset,n->preset=n);
        m.add(112,"theme.accent",0,0xffffff,0x77e3cd,()->customAccent,n->customAccent=n);
        m.add(113,"theme.panel",0,0xffffff,0x151c29,()->customPanel,n->customPanel=n);
    }
    static void read(Properties p){
        MenuStyle.mask=number(p,"pauseButtons",MenuStyle.ALL,0);
        preset=number(p,"style",5,0);
        customAccent=number(p,"accent",0xffffff,0x77e3cd);
        customPanel=number(p,"panel",0xffffff,0x151c29);
    }
    private static int number(Properties p,String key,int max,int fallback){
        try{return Math.clamp(Integer.parseInt(p.getProperty("theme."+key)),0,max);}
        catch(NumberFormatException e){return fallback;}
    }
    static void write(Properties p){
        p.setProperty("theme.pauseButtons",""+MenuStyle.mask);
        p.setProperty("theme.style",""+preset);
        p.setProperty("theme.accent",""+customAccent);
        p.setProperty("theme.panel",""+customPanel);
    }
}



