package ru.codex.inventoryfade.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.codex.inventoryfade.MenuStyle;

@Mixin(AbstractButton.class)
abstract class MenuStyleMixin {
    @Inject(method="extractDefaultSprite",at=@At("HEAD"),cancellable=true)
    private void menuBackground(GuiGraphicsExtractor g,CallbackInfo ci){
        if(MenuStyle.paint((AbstractButton)(Object)this,g))ci.cancel();
    }
}
