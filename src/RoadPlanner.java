package bushify;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.*;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Coordinates are local to the chunk: v along the route, u across it. */
final class RoadPlanner {
    private static final int[] STEP={-16,-1,1,16};
    private static final Set<String> COVER=Set.of("regions_unexplored:grass_sprouts",
        "wilderflowers:clovers","wilderflowers:moody_wildflowers");
    private record Cell(BlockPos floor,boolean water,int cost){
        int height(){return floor.getY();}
    }
    private final Cell[] cells=new Cell[256];
    private final int[] width=new int[256];
    private final int[] centre=new int[16];
    private final WorldGenLevel w;
    private final int u0,v0;
    private final boolean side;
    private final List<BoundingBox> boxes;

    static boolean build(WorldGenLevel w,int x,int z,VillageRoads.Link line,List<BoundingBox> boxes){
        boolean side=line.sideways();
        int u=side?z:x,v=side?x:z;
        if(v>line.end() || v+15<line.start() || Math.abs(line.middle(v+8)-u-8)>24) return false;
        return new RoadPlanner(w,u,v,side,boxes).run(line);
    }
    private RoadPlanner(WorldGenLevel w,int u,int v,boolean side,List<BoundingBox> boxes){
        this.w=w; u0=u; v0=v; this.side=side; this.boxes=boxes;
    }
    private boolean masonry;
    private boolean run(VillageRoads.Link line){
        if(Countryside.FARMSITES.get()){
            var src=w.getLevel().getChunkSource();
            for(int t=0;t<=4;t++){
                int x=line.x()+(line.endX()-line.x())*t/4,z=line.z()+(line.endZ()-line.z())*t/4;
                if(Downs.district(w.getSeed(),x,z) && Downs.eligible(src.getGenerator().getBiomeSource()
                    .getNoiseBiome(x>>2,20,z>>2,src.randomState().sampler()),80,w.getSeaLevel())){
                    masonry=true;break;
                }
            }
        }
        // Rasterize the same four-connected guide on both sides of a chunk seam.
        var guide=new ArrayList<Integer>();
        for(int v=0;v<16;v++){
            int b=centre[v]=line.middle(v0+v)-u0;
            if(v0+v<line.start() || v0+v>line.end()) continue;
            int a=v0+v==line.start()?b:line.middle(v0+v-1)-u0;
            for(int u=a;;u+=Integer.signum(b-a)){
                if(u>=0 && u<16) guide.add(v*16+u);
                if(u==b) break;
            }
        }
        if(guide.isEmpty()) return false;
        for(int i=0;i<256;i++){
            int u=i%16,v=i/16;
            if(Math.abs(u-centre[v])<=10) cells[i]=sample(u,v);
        }
        route(guide,0,guide.size()-1,0);
        // Where a trunk crosses the border, join the other lip too if reachable.
        // This leaves a short fork rather than a dead end on the opposite bank.
        bypass(guide.getFirst());
        bypass(guide.getLast());
        // Add shoulders only on walkable adjacent ground. Keep the centre clear of posts.
        for(int i=0;i<256;i++) if(width[i]==1){
            for(int d:STEP){
                int j=i+d;
                if(!near(i,j) || cells[j]==null || width[j]==1 ||
                   Math.abs(cells[i].height()-cells[j].height())>1) continue;
                width[j]=2;
            }
        }
        for(int i=0;i<256;i++) if(width[i]==2 && cells[i].water){
            for(int d:new int[]{-1,1}){
                int j=i+d;
                if(near(i,j) && cells[j]!=null && cells[j].water && width[j]==0) width[j]=3;
            }
        }
        boolean changed=false;
        for(int i=0;i<256;i++) if(width[i]!=0) changed|=write(i);
        return changed;
    }

    private void bypass(int target){
        if(cells[target]!=null) return;
        int stride=(target/16==0 || target/16==15)?1:(target%16==0 || target%16==15)?16:0;
        if(stride==0) return;
        for(int sign:new int[]{-1,1}){
            int d=sign*stride,exit=target;
            for(int n=0;n<4 && near(exit,exit+d);n++){
                exit+=d;
                if(cells[exit]==null) continue;
                if(width[exit]!=0) break;
                var todo=new ArrayDeque<Integer>();
                int[] from=new int[256];
                Arrays.fill(from,-1);
                from[exit]=exit;todo.add(exit);
                while(!todo.isEmpty()){
                    int i=todo.remove();
                    if(width[i]==1){
                        for(int j=i;j!=exit;j=from[j]) width[j]=1;
                        width[exit]=1;
                        break;
                    }
                    for(int step:STEP){
                        int j=i+step;
                        if(!near(i,j) || cells[j]==null || from[j]!=-1 || cells[j].water
                            || Math.abs(cells[j].height()-cells[i].height())>1
                            || Math.abs(j%16-target%16)+Math.abs(j/16-target/16)>6) continue;
                        from[j]=i;todo.add(j);
                    }
                }
                break;
            }
        }
    }

    private Cell sample(int u,int v){
        int x=side?v0+v:u0+u,z=side?u0+u:v0+v;
        int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
        if(y<w.getMinBuildHeight()+16 || y+4>=w.getMaxBuildHeight()) return null;
        var p=new BlockPos(x,y,z);
        var floor=w.getBlockState(p);
        // Look beneath a high canopy, never cut logs or mushroom stems.
        if(floor.is(BlockTags.LOGS) || floor.is(Blocks.RED_MUSHROOM_BLOCK) || floor.is(Blocks.BROWN_MUSHROOM_BLOCK)){
            for(int k=1;k<=14;k++){
                var below=w.getBlockState(p.below(k));
                if(below.isAir() || below.is(BlockTags.LEAVES) || below.is(BlockTags.LOGS)
                    || below.is(Blocks.RED_MUSHROOM_BLOCK) || below.is(Blocks.BROWN_MUSHROOM_BLOCK)
                    || cover(below)) continue;
                p=p.below(k); floor=below; break;
            }
        }
        int cost=0;
        boolean water=floor.is(Blocks.WATER)||floor.is(Blocks.ICE);
        if(water){
            if(!Countryside.BRIDGES.get() || (!floor.is(Blocks.ICE) && !floor.getFluidState().isSource())
                || w.getBiome(p).is(BiomeTags.IS_OCEAN) || !w.isEmptyBlock(p.above())) return null;
            if(!w.getBiome(p).is(BiomeTags.IS_RIVER) && Math.abs(p.getY()+1-w.getSeaLevel())>1) return null;
            p=p.above(); cost=9;
        }else if(!Woodland.soil(floor) && !floor.is(Blocks.DIRT_PATH) && !floor.is(Blocks.SAND)
            && !floor.is(Blocks.GRAVEL) && !floor.is(Blocks.ROOTED_DIRT) && !floor.is(Blocks.STONE)
            && !floor.is(Blocks.ANDESITE) && !floor.is(Blocks.GRANITE)) return null;
        for(var box:boxes)
            if(box.intersects(x-1,z-1,x+1,z+1) && box.maxY()>=p.getY()-(water?9:1) && box.minY()<=p.getY()+3) return null;
        var top=w.getBlockState(p.above());
        if(!top.isAir()){
            if(water || !cover(top)) return null;
            cost+=top.is(Blocks.SHORT_GRASS)?1:6;
        }
        if(water && !w.isEmptyBlock(p.above(2))) return null;
        if(!clearance(w.getBlockState(p.above(2))) && !((top.is(Blocks.TALL_GRASS)||top.is(Blocks.LARGE_FERN))
                && w.getBlockState(p.above(2)).is(top.getBlock()))) return null;
        if(!w.isEmptyBlock(p.above(3))) cost+=12;
        if(!w.isEmptyBlock(p.above(2))) cost+=8;
        return new Cell(p,water,cost);
    }
    private static boolean clearance(BlockState s){
        return s.isAir() || (s.is(BlockTags.LEAVES) && s.hasProperty(LeavesBlock.PERSISTENT)
            && !s.getValue(LeavesBlock.PERSISTENT));
    }
    private static boolean cover(BlockState s){
        return clearance(s) || s.is(Blocks.MOSS_CARPET) || s.is(Blocks.SHORT_GRASS)||s.is(Blocks.FERN)||s.is(Blocks.TALL_GRASS)||s.is(Blocks.LARGE_FERN)
            || s.is(Blocks.SNOW)||COVER.contains(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString());
    }
    private static boolean near(int a,int b){
        return b>=0 && b<256 && Math.abs(a%16-b%16)+Math.abs(a/16-b/16)==1;
    }
    // When a trunk straddles the seam, both chunks prefer the lower world
    // coordinate along that seam, even when the other side is slightly shorter.
    private int portal(int i,int target){
        int dx=Math.abs(i%16-target%16),dz=Math.abs(i/16-target/16);
        if(dx+dz>5) return -1;
        boolean misses=((target%16==0 || target%16==15) && dx!=0)
            || ((target/16==0 || target/16==15) && dz!=0);
        boolean seam=target/16==0 || target/16==15 || target%16==0 || target%16==15;
        if(!seam) return 55*(dx+dz);
        int positive=(target/16==0 || target/16==15)?i%16-target%16:i/16-target/16;
        return (misses?1600:0)+180*(dx+dz)+(positive>0 && cells[target]==null?440:0);
    }
    private record Visit(int index,int cost) implements Comparable<Visit>{
        public int compareTo(Visit other){
            return cost==other.cost?Integer.compare(index,other.index):Integer.compare(cost,other.cost);
        }
    }

    // Dijkstra with multiple possible entrances. Prefer the shared guide at seams,
    // a gentler slope, and two blocks of unobstructed headroom.
    private void route(List<Integer> guide,int lo,int hi,int depth){
        int[] dist=new int[256],prev=new int[256];
        Arrays.fill(dist,Integer.MAX_VALUE); Arrays.fill(prev,-1);
        var queue=new PriorityQueue<Visit>();
        int start=guide.get(lo),end=guide.get(hi);
        for(int i=0;i<256;i++) if(cells[i]!=null){
            int cost=portal(i,start);
            if(cost>=0) queue.add(new Visit(i,dist[i]=cost));
        }
        int finish=-1,best=Integer.MAX_VALUE;
        while(!queue.isEmpty()){
            var q=queue.remove();
            int i=q.index;
            if(q.cost>=best) break;
            if(q.cost!=dist[i]) continue;
            int tail=portal(i,end);
            if(tail>=0 && q.cost+tail<best){best=q.cost+tail;finish=i;}
            for(int d:STEP){
                int j=i+d;
                if(!near(i,j) || cells[j]==null) continue;
                int rise=Math.abs(cells[i].height()-cells[j].height());
                if(rise>1) continue;
                int offset=Math.abs(j%16-centre[j/16]);
                int score=q.cost+10+rise*18+cells[j].cost+offset*2;
                if(prev[i]!=-1){
                    if(i-prev[i]!=d) score+=4;
                    if(rise>0 && cells[prev[i]].height()!=cells[i].height()) score+=28;
                }
                if(score<dist[j]){
                    dist[j]=score;prev[j]=i;queue.add(new Visit(j,score));
                }
            }
        }
        if(finish<0){
            // A protected building may bisect the entire chunk. Stop at each approach.
            if(hi-lo>4 && depth<3){
                int mid=(lo+hi)/2;
                route(guide,lo,mid,depth+1);
                route(guide,mid,hi,depth+1);
            }
            return;
        }
        for(int i=finish;i!=-1;i=prev[i]) width[i]=1;
    }

    private boolean write(int i){
        var cell=cells[i];
        var p=cell.floor;
        if(!cell.water){
            var top=w.getBlockState(p.above());
            if(top.is(Blocks.TALL_GRASS)||top.is(Blocks.LARGE_FERN)||w.getBlockState(p.above(2)).is(BlockTags.LEAVES)) w.setBlock(p.above(2),Blocks.AIR.defaultBlockState(),2);
            if(!top.isAir()) w.setBlock(p.above(),Blocks.AIR.defaultBlockState(),2);
            int roll=Math.floorMod(FieldPlan.mix(w.getSeed()^p.getX()*73428767L^p.getZ()*912931L),100);
            return w.setBlock(p,(roll<23?Blocks.COARSE_DIRT:Blocks.DIRT_PATH).defaultBlockState(),2);
        }
        boolean edge=width[i]==3;
        boolean pier=edge && Math.floorMod(v0+i/16,6)==0;
        if(pier){
            int depth=1;
            while(depth<=8 && w.getBlockState(p.below(depth)).is(Blocks.WATER)) depth++;
            var bed=w.getBlockState(p.below(depth));
            if(depth<=8 && (bed.is(Blocks.GRAVEL)||bed.is(Blocks.SAND)||bed.is(Blocks.CLAY)||
                bed.is(Blocks.DIRT)||bed.is(Blocks.STONE))){
                for(int k=1;k<depth;k++) w.setBlock(p.below(k),(masonry?Blocks.STONE_BRICK_WALL:Blocks.OAK_FENCE).defaultBlockState()
                    .setValue(FenceBlock.WATERLOGGED,true),2);
            }
        }
        Block deck=masonry?(edge?Blocks.MOSSY_STONE_BRICKS:Blocks.STONE_BRICKS)
                :(edge?Blocks.STRIPPED_SPRUCE_LOG:Blocks.SPRUCE_PLANKS);
        boolean changed=w.setBlock(p,deck.defaultBlockState(),2);
        if(pier) w.setBlock(p.above(),(masonry?Blocks.STONE_BRICK_WALL:Blocks.SPRUCE_FENCE).defaultBlockState(),2);
        return changed;
    }
}
