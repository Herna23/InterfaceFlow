package test.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.codex.inventoryfade.*;
@Mixin(InventoryFade.Client.class)
abstract class DrawProbe {
    @Inject(method="framePart",at=@At("HEAD"))
    private static void layer(FlowFabric.FlowEvent e,CallbackInfo ci){RenderAudit.layer(e);}
    @Inject(method="renderSideInventory",at=@At("HEAD"))
    private static void finish(CallbackInfo ci){RenderAudit.finish();}
}
