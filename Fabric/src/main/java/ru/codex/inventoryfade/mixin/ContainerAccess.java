package ru.codex.inventoryfade.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface ContainerAccess {
    @Accessor("leftPos") int flow$getLeftPos();
    @Accessor("topPos") int flow$getTopPos();
    @Accessor("imageWidth") int flow$getImageWidth();
    @Accessor("imageHeight") int flow$getImageHeight();
    @Accessor("hoveredSlot") Slot flow$getHoveredSlot();
}
