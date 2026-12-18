package bushify;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;

/** Spring and plunge pool. Preflight every cut and the retaining banks before writing. */
final class Cascade {
    private static final Direction[] DIR={Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST};
    private final WorldGenLevel w;
    private final int x,z;
    private final long seed;
    private final int[] height=new int[256];
    private record Run(BlockPos head,Direction dir,int drop,int length,int width){}
    private Cascade(WorldGenLevel w,int x,int z,long seed){
        this.w=w;this.x=x;this.z=z;this.seed=seed;
        for(int i=0;i<256;i++)
            height[i]=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x+i%16,z+i/16)-1;
    }
    private static long priority(long worldSeed,int x,int z){
        return FieldPlan.mix(worldSeed^x*73428767L^z*912931L^0x3721abL);
    }
    static boolean place(WorldGenLevel w,int x,int z){
        long seed=priority(w.getSeed(),x,z);
        boolean water=Countryside.WATER.get() && !Connector.WATER;
        int chance=water && Countryside.STREAMS.get()?Countryside.CASCADES.get():0;
        boolean stream=selected(w.getSeed(),x,z,seed,chance);
        boolean lake=water && Countryside.TARNS.get() && Math.floorMod(seed>>>12,100)<14;
        boolean crag=Countryside.CRAGS.get() && Math.floorMod(seed>>>22,100)<24;
        if(!stream && !lake && !crag) return false;
        Cascade c=new Cascade(w,x,z,seed);
        int low=Arrays.stream(c.height).min().getAsInt(),high=Arrays.stream(c.height).max().getAsInt();
        if(high>=w.getMaxBuildHeight()-4) return false;
        if(stream && high-low>=4 && c.find())return true;
        if(lake && high-low>=2 && high>=w.getSeaLevel()+14 && c.hollow())return true;
        return crag && high-low>=8 && c.outcrop();
    }
    private static boolean selected(long world,int x,int z,long seed,int chance){
        if(Math.floorMod(seed,100)>=chance)return false;
        for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
            long other=priority(world,x+i*16,z+j*16);
            if(other<seed && Math.floorMod(other,100)<chance)return false;
        }
        return true;
    }
    private int top(BlockPos p){
        return height[(p.getZ()-z)*16+p.getX()-x];
    }
    private boolean rock(BlockPos p){
        var b=w.getBlockState(p);
        return Woodland.soil(b)||b.is(Blocks.STONE)||b.is(Blocks.GRANITE)||b.is(Blocks.DIORITE)
            ||b.is(Blocks.ANDESITE)||b.is(Blocks.ROOTED_DIRT)||b.is(Blocks.TUFF)||b.is(Blocks.CALCITE);
    }
    private void put(BlockPos p,Block block){w.setBlock(p,block.defaultBlockState(),2);}
    private Block stone(BlockPos p){
        long n=FieldPlan.mix(seed+p.getY()/2);
        return (FieldPlan.mix(p.asLong()^seed)&7)==0?Blocks.TUFF:
            (n&3)==0?Blocks.ANDESITE:(n&3)==1?Blocks.GRANITE:Blocks.STONE;
    }
    private boolean find(){
        var runs=new ArrayList<Run>();
        for(Direction d:DIR)for(int len:new int[]{11,9,7})for(int a=1;a+len<=13;a++)for(int b=4;b<=10;b++){
            int u=d.getStepX()==0?b:d.getStepX()>0?a:15-a;
            int v=d.getStepZ()==0?b:d.getStepZ()>0?a:15-a;
            var p=new BlockPos(x+u,height[v*16+u],z+v);
            int bottom=top(p.relative(d,len)),drop=p.getY()-bottom;
            if(drop<3 || drop>39 || bottom<w.getSeaLevel()+3)continue;
            if(drop>=7)runs.add(new Run(p,d,drop,len,2));
            runs.add(new Run(p,d,drop,len,1));
        }
        runs.sort(Comparator.comparingInt((Run r)->r.drop+r.length+3*r.width).reversed());
        for(var r:runs)if(plan(r))return true;
        return false;
    }
    // Fit shelves to the actual profile. Limit excavation and never raise the stream bed.
    private boolean plan(Run r){
        var side=r.dir.getClockWise();
        int n=r.length-1,waterline=top(r.head.relative(r.dir,r.length))-1;
        int[] y=new int[n];
        int falls=0,flat=0;
        for(int i=0;i<n;i++){
            var p=r.head.relative(r.dir,i);
            int surface=top(p);
            if(r.width==2)surface=Math.min(surface,top(p.relative(side)));
            int left=top(p.relative(side,-1)),right=top(p.relative(side,r.width));
            int cap=Math.min(surface,Math.min(left,right)+1);
            if(i==0)cap=Math.min(cap,top(p.relative(r.dir,-1)));
            int prev=i==0?cap:y[i-1];
            // Start the next ledge early where a gradual incline would make a staircase.
            y[i]=Math.min(cap,prev);
            if(i>0 && prev>cap && i+1<n && top(p.relative(r.dir))<cap)y[i]--;
            if(y[i]<=waterline || surface-y[i]>3 || prev-y[i]>18)return false;
            if(prev-y[i]>=2)falls++;
            if(prev==y[i])flat++;else flat=0;
            if(flat>6)return false;
        }
        if(y[n-1]-waterline>=2)falls++;
        if(y[0]-waterline<4 || y[n-1]-waterline>18 || (y[0]-waterline>=8 && falls<2))return false;
        var wet=new LinkedHashMap<BlockPos,Integer>();
        var bowl=new LinkedHashSet<BlockPos>();
        for(int i=0;i<n;i++)for(int j=0;j<r.width;j++)
            wet.put(r.head.relative(r.dir,i).relative(side,j).atY(y[i]),i==0?y[i]:y[i-1]);
        var end=r.head.relative(r.dir,r.length).atY(waterline);
        for(int i=-1;i<=1;i++)for(int j=-1;j<=r.width;j++){
            boolean edge=j<0 || j==r.width;
            if(edge && i!=0 && (i<0 || (seed&1)==0))continue;
            var p=end.relative(r.dir,i).relative(side,j);
            bowl.add(p);
            wet.put(p,i==-1?y[n-1]:waterline);
        }
        var banks=new LinkedHashSet<BlockPos>();
        for(var e:wet.entrySet()){
            var p=e.getKey();
            int h=top(p);
            if(h<p.getY() || h-p.getY()>(bowl.contains(p)?5:3))return false;
            for(int k=p.getY()-2;k<=Math.max(h,e.getValue());k++)
                if(k<=h?!rock(p.atY(k)):!w.isEmptyBlock(p.atY(k)))return false;
            if(!w.isEmptyBlock(p.atY(h+1)))return false;
            for(var d:DIR){
                var q=p.relative(d);
                if(wet.containsKey(q))continue;
                if(!bowl.contains(p) && (d==r.dir || (d==r.dir.getOpposite() && !p.equals(r.head) &&
                        !p.equals(r.head.relative(side)))))continue;
                if(bowl.contains(p) && d==r.dir.getOpposite() && wet.containsKey(q.atY(y[n-1])))continue;
                if(!rock(q.below()) || !(rock(q) || top(q)==q.getY()-1 && w.isEmptyBlock(q)))return false;
                banks.add(q);
            }
        }
        // A short rock lip shields the source from the snow/ice surface pass.
        var hood=new LinkedHashSet<BlockPos>();
        for(int j=0;j<r.width;j++){
            var source=r.head.atY(y[0]).relative(side,j);
            var anchor=source.relative(r.dir,-1).above();
            if(!rock(anchor) && !w.isEmptyBlock(anchor))return false;
            hood.add(anchor);
            hood.add(source.above());
        }
        for(var p:banks)put(p,stone(p));
        for(var p:wet.keySet()){
            for(int h=top(p);h>p.getY();h--)put(p.atY(h),Blocks.AIR);
            put(p.below(),bowl.contains(p)?Blocks.GRAVEL:Blocks.ANDESITE);
        }
        for(var p:hood)put(p,stone(p));
        for(var p:bowl)put(p,Blocks.WATER);
        for(int j=0;j<r.width;j++){
            int level=0;
            for(int i=0;i<=n;i++){
                var p=r.head.relative(r.dir,i).relative(side,j).atY(i==n?waterline:y[i]);
                int from=wet.get(p);
                for(int h=from;h>=p.getY();h--){
                    var q=p.atY(h);
                    if(bowl.contains(q))continue;
                    int l=h<from?8:level;
                    w.setBlock(q,Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,l),2);
                    w.scheduleTick(q,l==0?Fluids.WATER:Fluids.FLOWING_WATER,5);
                }
                level=from>p.getY()?1:level+1;
            }
        }
        if(Boolean.getBoolean("bushify.qa.terrain"))
            System.out.println("CASCADE head="+r.head.atY(y[0])+" pool="+end+" dir="+r.dir+" width="+r.width+" falls="+falls+" profile="+Arrays.toString(y));
        return true;
    }

    // A tarn requires rising ground on opposing sides and a sealed, irregular bowl.
    private boolean hollow(){
        for(int u=6;u<=9;u++)for(int v=6;v<=9;v++){
            var c=new BlockPos(x+u,height[v*16+u],z+v);
            int y=c.getY();
            if(y<w.getSeaLevel()+6)continue;
            int rise=0;
            for(var d:DIR)if(top(c.relative(d,5))>=y+1)rise++;
            if(rise<3)continue;
            var depths=new LinkedHashMap<BlockPos,Integer>();
            boolean valid=true;
            outer:for(int i=-5;i<=5;i++)for(int j=-5;j<=5;j++){
                double a=(seed&1)==0?i:j,b=(seed&1)==0?j:i;
                double t=a*a/20+b*b/12+.15*Math.sin(a+b*.6+(seed&15));
                if(t>1)continue;
                int depth=t<.18?3:t<.55?2:1;
                var p=c.offset(i,0,j);
                int h=top(p);
                if(h<y || h>y+3 || !w.isEmptyBlock(p.atY(h+1))){valid=false;break outer;}
                for(int k=h;k>=y-depth-1;k--){
                    var q=p.atY(k);
                    if(!rock(q)){valid=false;break outer;}
                    if(k<=y && k>y-depth)for(var d:DIR)if(!rock(q.relative(d))){valid=false;break outer;}
                }
                depths.put(p,depth);
            }
            if(!valid)continue;
            depths.forEach((p,depth)->{
                for(int h=top(p);h>y;h--)put(p.atY(h),Blocks.AIR);
                put(p.below(depth),depth==3?Blocks.CLAY:Blocks.GRAVEL);
                for(int k=0;k<depth;k++)put(p.below(k),Blocks.WATER);
            });
            if(Boolean.getBoolean("bushify.qa.terrain"))System.out.println("TARN center="+c+" area="+depths.size());
            return true;
        }
        return false;
    }
    private boolean outcrop(){
        int slope=0;
        BlockPos crest=null;
        Direction face=null;
        for(int i=4;i<=11;i++)for(int j=4;j<=11;j++){
            var p=new BlockPos(x+i,height[16*j+i],z+j);
            for(var d:DIR){
                int drop=p.getY()-top(p.relative(d,3));
                if(drop>slope && rock(p)){slope=drop;crest=p;face=d;}
            }
        }
        if(slope<3)return false;
        int count=0;
        for(int i=-4;i<=4;i++)for(int j=-2;j<=3;j++){
            var p=crest.relative(face.getClockWise(),i).relative(face,j);
            double distance=i*i/20.+j*j/10.+.17*Math.sin(i+seed%9);
            if(distance>1)continue;
            int h=top(p);
            if(h<w.getSeaLevel()+2 || Math.abs(h-crest.getY())>slope+2)continue;
            p=p.atY(h);
            if(!rock(p) || !rock(p.below()) || !w.isEmptyBlock(p.above()))continue;
            int cap=(int)((1-distance)*2.5);
            for(int k=-Math.min(5,slope);k<=cap;k++){
                var q=p.above(k);
                if(k<=0 && !rock(q) || k>0 && !w.isEmptyBlock(q))continue;
                put(q,stone(q));count++;
            }
        }
        if(count>0 && Boolean.getBoolean("bushify.qa.terrain"))System.out.println("CRAG crest="+crest+" blocks="+count);
        return count>0;
    }
}
