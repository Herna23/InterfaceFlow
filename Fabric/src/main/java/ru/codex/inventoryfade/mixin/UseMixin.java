package ru.codex.inventoryfade.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import ru.codex.inventoryfade.FlowFabric;

@Mixin(Minecraft.class)
abstract class UseMixin {
    @Inject(method="startAttack",at=@At("HEAD"),cancellable=true)
    private void flow$attack(CallbackInfoReturnable<Boolean> ci){
        if(FlowFabric.prevent(null)) ci.setReturnValue(false);
    }
    @Inject(method="startUseItem",at=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;"),cancellable=true)
    private void flow$use(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local InteractionHand hand){
        if(FlowFabric.prevent(hand)) ci.cancel();
    }
}
