package ru.codex.inventoryfade.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.codex.inventoryfade.InventoryFade;

@Mixin(HumanoidArmorLayer.class)
abstract class OwnArmorMixin {
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void interfaceflow$hideOwnArmor(PoseStack pose, SubmitNodeCollector collector, int light,
            HumanoidRenderState state, float yaw, float pitch, CallbackInfo ci) {
        if (!InventoryFade.Client.hideOwnArmor || !(state instanceof AvatarRenderState avatar)) return;
        var player = Minecraft.getInstance().player;
        if (player != null && avatar.id == player.getId()) ci.cancel();
    }
}
