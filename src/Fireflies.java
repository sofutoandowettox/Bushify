package bushify;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;

import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid="bushify", value=Dist.CLIENT)
public final class Fireflies {
    private static final boolean DEBUG=Boolean.getBoolean("bushify.traceFireflies");
    private static int created;
    @SubscribeEvent
    public static void evening(ClientTickEvent.Post event) {
        var client=Minecraft.getInstance();
        var level=client.level;
        if(level==null || client.player==null || client.isPaused() || level.dimension()!=Level.OVERWORLD
                || level.isRaining() || level.getGameTime()%2!=0) return;
        long time=level.getDayTime()%24000;
        if(time<12300 || time>22500) return;
        var rand=level.random;
        if(DEBUG && level.getGameTime()%40==0)
            System.out.println("BUSHIFY_EVENING "+time+" created="+created);
        var center=client.player.blockPosition();
        int x=center.getX()+rand.nextInt(21)-10,z=center.getZ()+rand.nextInt(21)-10;
        if(!level.hasChunk(x>>4,z>>4)) return;
        // Search only the small vertical band around the player, including under leaf canopies.
        BlockPos p=new BlockPos(x,center.getY()+4,z);
        for(int i=0;i<10;i++,p=p.below()) {
            var ground=level.getBlockState(p.below());
            if(!Woodland.soil(ground) && !ground.is(Blocks.MUD) && !ground.is(Blocks.WATER)) continue;
            if(!level.getFluidState(p).isEmpty()) continue;
            boolean shoreline=ground.is(Blocks.WATER) || Woodland.bank(level,p)
                    || level.getBlockState(p).getBlock() instanceof Habitat.Reed;
            var biome=level.getBiome(p);
            if(!shoreline && !biome.is(Habitat.WET) && !biome.is(Habitat.WOODS) && !biome.is(Habitat.MEADOW)) return;
            if(level.getBrightness(LightLayer.SKY,p)<4 || level.getBrightness(LightLayer.BLOCK,p)>9) return;
            int group=shoreline?3:1;
            for(int j=0;j<group;j++) {
                double px=x+0.5+(rand.nextDouble()-0.5)*2.5;
                double pz=z+0.5+(rand.nextDouble()-0.5)*2.5;
                double h=p.getY()+0.55+rand.nextDouble()*2.2;
                var spawn=BlockPos.containing(px,h,pz);
                if(!level.isEmptyBlock(spawn)) continue;
                level.addParticle(Bushify.FIREFLY.get(),px,h,pz,0,0,0);
            }
            return;
        }
    }

    static final class Glow extends TextureSheetParticle {
        final double phase=random.nextDouble()*Math.PI*2;
        Glow(ClientLevel level,double x,double y,double z) {
            super(level,x,y,z);
            lifetime=100+random.nextInt(75);
            if(DEBUG) created++;
            quadSize=0.20F+random.nextFloat()*0.09F;
            alpha=0;
        }
        public ParticleRenderType getRenderType() {return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
        protected int getLightColor(float partial) {return 0xf000f0;}
        public void tick() {
            xo=x; yo=y; zo=z;
            if(++age>=lifetime) {remove();return;}
            double t=age*0.055+phase;
            move(0.018*Math.cos(t),0.012*Math.sin(1.7*t),0.017*Math.sin(t*0.83));
            float fade=Math.min(1F,Math.min(age,lifetime-age)/14F);
            alpha=fade*(float)(0.25+0.75*Math.pow(0.5+0.5*Math.sin(2*t),2));
        }
    }
}
