package bushify;

import com.mojang.serialization.MapCodec;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.world.*;
import net.neoforged.neoforge.registries.*;

public record ForestStand(Holder<PlacedFeature> replacement) implements BiomeModifier {
    private static final MapCodec<ForestStand> CODEC=PlacedFeature.CODEC.fieldOf("replacement")
        .xmap(ForestStand::new,ForestStand::replacement);
    private static final DeferredRegister<MapCodec<? extends BiomeModifier>> MODIFIERS=
        DeferredRegister.create(NeoForgeRegistries.BIOME_MODIFIER_SERIALIZERS,"bushify");
    private static final DeferredRegister<PlacementModifierType<?>> TYPES=
        DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE,"bushify");
    private static final DeferredHolder<PlacementModifierType<?>,PlacementModifierType<Canopy>> FILTER=
        TYPES.register("canopy",()->()->Canopy.CODEC);
    static void register(IEventBus bus){
        MODIFIERS.register("forest",()->CODEC);
        MODIFIERS.register(bus);
        TYPES.register(bus);
    }
    public MapCodec<? extends BiomeModifier> codec(){return CODEC;}
    public void modify(Holder<Biome> biome,Phase phase,ModifiableBiomeInfo.BiomeInfo.Builder builder){
        if(phase!=Phase.AFTER_EVERYTHING)return;
        var target=replacement.value();
        if(target.placement().size()!=1 || !(target.placement().getFirst() instanceof Canopy filter))return;
        // Leave datapacks which redirect a tree to a different configured feature alone.
        var original=filter.original;
        if(!original.value().feature().equals(target.feature()))return;
        var features=builder.getGenerationSettings().getFeatures(GenerationStep.Decoration.VEGETAL_DECORATION);
        int index=features.indexOf(original);
        if(index>=0 && !features.contains(replacement))features.set(index,replacement);
    }
    // Continuous across chunk boundaries. Warp the large clearings with shorter edge noise.
    public static double open(long seed,int x,int z){
        int u=x+(int)(24*(Connector.noise(seed^12337,x,z,28)-.5));
        int v=z+(int)(24*(Connector.noise(seed^67261,x,z,33)-.5));
        double t=.77*Connector.noise(seed^0x75c19aL,u,v,48)+.23*Connector.noise(seed^0x3d112aL,x,z,14);
        return Math.clamp((t-.44)*3.25,0,1);
    }
    public static final class Canopy extends PlacementModifier {
        static final MapCodec<Canopy> CODEC=PlacedFeature.CODEC.fieldOf("original").xmap(Canopy::new,c->c.original);
        private final Holder<PlacedFeature> original;
        Canopy(Holder<PlacedFeature> original){this.original=original;}
        public PlacementModifierType<?> type(){return FILTER.get();}
        public Stream<BlockPos> getPositions(PlacementContext ctx,RandomSource random,BlockPos start){
            Stream<BlockPos> points=Stream.of(start);
            // Preserve the actual count, height, biome and survival rules loaded from the pack.
            for(var rule:original.value().placement())
                points=points.flatMap(p->rule.getPositions(ctx,random,p));
            var w=ctx.getLevel();
            if(!Countryside.FOREST.get() || w.getLevel().dimension()!=net.minecraft.world.level.Level.OVERWORLD)
                return points;
            return points.filter(p->{
                var biome=w.getBiome(p);
                if(!biome.is(BiomeTags.IS_FOREST) && !biome.is(BiomeTags.IS_TAIGA))return true;
                double gap=open(w.getSeed(),p.getX(),p.getZ());
                double keep=gap>.82?0:1-gap*gap*1.35;
                return (FieldPlan.mix(w.getSeed()^p.asLong())>>>11)*0x1.0p-53<keep;
            });
        }
    }
}
