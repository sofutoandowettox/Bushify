package bushify;

import java.util.LinkedHashMap;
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

public final class LeaningTree extends Feature<NoneFeatureConfiguration> {
    public LeaningTree(){super(NoneFeatureConfiguration.CODEC);}

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        var w=ctx.level();
        var r=ctx.random();
        if(r.nextInt(100)>=Countryside.LEANING.get()) return false;
        int x0=ctx.origin().getX() & ~15, z0=ctx.origin().getZ() & ~15;
        for(var s:w.getChunk(x0>>4,z0>>4).getAllReferences().keySet())
            if(s.step()==GenerationStep.Decoration.SURFACE_STRUCTURES) return false;
        LocalTree tree=null;
        for(int i=0;i<6;i++){
            var lean=Direction.from2DDataValue(r.nextInt(4));
            var root=new BlockPos(x0+5+r.nextInt(6),0,z0+5+r.nextInt(6)).relative(lean,-1);
            int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,root.getX(),root.getZ());
            if(y<=w.getMinBuildHeight() || y+12>=w.getMaxBuildHeight()) continue;
            root=root.atY(y);
            if(!Woodland.soil(w.getBlockState(root.below()))) continue;
            var biome=w.getBiome(root);
            if(!biome.is(Habitat.WOODS) || biome.is(BiomeTags.IS_RIVER)) continue;
            if(tree==null) tree=LocalTree.at(w,root);
            if(grow(w,r,root,lean,tree)) return true;
        }
        return false;
    }

    private static boolean grow(WorldGenLevel w,RandomSource r,BlockPos root,Direction lean,LocalTree tree){
        boolean pine=tree.pine();
        var logs=new LinkedHashMap<BlockPos,Direction.Axis>();
        int height=(pine?8:6)+r.nextInt(3), shift=2+r.nextInt(2);
        var tip=root;
        for(int h=0;h<height;h++){
            if(h>0) tip=tip.above();
            logs.put(tip,Direction.Axis.Y);
            if(h%2==1 && h<=2*shift-1){
                tip=tip.relative(lean);
                logs.put(tip,lean.getAxis());
            }
        }
        var side=r.nextBoolean()?lean.getClockWise():lean.getCounterClockWise();
        var fork=tip.below(2);
        if(!pine){
            // Fork at a real trunk segment even when the last step leans.
            for(var p:logs.keySet()) if(p.getY()==tip.getY()-2) fork=p;
            logs.put(fork.relative(side),side.getAxis());
            fork=fork.relative(side,2);
            logs.put(fork,side.getAxis());
            logs.put(fork.above(),Direction.Axis.Y);
        }
        for(var p:logs.keySet()){
            var old=w.getBlockState(p);
            if(!old.isAir() && !(p.equals(root) && (old.is(Blocks.SHORT_GRASS)||old.is(Blocks.FERN)))) return false;
        }
        var crown=new java.util.LinkedHashSet<BlockPos>();
        for(int dy=pine?-4:-2;dy<=1;dy++){
            int radius=pine?(dy==-4 || dy==-2?2:dy==1?0:1):(dy==1?1:2);
            for(int dx=-radius;dx<=radius;dx++) for(int dz=-radius;dz<=radius;dz++){
                if(dx*dx+dz*dz>radius*radius+1 && (pine || r.nextInt(4)!=0)) continue;
                crown.add(tip.offset(dx,dy,dz));
            }
        }
        if(!pine) for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++)
            crown.add(fork.offset(dx,1,dz));
        crown.removeAll(logs.keySet());
        crown.removeIf(p->!w.isEmptyBlock(p));
        if(crown.size()<(pine?26:38) || !crown.contains(tip.above())) return false;
        var wood=tree.log().defaultBlockState();
        var leaves=tree.leaves().defaultBlockState();
        logs.forEach((p,axis)->w.setBlock(p,wood.setValue(RotatedPillarBlock.AXIS,axis),2));
        // Expand from connected wood so leaves decay normally after felling.
        var front=new java.util.ArrayList<>(logs.keySet());
        for(int d=1;d<=6 && !front.isEmpty();d++){
            var next=new java.util.ArrayList<BlockPos>();
            for(var p:front) for(var dir:Direction.values()){
                var q=p.relative(dir);
                if(crown.remove(q)){
                    w.setBlock(q,leaves.setValue(LeavesBlock.DISTANCE,d),2);
                    next.add(q);
                }
            }
            front=next;
        }
        return true;
    }
}
