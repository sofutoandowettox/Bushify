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
        if(Connector.protectedSite(w,ctx.origin())) return false;
        var r=ctx.random();
        boolean leanRoll=r.nextInt(100)<Countryside.LEANING.get();
        int x0=ctx.origin().getX() & ~15, z0=ctx.origin().getZ() & ~15;
        for(var s:w.getChunk(x0>>4,z0>>4).getAllReferences().keySet())
            if(s.step()==GenerationStep.Decoration.SURFACE_STRUCTURES) return false;
        boolean stand=Countryside.AGES.get() && w.getLevel().dimension()==net.minecraft.world.level.Level.OVERWORLD
            && ageGroup(w,x0,z0);
        if(stand || !leanRoll)return stand;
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
            if(Connector.sample(w,root).cover()*Ecosystem.at(biome).trees<.39) return false;
            if(tree==null) tree=LocalTree.at(w,root);
            if(grow(w,r,root,lean,tree,false)) return true;
        }
        return false;
    }

    private enum Age { YOUNG, MATURE, OLD }
    private static boolean ageGroup(WorldGenLevel w,int x,int z){
        long seed=w.getSeed();
        var r=RandomSource.create(FieldPlan.mix(seed^x*73428767L^z*912931L^0x871bcL));
        double gap=Countryside.FOREST.get()?ForestStand.open(seed,x+8,z+8):0;
        if(gap>.82 || r.nextDouble()>(gap>.32?.78:.49))return false;
        double cohort=Connector.noise(seed^0x781acL,x+8,z+8,37)*.66+r.nextDouble()*.34;
        Age age=gap>.54 || cohort<.36?Age.YOUNG:cohort>.60?Age.OLD:Age.MATURE;
        int border=age==Age.OLD?5:age==Age.YOUNG?2:4;
        int goal=age==Age.YOUNG?2+r.nextInt(3):1;
        int placed=0;
        for(int i=0;i<12 && placed<goal;i++){
            int u=x+border+r.nextInt(16-2*border),v=z+border+r.nextInt(16-2*border);
            int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,u,v);
            if(y<=w.getMinBuildHeight() || y+22>=w.getMaxBuildHeight())continue;
            var p=new BlockPos(u,y,v);
            var b=w.getBiome(p);
            if(!b.is(Habitat.WOODS) || b.is(BiomeTags.IS_RIVER) || !Woodland.soil(w.getBlockState(p.below())))continue;
            if(Countryside.FOREST.get() && ForestStand.open(seed,u,v)>.82)continue;
            if(age==Age.YOUNG && w.getHeight(Heightmap.Types.MOTION_BLOCKING,u,v)>y+1)continue;
            var tree=LocalTree.at(w,p);
            if(vintage(w,r,p,tree,age))placed++;
        }
        return placed>0;
    }
    private static boolean vintage(WorldGenLevel w,RandomSource r,BlockPos root,LocalTree tree,Age age){
        boolean pine=tree.pine(),old=age==Age.OLD,young=age==Age.YOUNG;
        int height=switch(age){
            case YOUNG -> 2+r.nextInt(3)+(pine?1:0);
            case MATURE -> 6+r.nextInt(3)+(pine?3:0);
            case OLD -> 10+r.nextInt(4)+(pine?4:0);
        };
        var logs=new LinkedHashMap<BlockPos,Direction.Axis>();
        var crown=new java.util.LinkedHashSet<BlockPos>();
        for(int h=0;h<height;h++)logs.put(root.above(h),Direction.Axis.Y);
        var tip=root.above(height-1);
        int start=r.nextInt(4);
        if(old)for(int j=0;j<4;j++){
            var foot=root.relative(Direction.from2DDataValue(j));
            if(r.nextBoolean() && Woodland.soil(w.getBlockState(foot.below())) && w.isEmptyBlock(foot))
                logs.put(foot,Direction.Axis.Y);
        }
        if(pine){
            int depth=young?height-2:old?9:6;
            for(int h=-1;h<=depth;h++){
                int radius=h<0?0:young?1:1+h/4;
                if(h%2==1 && radius>1)radius--;
                var center=tip.below(h);
                if(radius>=2)for(var d:Direction.Plane.HORIZONTAL)
                    if(r.nextInt(4)!=0)logs.put(center.relative(d),d.getAxis());
                for(int i=-radius;i<=radius;i++)for(int j=-radius;j<=radius;j++)
                    if(i*i+j*j<=radius*radius+(r.nextBoolean()?1:0))crown.add(center.offset(i,0,j));
            }
        }else{
            tuft(crown,tip,young?1:2,r);
            int limbs=young?0:old?4:2;
            for(int j=0;j<limbs;j++){
                var d=Direction.from2DDataValue((start+j*(old?1:2))&3);
                var elbow=tip.below(old?2+r.nextInt(4):2);
                int reach=old?2+r.nextInt(2):2;
                for(int k=1;k<=reach;k++){
                    elbow=elbow.relative(d);
                    logs.put(elbow,d.getAxis());
                    if(k==1 || k==reach && old){
                        elbow=elbow.above();
                        logs.put(elbow,Direction.Axis.Y);
                    }
                }
                tuft(crown,elbow,old?2:1,r);
            }
        }
        for(var p:logs.keySet()){
            var s=w.getBlockState(p);
            if(!s.isAir() && !(p.equals(root) && (s.is(Blocks.SHORT_GRASS)||s.is(Blocks.FERN))))return false;
        }
        crown.removeAll(logs.keySet());
        int planned=crown.size();
        crown.removeIf(p->!w.isEmptyBlock(p));
        if(!crown.contains(tip.above()) || crown.size()*10<planned*7)return false;
        if(Boolean.getBoolean("bushify.qa.forest"))System.out.println("STAND_TREE age="+age+" root="+root+" height="+height+" pine="+pine);
        return commit(w,tree,logs,crown);
    }
    private static void tuft(java.util.Set<BlockPos> crown,BlockPos center,int radius,RandomSource r){
        for(int i=-radius;i<=radius;i++)for(int j=-radius;j<=radius;j++)for(int h=-1;h<=1;h++){
            int d=i*i+j*j+2*h*h;
            if(d<=radius*radius+1 || d==radius*radius+2 && r.nextBoolean())crown.add(center.offset(i,h,j));
        }
    }

    static boolean grow(WorldGenLevel w,RandomSource r,BlockPos root,Direction lean,LocalTree tree,boolean spreading){
        boolean pine=tree.pine();
        var logs=new LinkedHashMap<BlockPos,Direction.Axis>();
        int height=(pine?8:6)+r.nextInt(3), shift=spreading?1:2+r.nextInt(2);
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
        if(spreading){
            for(var d:Direction.Plane.HORIZONTAL){
                var branch=tip.below(2);
                for(int n=1;n<=3;n++) logs.put(branch.relative(d,n),d.getAxis());
                logs.put(branch.relative(d,3).above(),Direction.Axis.Y);
            }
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
        if(spreading) for(var d:Direction.Plane.HORIZONTAL){
            var end=tip.relative(d,3);
            for(int i=-2;i<=2;i++) for(int j=-2;j<=2;j++) for(int h=-1;h<=1;h++)
                if(i*i+j*j+2*h*h<=5) crown.add(end.offset(i,h,j));
        }
        crown.removeAll(logs.keySet());
        crown.removeIf(p->!w.isEmptyBlock(p));
        if(crown.size()<(pine?26:38) || !crown.contains(tip.above())) return false;
        return commit(w,tree,logs,crown);
    }
    private static boolean commit(WorldGenLevel w,LocalTree tree,LinkedHashMap<BlockPos,Direction.Axis> logs,
                                  java.util.Set<BlockPos> crown){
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
