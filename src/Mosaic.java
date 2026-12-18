package bushify;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;

final class Mosaic {
    private static BlockPos surface(WorldGenLevel w,int x,int z){
        int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        if(y<=w.getMinBuildHeight() || y+12>=w.getMaxBuildHeight()) return null;
        var p=new BlockPos(x,y,z);
        var state=w.getBlockState(p);
        if(!Woodland.soil(w.getBlockState(p.below())) || !(state.isAir() || state.is(Blocks.SHORT_GRASS))) return null;
        return p;
    }
    static boolean place(WorldGenLevel w,RandomSource r,BlockPos c,boolean forest){
        if(!forest){
            if(Ecosystem.at(w.getBiome(c))!=Ecosystem.PASTURE || r.nextInt(36)!=0) return false;
            var p=surface(w,c.getX(),c.getZ());
            if(p==null || Woodland.bank(w,p)) return false;
            for(int i=-5;i<=5;i++) for(int j=-5;j<=5;j++){
                var q=surface(w,p.getX()+i,p.getZ()+j);
                if(q==null || Math.abs(q.getY()-p.getY())>2 ||
                    w.getHeight(Heightmap.Types.MOTION_BLOCKING,q.getX(),q.getZ())>q.getY()+1) return false;
            }
            return LeaningTree.grow(w,r,p,Direction.from2DDataValue(r.nextInt(4)),LocalTree.at(w,p),true);
        }
        boolean placed=bank(w,r,c);
        var region=Ecosystem.at(w.getBiome(c));
        if((region==Ecosystem.KARELIAN || region==Ecosystem.JAPANESE) && r.nextInt(9)==0){
            for(int n=0;n<3;n++){
                int x=c.getX()+r.nextInt(9)-4,z=c.getZ()+r.nextInt(9)-4;
                for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++){
                    if(Math.abs(dx)+Math.abs(dz)>1 || ((dx!=0 || dz!=0) && r.nextBoolean())) continue;
                    var p=surface(w,x+dx,z+dz);
                    if(p==null || !w.isEmptyBlock(p) || !w.isEmptyBlock(p.above()) || Woodland.bank(w,p)) continue;
                    w.setBlock(p,(r.nextBoolean()?Blocks.MOSSY_COBBLESTONE:Blocks.ANDESITE).defaultBlockState(),2);
                    if(dx==0 && dz==0 && r.nextBoolean()) w.setBlock(p.above(),Blocks.MOSS_CARPET.defaultBlockState(),2);
                    placed=true;
                }
            }
        }
        if(!Countryside.GLADES.get()) return placed;
        for(int i=-8;i<8;i++) for(int j=-8;j<8;j++){
            int x=c.getX()+i,z=c.getZ()+j;
            double open=Connector.opening(w.getSeed(),x,z);
            if(open<.44 || open>.83 || Math.floorMod(FieldPlan.mix(w.getSeed()^x*73428767L^z*912931L),100)>=18) continue;
            var p=surface(w,x,z);
            if(p==null || !w.isEmptyBlock(p) || !w.getBiome(p).is(Habitat.WOODS) ||
                    w.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z)>p.getY()+1) continue;
            Block plant=switch(region){
                case KARELIAN,TUNDRA -> Bushify.GRASS.get();
                case TROPICAL -> Bushify.BROMELIAD.get();
                case BIRCH,JAPANESE -> Bushify.BELL.get();
                default -> Bushify.YARROW.get();
            };
            var state=plant.defaultBlockState();
            if(state.canSurvive(w,p)) placed|=w.setBlock(p,state,2);
        }
        return placed;
    }

    static boolean bank(WorldGenLevel w,RandomSource r,BlockPos c){
        if(r.nextInt(4)!=0) return false;
        for(int t=0;t<24;t++){
            int x=c.getX()+r.nextInt(12)-6,z=c.getZ()+r.nextInt(12)-6;
            var p=surface(w,x,z);
            if(p==null || !Woodland.bank(w,p)) continue;
            var dir=Direction.from2DDataValue(r.nextInt(4));
            int length=3+r.nextInt(3);
            var end=p.relative(dir,length-1);
            if(!Connector.inside(c,end.getX(),end.getZ())) continue;
            boolean clear=true;
            for(int i=0;i<length;i++){
                var q=p.relative(dir,i);
                if(!w.isEmptyBlock(q) || !w.isEmptyBlock(q.above()) || !Woodland.soil(w.getBlockState(q.below()))){
                    clear=false;
                    break;
                }
            }
            if(!clear) continue;
            var wood=LocalTree.at(w,p).log().defaultBlockState().setValue(RotatedPillarBlock.AXIS,dir.getAxis());
            for(int i=0;i<length;i++){
                var q=p.relative(dir,i);
                w.setBlock(q,wood,2);
                if(r.nextBoolean()) w.setBlock(q.above(),Blocks.MOSS_CARPET.defaultBlockState(),2);
            }
            return true;
        }
        return false;
    }
}
