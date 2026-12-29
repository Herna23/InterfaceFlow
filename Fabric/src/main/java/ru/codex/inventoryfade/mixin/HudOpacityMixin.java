package ru.codex.inventoryfade.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ru.codex.inventoryfade.InventoryFade;

@Mixin(GuiGraphicsExtractor.class)
public abstract class HudOpacityMixin {
    @org.spongepowered.asm.mixin.injection.Inject(
        method="blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V",
        at=@At("HEAD"),cancellable=true)
    private void flow$meter(com.mojang.renderpearl.api.pipeline.RenderPipeline pipeline,
            net.minecraft.resources.Identifier sprite,int x,int y,int width,int height,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci){
        var g=(GuiGraphicsExtractor)(Object)this;
        if(width==9&&height==9?ru.codex.inventoryfade.MeterColors.replace(g,sprite,x,y)
                :ru.codex.inventoryfade.BarStyle.replace(g,sprite,x,y,width,height))ci.cancel();
    }

    @ModifyVariable(method = "fill(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;IIIII)V",
            at = @At("HEAD"), argsOnly = true, index = 6)
    private int interfaceflow$fadeFill(int color) {
        return InventoryFade.Client.applyHudOpacity(color);
    }

    @ModifyVariable(method = "fillGradient(IIIIII)V", at = @At("HEAD"), argsOnly = true, index = 5)
    private int interfaceflow$fadeGradientStart(int color) {
        return InventoryFade.Client.applyHudOpacity(color);
    }

    @ModifyVariable(method = "fillGradient(IIIIII)V", at = @At("HEAD"), argsOnly = true, index = 6)
    private int interfaceflow$fadeGradientEnd(int color) {
        return InventoryFade.Client.applyHudOpacity(color);
    }

    @ModifyVariable(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V",
            at = @At("HEAD"), argsOnly = true, index = 5)
    private int interfaceflow$fadeText(int color) {
        return InventoryFade.Client.applyHudOpacity(color);
    }

    @ModifyVariable(method = "blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;IIIII)V",
            at = @At("HEAD"), argsOnly = true, index = 7)
    private int interfaceflow$fadeSprite(int color) {
        return InventoryFade.Client.applyHudOpacity(color);
    }
}


