package ru.codex.inventoryfade.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.codex.inventoryfade.InventoryMotion;

@Mixin(AbstractContainerScreen.class)
abstract class ContainerMotionMixin {
    @Unique private long flow$opened;
    @WrapMethod(method="extractRenderState")
    private void flow$open(GuiGraphicsExtractor g,int x,int y,float partial,Operation<Void> original){
        if(ru.codex.inventoryfade.Extras.showingHistory(this)){x=-1000;y=-1000;}
        long now=System.nanoTime();
        if(flow$opened==0)flow$opened=now;
        float progress=ru.codex.inventoryfade.Extras.entrance(now-flow$opened);
        if(progress>=1){original.call(g,x,y,partial);return;}
        g.pose().pushMatrix();
        g.pose().translate(0,Math.round(12*(1-progress)));
        try{original.call(g,x,y,partial);}
        finally{g.pose().popMatrix();}
    }
    @Unique private final InventoryMotion interfaceflow$motion=new InventoryMotion();

    @Inject(method="extractContents",at=@At("HEAD"))
    private void interfaceflow$art(GuiGraphicsExtractor g,int x,int y,float partial,CallbackInfo ci){
        ru.codex.inventoryfade.InventoryArt.INSTANCE.render(g,(AbstractContainerScreen<?>)(Object)this);
    }

    @Inject(method="extractSlots",at=@At("HEAD"))
    private void interfaceflow$update(GuiGraphicsExtractor g,int x,int y,CallbackInfo ci){
        var screen=(AbstractContainerScreen<?>)(Object)this;
        interfaceflow$motion.update(screen.getMenu(),x,y,((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getLeftPos(),((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getTopPos());
    }

    @WrapMethod(method="extractSlot")
    private void interfaceflow$slot(GuiGraphicsExtractor g,Slot slot,int x,int y,Operation<Void> original){
        boolean moved=interfaceflow$motion.moveSlot(g,slot);
        try{original.call(g,slot,x,y);}
        finally{if(moved)g.pose().popMatrix();}
    }

    @WrapMethod(method="extractCarriedItem")
    private void interfaceflow$hand(GuiGraphicsExtractor g,int x,int y,Operation<Void> original){
        boolean moved=interfaceflow$motion.moveHand(g,x,y);
        try{original.call(g,x,y);}
        finally{if(moved)g.pose().popMatrix();}
    }
}


