package ru.codex.inventoryfade.mixin;

import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.codex.inventoryfade.InventoryFade;

@Mixin(GuiRenderState.class)
public abstract class HudItemCaptureMixin {
    @Inject(method = "addItem(Lnet/minecraft/client/renderer/state/gui/GuiItemRenderState;)V", at = @At("HEAD"))
    private void interfaceflow$captureOpacity(GuiItemRenderState state, CallbackInfo ci) {
        InventoryFade.Client.captureItemOpacity(state);
    }
}
