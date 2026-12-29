package ru.codex.inventoryfade.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import net.minecraft.world.inventory.Slot;
@Mixin(Slot.class)
public interface SlotPosition {
    @Mutable @Accessor("x") void flowX(int x);
    @Mutable @Accessor("y") void flowY(int y);
}
