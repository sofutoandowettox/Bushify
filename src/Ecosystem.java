package bushify;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.*;

enum Ecosystem {
    JAPANESE(.67,.6,.77), TUNDRA(.12,.03,1.22), TROPICAL(.84,.72,.55),
    KARELIAN(.84,1.30,1.35), BIRCH(.70,.65,.55), ALPINE(.52,.32,1.55),
    PASTURE(.36,.22,.35), STEPPE(.21,.08,.27), MEDITERRANEAN(.47,.35,.9),
    DEFAULT(1,1,1);

    final double brush, trees, rock;
    final TagKey<Biome> tag;
    Ecosystem(double brush,double trees,double rock){
        this.brush=brush;
        this.trees=trees;
        this.rock=rock;
        tag=Habitat.tag("region/"+name().toLowerCase(java.util.Locale.ROOT));
    }
    private static final Ecosystem[] ALL=values();
    static Ecosystem at(Holder<Biome> biome){
        if(Countryside.REGIONS.get()) for(var e:ALL) if(e!=DEFAULT && biome.is(e.tag)) return e;
        return DEFAULT;
    }

    // The same patch extends over chunk edges without querying adjacent chunks.
    Block plants(WorldGenLevel w,BlockPos p,Connector.Site site){
        long seed=w.getSeed();
        int x=p.getX(),z=p.getZ();
        double band=Connector.noise(seed^0x31a749L,x,z,24);
        double patch=Connector.noise(seed^0x4ca51L,x,z,7);
        int roll=Math.floorMod(FieldPlan.mix(seed^x*73428767L^z*912931L),100);
        boolean shore=Woodland.bank(w,p);
        boolean shaded=w.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,x,z)>p.getY()+1;
        if(shore) return site.cold() || roll<75 ? Bushify.SEDGE.get():Bushify.IRIS.get();
        if(patch<.27 || band<.19) return null;
        return switch(this){
            case JAPANESE -> shaded ? (patch>.61?Blocks.MOSS_CARPET:Blocks.FERN)
                    : band>.69?Bushify.BELL.get():Bushify.LOW.get();
            case TUNDRA -> band<.52?null:patch>.72?Bushify.GRASS.get():Blocks.SHORT_GRASS;
            case TROPICAL -> shaded?Bushify.FERN.get():patch>.62?Bushify.HELICONIA.get():Bushify.BROMELIAD.get();
            case KARELIAN -> shaded || site.moisture()>.52
                    ? (patch>.63?Bushify.FERN.get():Blocks.MOSS_CARPET)
                    : band>.64?Bushify.GRASS.get():Blocks.FERN;
            case BIRCH -> shaded ? (band>.45?Bushify.GRASS.get():Blocks.FERN)
                    : patch>.69?Blocks.LILY_OF_THE_VALLEY:band>.57?Bushify.BELL.get():Bushify.LOW.get();
            case ALPINE -> shaded?null:site.cold() || band<.37?Bushify.BELL.get()
                    : patch>.64?Bushify.LUPINE.get():Bushify.YARROW.get();
            case PASTURE -> shaded?null:patch>.72?Bushify.BUTTERCUP.get()
                    : band>.60?Bushify.CLOVER.get():Blocks.SHORT_GRASS;
            case STEPPE -> shaded || band<.39?null:patch>.78?Bushify.YARROW.get()
                    : band>.66?Bushify.OAT.get():Bushify.FEATHER.get();
            case MEDITERRANEAN -> band>.72 && patch>.64?Bushify.BLOOM.get()
                    : site.dry()?Bushify.OAT.get():patch>.54?Bushify.LUPINE.get():Bushify.FEATHER.get();
            default -> null;
        };
    }
}
