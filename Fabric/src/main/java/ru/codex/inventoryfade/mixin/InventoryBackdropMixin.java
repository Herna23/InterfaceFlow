package ru.codex.inventoryfade.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.codex.inventoryfade.InventoryArt;

@Mixin(InventoryScreen.class)
abstract class InventoryBackdropMixin {
    @Inject(method="extractBackground", at=@At(value="INVOKE", shift=At.Shift.AFTER,
        target="Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
    private void interfaceflow$background(GuiGraphicsExtractor g,int x,int y,float partial,CallbackInfo ci){
        if(ru.codex.inventoryfade.InventoryTools.custom()){ru.codex.inventoryfade.InventoryTools.background(g,(InventoryScreen)(Object)this);return;}
        InventoryArt.INSTANCE.playerBackground(g,(InventoryScreen)(Object)this);
    }
    @org.spongepowered.asm.mixin.injection.ModifyArgs(method="extractBackground",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;extractEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIIFFFLnet/minecraft/world/entity/LivingEntity;)V"))
    private void moveModel(org.spongepowered.asm.mixin.injection.invoke.arg.Args args){
        int shift=ru.codex.inventoryfade.InventoryTools.shift();
        for(int i:new int[]{1,3})args.set(i,(Integer)args.get(i)+shift);
    }
    @Inject(method="extractLabels",at=@At("HEAD"),cancellable=true)
    private void interfaceflow$title(GuiGraphicsExtractor g,int x,int y,CallbackInfo ci){
        if(ru.codex.inventoryfade.InventoryTools.custom()){ci.cancel();return;}
        if(InventoryArt.INSTANCE.craftingTitle(g,(InventoryScreen)(Object)this))ci.cancel();
    }
}



