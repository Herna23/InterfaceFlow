package ru.codex.inventoryfade.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.codex.inventoryfade.InventoryFade;

@Mixin(ClientPacketListener.class)
abstract class PickupMixin {
    @Inject(method="handleTakeItemEntity",at=@At("HEAD"))
    private void interfaceflow$take(ClientboundTakeItemEntityPacket packet, CallbackInfo ci){
        Minecraft mc=Minecraft.getInstance();
        if(mc.isSameThread() && mc.player!=null && mc.level!=null && packet.getPlayerId()==mc.player.getId()
                && mc.level.getEntity(packet.getItemId()) instanceof ItemEntity entity)
            InventoryFade.Client.pickup(entity.getItem(),packet.getAmount());
    }
}
