package bushifycompat.mixin;

import net.neoforged.fml.event.config.ModConfigEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="com.talhanation.smallships.neoforge.common.CommonModBus", remap=false)
abstract class SmallShipsUnload {
    // NeoForge has already cleared LoadedConfig by the time it sends Unloading.
    @Inject(method="initRegisterConfigs(Lnet/neoforged/fml/event/config/ModConfigEvent;)V",
            at=@At("HEAD"), cancellable=true, require=1)
    private static void skipUnloadedConfig(ModConfigEvent event, CallbackInfo ci){
        if(event instanceof ModConfigEvent.Unloading && event.getConfig().getModId().equals("smallships")){
            System.out.println("[Bushify compatibility] Skipped Small Ships unload read: "+event.getConfig().getFileName());
            ci.cancel();
        }
    }
}
