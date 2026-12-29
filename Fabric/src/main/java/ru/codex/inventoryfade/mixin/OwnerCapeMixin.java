package ru.codex.inventoryfade.mixin;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.codex.inventoryfade.OwnerCape;

@Mixin(AvatarRenderer.class)
abstract class OwnerCapeMixin {
    @Inject(method="extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",at=@At("TAIL"))
    private void ownerCape(Avatar avatar,AvatarRenderState state,float delta,CallbackInfo ci){
        if(avatar instanceof AbstractClientPlayer player)OwnerCape.apply(player,state);
    }
}
