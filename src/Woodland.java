package bushify;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.phys.shapes.*;

final class Woodland extends Feature<NoneFeatureConfiguration> {
    static final TagKey<Block> CONIFERS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("bushify","conifer_leaves"));

    Woodland() { super(NoneFeatureConfiguration.CODEC); }

    static final class Bough extends Block {
        Bough() { super(Properties.of().noCollission().instabreak().sound(SoundType.GRASS)); }
        static final VoxelShape OUTLINE = box(2,3,2,14,16,14);
        protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx) {
            return OUTLINE;
        }
        protected boolean canSurvive(BlockState state,LevelReader world,BlockPos pos) {
            return world.getBlockState(pos.above()).is(CONIFERS);
        }
        protected BlockState updateShape(BlockState state,Direction side,BlockState other,LevelAccessor world,
                                         BlockPos pos,BlockPos adjacent) {
            return side==Direction.UP && !other.is(CONIFERS) ? Blocks.AIR.defaultBlockState() : state;
        }
    }

    static boolean bank(LevelReader w,BlockPos pos) {
        for(Direction side:Direction.Plane.HORIZONTAL) {
            var next=pos.relative(side);
            if(!Connector.inside(pos,next.getX(),next.getZ())) continue;
            if(w.getFluidState(next.below()).is(FluidTags.WATER)
                    || w.getFluidState(next).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    static boolean soil(BlockState g) {
        return g.is(Blocks.GRASS_BLOCK) || g.is(Blocks.PODZOL) || g.is(Blocks.MOSS_BLOCK)
                || g.is(Blocks.COARSE_DIRT) || g.is(Blocks.DIRT);
    }

    // Work on a short strip at each sample. Do not search entire chunks for trees or water.
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var w=ctx.level();
        if(Connector.protectedSite(w,ctx.origin())) return false;
        var rand=ctx.random();
        var c=ctx.origin();
        boolean alongX=rand.nextBoolean(), changed=false;
        for(int i=-2;i<=2;i++) {
            int x=c.getX()+(alongX?i:0), z=c.getZ()+(alongX?0:i);
            if(!Connector.inside(c,x,z)) continue;
            int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            if(y<=w.getMinBuildHeight() || y>=w.getMaxBuildHeight()-8) continue;
            var p=new BlockPos(x,y,z);
            var g=w.getBlockState(p.below());
            boolean soil=soil(g);
            if(!soil && !g.is(Blocks.STONE) && !g.is(Blocks.ANDESITE)
                    && !g.is(Blocks.GRANITE) && !g.is(Blocks.COBBLESTONE)) continue;
            if(rand.nextInt(3)==0) {
                for(int h=2;h<=6;h++) {
                    var q=p.above(h);
                    var ceiling=w.getBlockState(q);
                    if(ceiling.isAir()) continue;
                    if(ceiling.is(CONIFERS) && w.isEmptyBlock(q.below()))
                        changed |= w.setBlock(q.below(),Bushify.BOUGH.get().defaultBlockState(),2);
                    break;
                }
            }
            if(!w.isEmptyBlock(p)) continue;
            Block plant=null;
            if(soil && bank(w,p)) plant=Bushify.SEDGE.get();
            else {
                boolean trunk=false;
                for(Direction side:Direction.Plane.HORIZONTAL)
                    if(Connector.inside(p,p.relative(side).getX(),p.relative(side).getZ()) && w.getBlockState(p.relative(side)).is(BlockTags.LOGS)) {trunk=true; break;}
                if(trunk || (!soil && rand.nextInt(5)==0)) plant=Blocks.MOSS_CARPET;
                else if(soil && rand.nextInt(16)==0 && w.isEmptyBlock(p.above())) plant=Bushify.FERN.get();
            }
            if(plant!=null && plant.defaultBlockState().canSurvive(w,p))
                changed |= w.setBlock(p,plant.defaultBlockState(),2);
        }
        return changed;
    }
}
