package bushify;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

final class Habitat extends Feature<NoneFeatureConfiguration> {
    static TagKey<Biome> tag(String id) {
        return TagKey.create(Registries.BIOME,ResourceLocation.fromNamespaceAndPath("bushify",id));
    }
    static final TagKey<Biome> WET=tag("wetlands"), DRY=tag("drylands"), MEADOW=tag("meadows"),
            WOODS=tag("woodlands"), JUNGLE=tag("jungles"), SAVANNA=tag("savannas");
    Habitat() { super(NoneFeatureConfiguration.CODEC); }

    static final class Reed extends DoublePlantBlock {
        Reed() { super(Properties.of().noCollission().instabreak().sound(SoundType.GRASS)); }
        protected boolean mayPlaceOn(BlockState floor,BlockGetter world,BlockPos pos) {
            return super.mayPlaceOn(floor,world,pos) || floor.is(Blocks.CLAY) || floor.is(Blocks.SAND);
        }
    }

    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var world=ctx.level();
        if(Connector.protectedSite(world,ctx.origin())) return false;
        var c=ctx.origin();
        var biome=world.getBiome(c);
        var climate=Connector.sample(world,c);
        var region=Ecosystem.at(biome);
        boolean wet=biome.is(WET), dry=biome.is(DRY);
        var random=ctx.random();
        boolean jungle=biome.is(JUNGLE), savanna=biome.is(SAVANNA);
        boolean patch=region!=Ecosystem.DEFAULT ? random.nextInt(4)!=0 : random.nextInt(jungle || savanna ? 2 : 4)==0, placed=false;
        int choice=random.nextInt(6);
        Block local=jungle ? (choice<2 ? Bushify.HELICONIA.get() : choice<5 ? Bushify.BROMELIAD.get() : Bushify.FERN.get())
                : savanna ? (choice<2 ? Bushify.ALOE.get() : choice<5 ? Bushify.OAT.get() : Bushify.FEATHER.get()) : null;
        if(!wet && random.nextDouble()>(region==Ecosystem.DEFAULT?.32:.56)+climate.cover()) return false;
        boolean iris=random.nextInt(4)==0;
        if(!wet && !patch && !biome.is(WOODS)) return false;
        for(int dz=-1;dz<=1;dz++) for(int dx=-2;dx<=2;dx++) {
            if(Math.abs(dx)+Math.abs(dz)>2) continue;
            int x=c.getX()+dx,z=c.getZ()+dz;
            if((x>>4)!=(c.getX()>>4) || (z>>4)!=(c.getZ()>>4)) continue;
            int y=world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            if(y<=world.getMinBuildHeight() || y>=world.getMaxBuildHeight()-1) continue;
            var p=new BlockPos(x,y,z);
            boolean nativePatch=local!=null && patch && world.getBiome(p).is(jungle?JUNGLE:SAVANNA);
            if(!world.isEmptyBlock(p) && !((nativePatch || (patch && region!=Ecosystem.DEFAULT)) && world.getBlockState(p).is(Blocks.SHORT_GRASS))) continue;
            var floor=world.getBlockState(p.below());
            boolean soil=Woodland.soil(floor)||floor.is(Blocks.MUD);
            if(!soil && !floor.is(Blocks.CLAY) && !floor.is(Blocks.SAND)) continue;
            Block plant;
            if(nativePatch && soil && region==Ecosystem.DEFAULT) {
                if((dx!=0 || dz!=0) && random.nextInt(6)>=4-Math.abs(dx)-Math.abs(dz)) continue;
                plant=choice==5?Connector.nativePlant(world,p,climate,local):local;
            } else if(!dry && Woodland.bank(world,p)) {
                plant=iris && soil ? Bushify.IRIS.get() : Bushify.REED.get();
            } else if(region!=Ecosystem.DEFAULT && soil && patch && world.getBiome(p).is(region.tag)){
                if(random.nextInt(10)>=8-Math.abs(dx)-Math.abs(dz)) continue;
                plant=region.plants(world,p,climate);
                if(plant==null) continue;
                if(region!=Ecosystem.MEDITERRANEAN && random.nextInt(5)==0) plant=Connector.nativePlant(world,p,climate,plant);
            } else if(soil && patch && random.nextInt(3)==0) {
                if(wet) plant=Bushify.IRIS.get();
                else if(region!=Ecosystem.DEFAULT) continue;
                else if(dry) plant=Bushify.FEATHER.get();
                else if(biome.is(MEADOW)) plant=Connector.nativePlant(world,p,climate,climate.cold()?Bushify.BELL.get():Bushify.YARROW.get());
                else continue;
            } else continue;
            var state=plant.defaultBlockState();
            if(!state.canSurvive(world,p)) continue;
            if(plant instanceof DoublePlantBlock) {
                if(!world.isEmptyBlock(p.above())) continue;
                DoublePlantBlock.placeAt(world,state,p,2);
                placed=true;
            } else placed |= world.setBlock(p,state,2);
        }
        return placed;
    }
}
