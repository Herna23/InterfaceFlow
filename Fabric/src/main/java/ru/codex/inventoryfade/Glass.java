package ru.codex.inventoryfade;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.resources.Identifier;

public final class Glass {
    private static volatile TextureTarget target;
    private static volatile boolean requested;
    public static void close(){
        var old=target;target=null;
        if(old!=null)old.destroyBuffers();
    }
    public static void prepare(CrossFrameResourcePool pool){
        if(!requested)return;
        requested=false;
        var mc=Minecraft.getInstance();
        var main=mc.gameRenderer.mainRenderTarget();
        if(target==null||target.width!=main.width||target.height!=main.height){
            close();
            target=new TextureTarget("InterfaceFlow glass",main.width,main.height,GpuFormat.RGBA8_UNORM,null);
            return;
        }
        target.copyColorFrom(main);
        var chain=mc.getShaderManager().getPostChain(Identifier.withDefaultNamespace("blur"),LevelTargetBundle.MAIN_TARGETS);
        if(chain!=null)chain.process(target,pool);
    }
    static void draw(GuiGraphicsExtractor g,int x,int y,int w,int h,int r){
        requested=true;
        var image=target;
        if(image==null)return;
        float sw=g.guiWidth(),sh=g.guiHeight();
        var view=image.getColorTextureView();
        if(view==null)return;
        var sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        for(int j=0;j<h;){
            int end=j==r?h-r:j+1;
            if(end<=j)end=j+1;
            int k=Math.max(0,r-Math.min(j,h-j-1));
            int pad=r-(int)Math.round(Math.sqrt(r*r-k*k));
            int a=x+pad,b=x+w-pad;
            g.blit(view,sampler,a,y+j,b,y+end,a/sw,b/sw,1-(y+j)/sh,1-(y+end)/sh);
            j=end;
        }
    }
}
