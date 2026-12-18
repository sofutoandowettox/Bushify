package bushify;

import net.minecraft.world.level.material.MapColor;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.item.*;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.*;

@Mod("bushify")
public final class Bushify {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("bushify");
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("bushify");
    static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, "bushify");
    static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE,"bushify");
    static final DeferredHolder<ParticleType<?>,SimpleParticleType> FIREFLY =
            PARTICLES.register("firefly", () -> new SimpleParticleType(false) {});
    static final DeferredBlock<Shrub> ALOE=shrub("savanna_aloe");
    static final DeferredBlock<Shrub> OAT=shrub("red_oat_grass");
    static final DeferredBlock<Shrub> HELICONIA=shrub("heliconia");
    static final DeferredBlock<Shrub> BROMELIAD=shrub("bromeliad");
    static final DeferredBlock<Shrub> CLOVER = shrub("red_clover");
    static final DeferredBlock<Shrub> BUTTERCUP = shrub("buttercup");
    static final DeferredBlock<Shrub> BELL = shrub("harebell");
    static final DeferredBlock<Shrub> YARROW = shrub("yarrow");
    static final DeferredBlock<DoublePlantBlock> SUN = tall("field_sunflower");
    static final DeferredBlock<GardenCrop> CANOLA = BLOCKS.register("rapeseed_crop", GardenCrop::new);
    static final DeferredBlock<GardenCrop> SUN_CROP = BLOCKS.register("sunflower_crop", GardenCrop::new);
    static final DeferredItem<ItemNameBlockItem> CANOLA_SEED = ITEMS.register("rapeseed_seeds",
            () -> new ItemNameBlockItem(CANOLA.get(),new Item.Properties()));
    static final DeferredItem<ItemNameBlockItem> SUN_SEED = ITEMS.register("sunflower_seeds",
            () -> new ItemNameBlockItem(SUN_CROP.get(),new Item.Properties().food(
                new net.minecraft.world.food.FoodProperties.Builder().nutrition(1).saturationModifier(.3f).build())));
    static final DeferredItem<Item> GREENS = ITEMS.register("rapeseed_greens", () -> new Item(new Item.Properties()
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(2).saturationModifier(.3f).build())));
    static final DeferredBlock<Shrub> WHEAT = shrub("field_wheat");
    static final DeferredBlock<Shrub> RAPESEED = shrub("rapeseed");
    static final DeferredBlock<DoublePlantBlock> CORN = tall("field_corn");
    static final DeferredBlock<Shrub> IRIS = shrub("yellow_iris");
    static final DeferredBlock<Shrub> LUPINE = shrub("wild_lupine");
    static final DeferredBlock<Shrub> FEATHER = shrub("feather_grass");
    static final DeferredBlock<DoublePlantBlock> REED = BLOCKS.register("reed", Habitat.Reed::new);
    static final DeferredBlock<Shrub> LOW = shrub("ground_rose");
    static final DeferredBlock<Shrub> HIGH = shrub("woodland_rose");
    static final DeferredBlock<Shrub> BLOOM = shrub("blooming_rose");

    static final DeferredBlock<Shrub> GRASS = shrub("woodrush");
    static final DeferredBlock<Shrub> SEDGE = shrub("bank_sedge");
    static final DeferredBlock<DoublePlantBlock> PINK = tall("rhododendron");
    static final DeferredBlock<DoublePlantBlock> WHITE = tall("ivory_rhododendron");
    static final DeferredBlock<DoublePlantBlock> FIR = tall("young_spruce");

    static final DeferredBlock<Shrub> HAZEL = shrub("hazel");
    static final DeferredBlock<Shrub> FERN = shrub("royal_fern");
    static final DeferredBlock<Woodland.Bough> BOUGH = BLOCKS.register("hanging_bough", Woodland.Bough::new);

    private static MapColor mapColor(String id) {
        return switch(id) {
            case "field_wheat","red_oat_grass" -> MapColor.SAND;
            case "rapeseed" -> MapColor.COLOR_YELLOW;
            case "field_sunflower" -> MapColor.GOLD;
            case "field_corn" -> MapColor.COLOR_LIGHT_GREEN;
            case "heliconia" -> MapColor.COLOR_ORANGE;
            case "bromeliad" -> MapColor.COLOR_RED;
            default -> MapColor.PLANT;
        };
    }

    static DeferredBlock<DoublePlantBlock> tall(String id) {
        var block = BLOCKS.register(id, () -> new DoublePlantBlock(Block.Properties.of()
            .mapColor(mapColor(id)).noCollission()
            .strength(0.2F).sound(SoundType.AZALEA_LEAVES).ignitedByLava()));
        ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    static DeferredBlock<Shrub> shrub(String id) {
        var block = BLOCKS.register(id, () -> new Shrub(Block.Properties.of()
            .mapColor(mapColor(id)).noCollission()
            .strength(0.15F).sound(SoundType.AZALEA_LEAVES).ignitedByLava()));
        ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    public Bushify(IEventBus bus, net.neoforged.fml.ModContainer container) {
        ForestStand.register(bus);
        Connector.report();
        bus.addListener(Connector::terrainPack);
        FEATURES.register("village_roads", VillageRoads::new);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, Countryside.CONFIG);
        FEATURES.register("countryside", Countryside::new);
        ITEMS.registerSimpleBlockItem(BOUGH);
        ITEMS.registerSimpleBlockItem(REED);
        PARTICLES.register(bus);
        FEATURES.register("habitat", Habitat::new);
        FEATURES.register("leaning_tree", LeaningTree::new);
        FEATURES.register("relief", () -> new Landscape(false));
        FEATURES.register("wild_paths", () -> new Landscape(true));
        FEATURES.register("forest_arch", ForestArch::new);
        FEATURES.register("woodland", Woodland::new);
        FEATURES.register("thicket", Thicket::new);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        FEATURES.register(bus);
        bus.addListener(Bushify::creative);
    }

    static void creative(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey().location().toString().equals("minecraft:food_and_drinks")) {
            e.accept(GREENS.get()); e.accept(SUN_SEED.get());
        }
        if (e.getTabKey().location().toString().equals("minecraft:natural_blocks")) {
            e.accept(ALOE.get()); e.accept(OAT.get()); e.accept(HELICONIA.get()); e.accept(BROMELIAD.get());
            e.accept(LOW.get()); e.accept(HIGH.get()); e.accept(BLOOM.get());
            e.accept(GRASS.get()); e.accept(SEDGE.get());
            e.accept(PINK.get()); e.accept(WHITE.get()); e.accept(FIR.get());
            e.accept(HAZEL.get()); e.accept(FERN.get()); e.accept(BOUGH.get());
            e.accept(REED.get()); e.accept(IRIS.get()); e.accept(LUPINE.get()); e.accept(FEATHER.get());
            e.accept(WHEAT.get()); e.accept(RAPESEED.get());
            e.accept(CLOVER.get()); e.accept(BELL.get()); e.accept(BUTTERCUP.get()); e.accept(YARROW.get());
            e.accept(SUN.get()); e.accept(SUN_SEED.get()); e.accept(CANOLA_SEED.get()); e.accept(CORN.get());
        }
    }

    public static final class Shrub extends BushBlock {
        static final MapCodec<Shrub> CODEC = simpleCodec(Shrub::new);
        static final VoxelShape SHORT = box(1,0,1,15,8,15);
        static final VoxelShape TALL = box(1,0,1,15,15,15);
        Shrub(Properties props) { super(props); }
        protected MapCodec<Shrub> codec() { return CODEC; }
        protected boolean mayPlaceOn(BlockState floor,BlockGetter world,BlockPos pos) {
            return super.mayPlaceOn(floor,world,pos) || (this==IRIS.get() && floor.is(Blocks.CLAY));
        }
        protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext ctx) {
            return this == LOW.get() || this == GRASS.get() ? SHORT : TALL;
        }
    }

    static final class Thicket extends Feature<NoneFeatureConfiguration> {
        Thicket() { super(NoneFeatureConfiguration.CODEC); }

        public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
            var world = ctx.level();
        if(Connector.protectedSite(world,ctx.origin())) return false;
            var rand = ctx.random();
            var center = ctx.origin();
            var biome = world.getBiome(center);
            var climate=Connector.sample(world,center);
            if(rand.nextDouble()>climate.cover()*Ecosystem.at(biome).brush) return false;
            boolean river = biome.is(BiomeTags.IS_RIVER);
            boolean cool = climate.cold() || biome.is(BiomeTags.IS_TAIGA);
            // Keep each patch coherent, leaving room between the tall plants.
            int kind = rand.nextInt(10);
            Block canopy = kind < 3 ? (rand.nextInt(3)==0 ? WHITE.get() : PINK.get())
                         : kind < (cool ? 7 : 4) ? FIR.get() : null;
            int remaining = canopy == FIR.get() ? 1 : 3;
            boolean flowering = rand.nextInt(4) == 0;
            boolean placed = false;
            int angle = rand.nextInt(2);
            // Rounded, irregular patches with a dense core and a sparse fringe.
            for (int u = -3; u <= 3; u++) for (int v = -2; v <= 2; v++) {
                int radius = u*u + 2*v*v;
                if (radius > 10 || rand.nextInt(12) < radius) continue;
                int x = center.getX() + (angle % 2 == 0 ? u : v);
                int z = center.getZ() + (angle % 2 == 0 ? v : u);
                if(!Connector.inside(center,x,z)) continue;
                int y = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
                if (y <= world.getMinBuildHeight() || y >= world.getMaxBuildHeight()
                        || Math.abs(y-center.getY()) > 2) continue;
                var pos = new BlockPos(x,y,z);
                if (!Woodland.soil(world.getBlockState(pos.below())) || !world.isEmptyBlock(pos)) continue;
                Block plant;
                if (Woodland.bank(world,pos)) {
                    plant = SEDGE.get();
                } else if (kind >= 7 && !river && radius <= 4) {
                    plant = HAZEL.get();
                } else if (canopy != null && !river && remaining > 0 && radius <= 3
                        && y+1 < world.getMaxBuildHeight() && world.isEmptyBlock(pos.above())
                        && (radius == 0 || rand.nextInt(3)==0)) {
                    var tall = canopy.defaultBlockState();
                    if (tall.canSurvive(world,pos)) {
                        DoublePlantBlock.placeAt(world,tall,pos,2);
                        remaining--;
                        placed = true;
                    }
                    continue;
                } else if (radius >= 5 || (river && rand.nextBoolean())) {
                    plant = switch(rand.nextInt(5)) {
                        case 0 -> world.isEmptyBlock(pos.above()) ? FERN.get() : Blocks.FERN;
                        case 1,2 -> GRASS.get();
                        default -> LOW.get();
                    };
                } else {
                    plant = canopy != null && rand.nextBoolean() ? LOW.get()
                          : flowering && rand.nextBoolean() ? BLOOM.get() : HIGH.get();
                }
                if(radius>=5 && rand.nextBoolean()) plant=Connector.nativePlant(world,pos,climate,plant);
                var state = plant.defaultBlockState();
                if (state.canSurvive(world,pos)) placed |= world.setBlock(pos,state,2);
            }
            return placed;
        }
    }
}
