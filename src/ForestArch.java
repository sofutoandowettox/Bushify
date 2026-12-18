package bushify;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class ForestArch extends Feature<NoneFeatureConfiguration> {
    public ForestArch(){ super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var w=ctx.level();
        if(Connector.protectedSite(w,ctx.origin())) return false;
        var r=ctx.random();
        if(r.nextInt(100)>=Countryside.FOREST_ARCH_CHANCE.get()) return false;
        int x0=ctx.origin().getX() & ~15, z0=ctx.origin().getZ() & ~15;
        for(var s:w.getChunk(x0>>4,z0>>4).getAllReferences().keySet())
            if(s.step()==GenerationStep.Decoration.SURFACE_STRUCTURES) return false;
        // Try longer corridors first. All checks and writes stay in the source chunk.
        for(int i=0;i<15;i++){
            int radius=4-i/5;
            int x=x0+5+r.nextInt(6), z=z0+5+r.nextInt(6);
            var across=r.nextBoolean()?Direction.EAST:Direction.SOUTH;
            if(tryGap(w,r,x,z,across,radius)) return true;
            if(i>=10 && tryGap(w,r,x,z,across.getClockWise(),radius)) return true;
        }
        return false;
    }

    private static boolean tryGap(WorldGenLevel w,RandomSource r,int x,int z,Direction across,int radius) {
        Direction along=across.getClockWise();
        var origin=new BlockPos(x,0,z);
        if(Countryside.FOREST.get() && ForestStand.open(w.getSeed(),x,z)>.62)return false;
        int low=Integer.MAX_VALUE,top=Integer.MIN_VALUE;
        var roots=new java.util.ArrayList<BlockPos>();
        for(int j=-radius;j<=radius;j++){
            boolean pair=Math.abs(j)==radius || (radius>=3 && j==0);
            for(int i=-4;i<=4;i++){
                if(Math.abs(i)>1 && !(pair && Math.abs(i)==4)) continue;
                var col=origin.relative(along,j).relative(across,i);
                int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,col.getX(),col.getZ());
                if(y<=w.getMinBuildHeight() || y+10>=w.getMaxBuildHeight()) return false;
                var p=col.atY(y);
                if(!Woodland.soil(w.getBlockState(p.below()))) return false;
                var state=w.getBlockState(p);
                if(!state.isAir() && !state.is(Blocks.SHORT_GRASS) && !state.is(Blocks.FERN)
                        && !state.is(Blocks.MOSS_CARPET)) return false;
                if(Math.abs(i)==4) roots.add(p);
                low=Math.min(low,y);
                top=Math.max(top,y);
                if(top-low>2) return false;
                if(Math.abs(i)<=1) for(int h=1;h<=2;h++) if(!w.isEmptyBlock(p.above(h))) return false;
            }
        }
        var biome=w.getBiome(origin.atY(top));
        if(!biome.is(Habitat.WOODS) || biome.is(BiomeTags.IS_RIVER)) return false;
        if(Connector.sample(w,origin.atY(top)).cover()<.26) return false;
        int roof=top+5+r.nextInt(2);
        var wood=new java.util.LinkedHashMap<BlockPos,Direction.Axis>();
        for(var root:roots){
            var inward=(across==Direction.EAST?root.getX()<x:root.getZ()<z)?across:across.getOpposite();
            var tip=root;
            // Each successive section moves towards the other tree, starting at knee height.
            int[] turns={root.getY()+1+r.nextInt(2),top+3,roof-1,roof};
            for(int turn:turns){
                while(tip.getY()<turn){
                    wood.putIfAbsent(tip,Direction.Axis.Y);
                    tip=tip.above();
                }
                wood.put(tip,across.getAxis());
                tip=tip.relative(inward);
                wood.put(tip,across.getAxis());
            }
        }
        for(var q:wood.keySet()){
            var old=w.getBlockState(q);
            if(old.isAir() || roots.contains(q)) continue;
            if(!(old.getBlock() instanceof LeavesBlock) || old.getValue(LeavesBlock.PERSISTENT)
                    || !old.getFluidState().isEmpty()) return false;
        }
        var tree=LocalTree.at(w,origin.atY(top));
        var log=tree.log().defaultBlockState();
        wood.forEach((q,axis)->w.setBlock(q,log.setValue(RotatedPillarBlock.AXIS,axis),2));
        var leaves=tree.leaves().defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        for(int j=-radius-1;j<=radius+1;j++){
            int width=Math.abs(j)>radius?1:2+r.nextInt(2);
            for(int i=-width;i<=width;i++){
                var p=origin.atY(roof).relative(along,j).relative(across,i);
                int fringe=Math.abs(i)<2?0:r.nextInt(3);
                int cap=Math.abs(i)==0?1+r.nextInt(2):r.nextInt(2);
                for(int h=-fringe;h<=cap;h++){
                    var q=p.above(h);
                    if(w.isEmptyBlock(q)) w.setBlock(q,leaves,2);
                }
            }
        }
        return true;
    }
}
