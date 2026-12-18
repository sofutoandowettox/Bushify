package bushify;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.LinkedHashSet;

/** Sample a continuous lane in world coordinates, writing only into the current chunk. */
final class CountryLane {
    record Route(long key,int base,double phase) {
        int mid(int v){
            return base+(int)Math.round(15*Math.sin(v*.029+phase)+4*Math.cos(v*.103-phase));
        }
        int side(int v){
            int section=Math.floorDiv(v,64);
            long h=FieldPlan.mix(key+section*73428767L);
            int k=Math.floorMod(v,64);
            if(k<4 || k>54 || Math.abs(k-22-(int)((h>>>12)%13))<=2 || (h&7)==0) return 0;
            return (h&8)==0?-1:1;
        }
    }

    private static BlockPos site(WorldGenLevel w,boolean turned,int u,int v){
        int x=turned?v:u,z=turned?u:v;
        int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        if(y<=w.getMinBuildHeight() || y+2>=w.getMaxBuildHeight()) return null;
        var p=new BlockPos(x,y,z);
        var b=w.getBiome(p);
        if(!b.is(Countryside.FARMS) && !b.is(Habitat.MEADOW)) return null;
        if(b.is(Habitat.WOODS) || !w.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) return null;
        var plant=w.getBlockState(p);
        if(!plant.isAir() && !plant.is(Blocks.SHORT_GRASS)) return null;
        if(!w.isEmptyBlock(p.above()) || Woodland.bank(w,p)) return null;
        return p;
    }

    static boolean place(WorldGenLevel w,BlockPos c){
        long seed=FieldPlan.mix(w.getSeed()^0x645336afL);
        boolean turned=(seed&1)==0;
        int u0=(turned?c.getZ():c.getX())-8,v0=(turned?c.getX():c.getZ())-8;
        int strip=Math.floorDiv(u0,144);
        long h=FieldPlan.mix(seed+strip*73428767L);
        Route lane=new Route(h,strip*144+48+(int)((h>>>10)%48),(h&255)*.02454);
        if(Math.abs(lane.base-u0-8)>35) return false;
        var walls=new LinkedHashSet<BlockPos>();
        boolean changed=false;
        for(int v=v0;v<v0+16;v++){
            int mid=lane.mid(v),side=lane.side(v);
            int prev=lane.mid(v-1);
            long verge=FieldPlan.mix(h^Math.floorDiv(v,96)*912931L);
            int clump=Math.floorMod(v,96)-10-(int)((verge>>>8)%72);
            for(int u=Math.max(u0,mid-5);u<=Math.min(u0+15,mid+5);u++){
                int off=u-mid;
                int roll=Math.floorMod(FieldPlan.mix(h+912931L*u+73428767L*v),100);
                boolean track=off==0 || off==1 || (off==-1 && roll<28);
                boolean fence=Countryside.WALLS.get() && side!=0 &&
                    (off==side*3 || (side==lane.side(v-1) && u==prev+side*3));
                boolean herbs=Countryside.FORAGE.get() && (verge&3)!=0 && Math.abs(clump)<=1
                        && off==((verge&4)==0?-4:4);
                if(!track && !fence && !herbs) continue;
                var p=site(w,turned,u,v);
                if(p==null) continue;
                if(track){
                    if(!w.isEmptyBlock(p)) w.setBlock(p,Blocks.AIR.defaultBlockState(),2);
                    var block=roll<9?Blocks.GRAVEL:roll<34?Blocks.COARSE_DIRT:Blocks.DIRT_PATH;
                    if(block==Blocks.GRAVEL && !w.getBlockState(p.below(2)).isSolidRender(w,p.below(2))) block=Blocks.COARSE_DIRT;
                    changed|=w.setBlock(p.below(),block.defaultBlockState(),2);
                }else if(fence){
                    walls.add(p);
                }else if(herbs && w.isEmptyBlock(p)){
                    var plant=FlowerPatches.wildCrop((int)(verge>>>32));
                    if(plant!=null && plant.defaultBlockState().canSurvive(w,p))
                        changed|=w.setBlock(p,plant.defaultBlockState(),2);
                }
            }
        }
        for(var p:walls){
            boolean n=walls.contains(p.north()),s=walls.contains(p.south());
            boolean e=walls.contains(p.east()),west=walls.contains(p.west());
            if(!n && !s && !e && !west) continue;
            boolean moss=Connector.noise(h,p.getX(),p.getZ(),6)<.42;
            var state=(moss?Blocks.MOSSY_COBBLESTONE_WALL:Blocks.COBBLESTONE_WALL).defaultBlockState()
                .setValue(WallBlock.NORTH_WALL,n?WallSide.LOW:WallSide.NONE)
                .setValue(WallBlock.SOUTH_WALL,s?WallSide.LOW:WallSide.NONE)
                .setValue(WallBlock.EAST_WALL,e?WallSide.LOW:WallSide.NONE)
                .setValue(WallBlock.WEST_WALL,west?WallSide.LOW:WallSide.NONE)
                .setValue(WallBlock.UP,!((n&&s&&!e&&!west)||(e&&west&&!n&&!s)));
            changed|=w.setBlock(p,state,2);
            w.getChunk(p.getX()>>4,p.getZ()>>4).markPosForPostprocessing(p);
        }
        return changed;
    }
}
