package bushify;

import net.minecraft.client.renderer.BiomeColors;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(modid="bushify", value=Dist.CLIENT)
public final class Tints {
    @SubscribeEvent
    public static void particles(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) {
        event.registerSprite(Bushify.FIREFLY.get(), (type,level,x,y,z,vx,vy,vz) -> new Fireflies.Glow(level,x,y,z));
    }

    @SubscribeEvent
    public static void items(RegisterColorHandlersEvent.Item event) {
        event.register((stack,index) -> 0xff8dad58, Bushify.HAZEL.get(), Bushify.PINK.get(),
                Bushify.WHITE.get(), Bushify.LOW.get(), Bushify.HIGH.get(), Bushify.BLOOM.get(),
                Bushify.FERN.get(), Bushify.GRASS.get(), Bushify.SEDGE.get());
    }

    @SubscribeEvent
    public static void register(RegisterColorHandlersEvent.Block event) {
        event.register((state,world,pos,index) -> world==null || pos==null ? 0x80a055
                : BiomeColors.getAverageFoliageColor(world,pos),
                Bushify.HAZEL.get(), Bushify.PINK.get(), Bushify.WHITE.get(),
                Bushify.LOW.get(), Bushify.HIGH.get(), Bushify.BLOOM.get());
        event.register((state,world,pos,index) -> world==null || pos==null ? 0x94b557
                : BiomeColors.getAverageGrassColor(world,pos),
                Bushify.FERN.get(), Bushify.GRASS.get(), Bushify.SEDGE.get());
    }
}
