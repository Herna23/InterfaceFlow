package ru.codex.inventoryfade.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.codex.inventoryfade.Extras;

@Mixin(MultiPlayerGameMode.class)
abstract class InventoryGuardMixin {
    @Inject(method="dropItem",at=@At("HEAD"),cancellable=true)
    private void flow$drop(LocalPlayer player,boolean all,CallbackInfo ci){
        if(Extras.favorite(player.getMainHandItem()))ci.cancel();
    }
    @Inject(method={"startDestroyBlock","continueDestroyBlock"},at=@At("HEAD"),cancellable=true)
    private void flow$protect(BlockPos pos,Direction face,CallbackInfoReturnable<Boolean> result){
        if(Extras.protect())result.setReturnValue(false);
    }
    @Inject(method="destroyBlock",at=@At("RETURN"))
    private void flow$count(BlockPos pos,CallbackInfoReturnable<Boolean> result){
        if(result.getReturnValueZ())Extras.minedBlock();
    }
    @Inject(method="handleContainerInput",at=@At("HEAD"),cancellable=true)
    private void flow$lock(int id,int slot,int button,ContainerInput action,Player player,CallbackInfo ci){
        if(Extras.blockInput(id,slot,button,action,player))ci.cancel();
    }
}


