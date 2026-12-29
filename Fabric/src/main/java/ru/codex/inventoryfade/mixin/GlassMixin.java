package ru.codex.inventoryfade.mixin;

import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.codex.inventoryfade.Glass;

@Mixin(GameRenderer.class)
abstract class GlassMixin {
    @Shadow @Final private CrossFrameResourcePool resourcePool;
    @Inject(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/render/GuiRenderer;render()V"))
    private void flow$blur(CallbackInfo ci){ Glass.prepare(resourcePool); }
    @Inject(method="close",at=@At("HEAD"))
    private void flow$dispose(CallbackInfo ci){ Glass.close(); }
}
