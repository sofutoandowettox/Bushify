package bushify;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class Countryside extends Feature<NoneFeatureConfiguration> {
    static final TagKey<Biome> FARMS=Habitat.tag("countryside");
    static final ModConfigSpec CONFIG;
    static final ModConfigSpec.IntValue CHANCE,ENGLISH,RELIEF,CASCADES,LEANING,FREQUENCY,FOREST_ARCH_CHANCE,SIZE,DENSITY,MEADOW_DENSITY;
    static final ModConfigSpec.BooleanValue FOREST,AGES,STREAMS,TARNS,CRAGS,ARCHES,TUNNELS,TRAILS,ROADS,BRIDGES,LANES,WALLS,FORAGE,WATER,GLADES,REGIONS,MOSAIC,FARMSITES,STOCK;
    static {
        var b=new ModConfigSpec.Builder();
        CHANCE=b.comment("Chance per 224-block region, on suitable grassland only.").defineInRange("fieldChance",65,0,100);
        FARMSITES=b.define("englishFarmsteads",true);
        STOCK=b.define("englishLivestock",true);
        ENGLISH=b.comment("English district coverage in temperate grasslands. 0 restores the previous field layout.").defineInRange("englishCountryside",44,0,100);
        RELIEF=b.comment("Chance per chunk to seed relief. Nine rolls share one 48x48 area. Zero disables relief and ponds.").defineInRange("reliefChance",14,0,100);
        MOSAIC=b.define("landscapeMosaic",true);
        REGIONS=b.define("regionalEcosystems",true);
        ROADS=b.define("villageRoads",true);
        BRIDGES=b.define("riverBridges",true);
        LANES=b.define("countryLanes",true);
        WALLS=b.define("roadsideWalls",true);
        FORAGE=b.define("roadsideWildCrops",true);
        TRAILS=b.define("woodlandTrails",true);
        CASCADES=b.comment("Percent of candidate chunks checked for a spring on a steep slope.").defineInRange("cascadeChance",16,0,100);
        STREAMS=b.define("mountainStreams",true);
        TARNS=b.define("hollowLakes",true);
        CRAGS=b.define("rockOutcrops",true);
        WATER=b.define("pondsAndFalls",true);
        FOREST=b.define("forestStructure",true);
        AGES=b.define("treeAgeVariation",true);
        GLADES=b.define("gladesAndSlopes",true);
        LEANING=b.comment("Chance to try a leaning tree per woodland chunk.").defineInRange("leaningTreeChance",16,0,100);
        FREQUENCY=b.comment("Percent of eligible field plans retained. Set 100 for legacy frequency.").defineInRange("fieldFrequencyPercent",30,0,100);
        FOREST_ARCH_CHANCE=b.comment("Chance to try a natural arch per woodland chunk, independent of farms.").defineInRange("forestArchChance",20,0,100);
        SIZE=b.comment("Field scale. Approximate radius in blocks is twice this value.").defineInRange("fieldRadius",39,24,44);
        DENSITY=b.comment("Percent of planting sites filled within rows.").defineInRange("plantDensity",88,10,100);
        MEADOW_DENSITY=b.comment("Flower cover at the centre of meadow patches, percent.").defineInRange("meadowDensity",72,0,100);
        ARCHES=b.define("floweringArches",true);
        TUNNELS=b.define("greenTunnels",true);
        CONFIG=b.build();
    }
    static final Block[] TULIPS={Blocks.RED_TULIP,Blocks.ORANGE_TULIP,Blocks.WHITE_TULIP,Blocks.PINK_TULIP};
    public Countryside(){super(NoneFeatureConfiguration.CODEC);}

    private static BlockPos site(WorldGenLevel w,int x,int z,boolean wild) {
        int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z);
        if(y<=w.getMinBuildHeight() || y+5>=w.getMaxBuildHeight()) return null;
        var p=new BlockPos(x,y,z);
        if(!w.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) return null;
        var here=w.getBlockState(p);
        if(!here.isAir() && !here.is(Blocks.SHORT_GRASS)) return null;
        if(!w.getBiome(p).is(wild?Habitat.MEADOW:FARMS)) return null;
        return p;
    }

    private static Block crop(int kind,int u,int v,int roll) {
        return switch(kind) {
            case 0 -> roll==0 ? Blocks.POPPY : roll==1 ? Blocks.CORNFLOWER : Bushify.WHEAT.get();
            case 1 -> !Connector.CORN ? Bushify.WHEAT.get() : Math.floorMod(u,4)==0 ? null:Bushify.CORN.get();

            case 3 -> Bushify.RAPESEED.get();
            default -> null;
        };
    }

    private static boolean canopy(WorldGenLevel w,FieldPlan plan,int x0,int z0,int v,int radius) {
        BlockPos[][] rows=new BlockPos[2*radius+1][5];
        int top=Integer.MIN_VALUE,low=Integer.MAX_VALUE;
        // Preflight every support and the entire clearance before any writes.
        for(int j=-radius;j<=radius;j++) {
            int bend=plan.bend(v+j);
            for(int i=-2;i<=2;i++){
                int x=plan.cx+(plan.turned?v+j:bend+i);
                int z=plan.cz+(plan.turned?bend+i:v+j);
                if(x<x0 || x>=x0+16 || z<z0 || z>=z0+16) return false;
                var p=site(w,x,z,false);
                if(p==null) return false;
                rows[j+radius][i+2]=p;
                top=Math.max(top,p.getY()); low=Math.min(low,p.getY());
            }
        }
        if(top-low>1) return false;
        for(var row:rows) for(var p:row) for(int h=p.getY()+1;h<=top+4;h++)
            if(!w.isEmptyBlock(p.atY(h))) return false;
        BlockState leaves=Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        BlockState flowers=Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        for(int j=0;j<rows.length;j++) for(int i=0;i<5;i++){
            var p=rows[j][i];
            int roll=plan.roll(p.getX(),p.getZ());
            boolean rib=j==0 || j==radius || j==2*radius;
            if(i==0 || i==4){
                if(rib) {
                    for(int y=p.getY();y<top+2;y++) w.setBlock(p.atY(y),Blocks.OAK_FENCE.defaultBlockState(),2);
                } else w.setBlock(p,(roll<50?Bushify.BLOOM.get():Bushify.HAZEL.get()).defaultBlockState(),2);
                w.setBlock(p.atY(top+2),rib || roll<25 ? flowers:leaves,2);
                w.setBlock(p.atY(top+3),leaves,2);
            } else {
                if(!w.isEmptyBlock(p)) w.setBlock(p,Blocks.AIR.defaultBlockState(),2);
                w.setBlock(p.below(),Blocks.DIRT_PATH.defaultBlockState(),2);
                if(i!=2) w.setBlock(p.atY(top+3),rib || roll<35 ? flowers:leaves,2);
                if(rib || i!=2 || roll<45) w.setBlock(p.atY(top+4),roll<35 || (rib && i==2)?flowers:leaves,2);
            }
        }
        return true;
    }

    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var w=ctx.level();
        if(Connector.protectedSite(w,ctx.origin())) return false;
        int x0=ctx.origin().getX() & ~15,z0=ctx.origin().getZ() & ~15;
        var plan=new FieldPlan(w.getSeed(),x0,z0,CHANCE.get(),SIZE.get(),FREQUENCY.get());
        int meadowDensity=MEADOW_DENSITY.get();
        var downs=Downs.create(w,x0,z0);
        if(downs==null && !plan.active && meadowDensity==0) return false;
        FlowerPatches patches=new FlowerPatches(w.getSeed(),x0,z0);
        var chunk=w.getChunk(x0>>4,z0>>4);
        for(var structure:chunk.getAllReferences().keySet())
            if(structure.step()==GenerationStep.Decoration.SURFACE_STRUCTURES) return false;
        int density=DENSITY.get();
        // Only the chunk containing the whole arch may inspect or place it.
        int archV=plan.along(x0+8,z0+8);
        int covered=-1;
        if(downs==null && plan.active && ARCHES.get() && archV%48==0 && Math.abs(archV)<plan.length) {
            if(TUNNELS.get() && archV==0 && canopy(w,plan,x0,z0,archV,3)) covered=3;
            else if(canopy(w,plan,x0,z0,archV,0)) covered=0;
        }
        boolean changed=covered>=0;
        if(downs!=null) changed|=downs.details();
        for(int x=x0;x<x0+16;x++) for(int z=z0;z<z0+16;z++) {
            if(downs!=null && downs.includes(x,z)){
                changed|=downs.place(x,z,patches);
                continue;
            }
            int kind=plan.at(x,z);

            int u=plan.lateral(x,z),v=plan.along(x,z);
            if(Math.abs(v-archV)<=covered && Math.abs(u-plan.bend(v))<=2) continue;
            int roll=plan.roll(x,z);
            boolean wild=kind==FieldPlan.NONE;
            boolean grouped=wild || kind==FieldPlan.VEGETABLES || kind==FieldPlan.PASTURE || kind==2 || kind==4;
            Block flowers=null;
            if(grouped){
                int cover=kind==FieldPlan.VEGETABLES ? density/6 : wild ? meadowDensity : kind==FieldPlan.PASTURE ? meadowDensity*2/3 : density;
                flowers=patches.choose(x,z,kind,cover,roll);
                if(flowers==null) continue;
            } else if(kind>=0 && roll>=density) continue;
            var p=site(w,x,z,wild);
            if(p==null) continue;
            var region=Ecosystem.at(w.getBiome(p));
            if(wild && region!=Ecosystem.DEFAULT){
                if(region==Ecosystem.STEPPE && roll>12) continue;
                flowers=switch(region){
                    case STEPPE -> Bushify.FEATHER.get();
                    case PASTURE -> roll<12?Bushify.CLOVER.get():flowers;
                    case ALPINE -> roll<12?Bushify.BELL.get():flowers;
                    default -> flowers;
                };
            }
            if(kind==FieldPlan.LANE){
                if(!w.isEmptyBlock(p)) w.setBlock(p,Blocks.AIR.defaultBlockState(),2);
                changed |= w.setBlock(p.below(),(roll<15 ? Blocks.COARSE_DIRT:Blocks.DIRT_PATH).defaultBlockState(),2);
                continue;
            }
            if(kind==FieldPlan.STONE){
                Block stone=roll<28 ? Blocks.MOSSY_COBBLESTONE : roll<40 ? Blocks.COBBLESTONE_SLAB : Blocks.COBBLESTONE;
                changed |= w.setBlock(p,stone.defaultBlockState(),2);
                continue;
            }
            Block plant=grouped ? flowers : kind==FieldPlan.HEDGE ? (roll<15 ? Bushify.BLOOM.get():Bushify.HAZEL.get())
                    : crop(kind,u,v,roll);
            if(plant==null) continue;
            var state=plant.defaultBlockState();
            if(!state.canSurvive(w,p)) continue;
            if(plant instanceof DoublePlantBlock){
                if(!w.isEmptyBlock(p.above())) continue;
                DoublePlantBlock.placeAt(w,state,p,2);
                changed=true;
            } else changed |= w.setBlock(p,state,2);
        }
        return changed;
    }
}
