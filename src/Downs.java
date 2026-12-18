package bushify;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;

/** A grassland district. Parcel centres are jittered in world space, independently of chunks. */
public final class Downs {
    private static final TagKey<Biome> BIOMES=Habitat.tag("english_downs");
    private static final Set<String> SOFT=Set.of("regions_unexplored:grass_sprouts","wilderflowers:clovers");
    private final WorldGenLevel w;
    private final long seed;
    private final int x0,z0;
    private final BlockPos[] sites=new BlockPos[256];
    private final boolean[] district=new boolean[256];
    private final boolean[] road=new boolean[256];
    private final int scale;
    private final boolean turned;
    private record Plot(double u,double v,long key){}
    private final ArrayList<Plot> plots=new ArrayList<>(25);
    private record Parcel(long key,double margin,double gate,boolean wall){}
    private int index(int x,int z){return x-x0+16*(z-z0);}
    boolean includes(int x,int z){return district[index(x,z)];}

    public static boolean eligible(Holder<Biome> b,int y,int sea){
        return b.is(BIOMES) && y>=sea && y<=sea+65;
    }
    public static boolean district(long seed,int x,int z){
        int coverage=Countryside.ENGLISH.get();
        if(coverage==0 || Countryside.CHANCE.get()==0 || Countryside.FREQUENCY.get()==0) return false;
        return coverage==100 || Connector.noise(seed^0x175c45a9L,x,z,243)*.79
            +Connector.noise(seed^0x6753c4L,x,z,83)*.21> .5+(50-coverage)*.006;
    }
    static Downs create(WorldGenLevel w,int x,int z){
        if(!district(w.getSeed(),x,z) && !district(w.getSeed(),x+15,z) &&
           !district(w.getSeed(),x,z+15) && !district(w.getSeed(),x+15,z+15)
           && !district(w.getSeed(),x+8,z+8)) return null;
        var downs=new Downs(w,x,z);
        return downs.prepare()?downs:null;
    }
    private Downs(WorldGenLevel w,int x,int z){
        this.w=w; x0=x;z0=z; seed=w.getSeed();
        scale=Countryside.SIZE.get()+24;
        turned=(FieldPlan.mix(seed^0x645336afL)&1)==0;
    }
    private boolean prepare(){
        boolean any=false;
        for(int i=0;i<256;i++){
            int x=x0+i%16,z=z0+i/16;
            if(!district(seed,x,z)) continue;
            int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            var p=new BlockPos(x,y,z);
            if(!eligible(w.getBiome(p),y-1,w.getSeaLevel()))continue;
            district[i]=true;any=true;
            if(!w.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) continue;
            var state=w.getBlockState(p);
            if(!w.isEmptyBlock(p.above()) && !(state.is(Blocks.TALL_GRASS) && w.getBlockState(p.above()).is(Blocks.TALL_GRASS)))continue;
            if(!state.isAir() && !state.is(Blocks.SHORT_GRASS) && !state.is(Blocks.TALL_GRASS)
                && !SOFT.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString())) continue;
            if(Woodland.bank(w,p))continue;
            sites[i]=p;
        }
        if(!any)return false;
        if(Countryside.ROADS.get() && w.getLevel().getServer().getWorldData().worldGenOptions().generateStructures()){
            for(var link:VillageRoads.links(w,x0+8,z0+8)){
                for(int i=0;i<256;i++){
                    int x=x0+i%16,z=z0+i/16;
                    int u=link.sideways()?z:x,v=link.sideways()?x:z;
                    if(v>=link.start() && v<=link.end() && Math.abs(u-link.middle(v))<=4)road[i]=true;
                }
            }
        }
        int a=Math.floorDiv(x0+8,scale),b=Math.floorDiv(z0+8,scale);
        for(int i=a-2;i<=a+2;i++) for(int j=b-2;j<=b+2;j++){
            long key=FieldPlan.mix(seed^0x7d16cb83L^i*73428767L^j*912931L);
            plots.add(new Plot((i+.18+.64*((key>>>12)&255)/255.)*scale,
                (j+.18+.64*((key>>>20)&255)/255.)*scale,key));
        }
        return true;
    }
    private Parcel parcel(int x,int z){
        double u=x+14*(Connector.noise(seed^0x32571,x,z,47)-.5);
        double v=z+16*(Connector.noise(seed^0x85341,x,z,60)-.5);
        Plot a=null,b=null;
        double first=Double.MAX_VALUE,second=Double.MAX_VALUE;
        for(var p:plots){
            double dx=u-p.u,dz=v-p.v,d=dx*dx+dz*dz;
            if(d<first){second=first;b=a;first=d;a=p;}
            else if(d<second){second=d;b=p;}
        }
        double dx=b.u-a.u,dz=b.v-a.v,len=Math.hypot(dx,dz);
        long joint=FieldPlan.mix(a.key^b.key);
        // Distance to the bisector and an opening shared by both owners.
        double along=((u-a.u)*dz-(v-a.v)*dx)/len;
        if(a.key>b.key)along=-along;
        double gate=Math.abs(along-((joint>>>12)%13-6));
        return new Parcel(a.key,(second-first)/(2*len),gate,(joint&3)==0);
    }
    private int lane(int x,int z){
        if(!Countryside.LANES.get())return 100;
        int u=turned?z:x,v=turned?x:z;
        long key=FieldPlan.mix(seed^0x645336afL);
        int strip=Math.floorDiv(u,144);
        long h=FieldPlan.mix(key+strip*73428767L);
        var lane=new CountryLane.Route(h,strip*144+48+(int)((h>>>10)%48),(h&255)*.02454);
        return u-lane.mid(v);
    }

    boolean details(){
        if(Countryside.FARMSITES.get() && w.getLevel().dimension()==net.minecraft.world.level.Level.OVERWORLD
            && w.getLevel().getServer().getWorldData().worldGenOptions().generateStructures()){
            long key=FieldPlan.mix(seed^x0*0x7af013L^z0*0x19601L^0x73c11L);
            int off=lane(x0+8,z0+8);
            Direction front=turned?Direction.NORTH:Direction.WEST;
            if(off<0)front=front.getOpposite();
            if(Math.abs(off)>48)front=Direction.from2DDataValue((int)(key>>>30)&3);
            int kind=Math.floorMod(key,32);
            boolean pasture=Math.floorMod(parcel(x0+8,z0+8).key,10)>=3;
            // Keep livestock and ruins out of the grain rows.
            if(kind==9 && !pasture)kind=10;
            if(kind==3 || kind==4){
                if(!pasture)kind=10;
                else if(kind==3 && (key&64)!=0)kind=5;
            }
            if(kind<10 && new Farmstead(w,x0,z0,key,front,road,district,sites,this::lane).build(kind))return true;
            if(Countryside.TUNNELS.get() && Math.abs(off)<=3 && (key&1)==0 && avenue())return true;
        }
        return oak();
    }
    private boolean avenue(){
        int v=turned?x0+8:z0+8;
        int mid=(turned?z0+8:x0+8)-lane(x0+8,z0+8);
        var trunks=new ArrayList<BlockPos>();
        for(int a:new int[]{-3,3}){
            int x=turned?v:mid+a,z=turned?mid+a:v;
            if(x<x0+3 || x>x0+12 || z<z0+3 || z>z0+12)return false;
            var p=sites[index(x,z)];
            if(p==null || road[index(x,z)])return false;
            for(int i=-3;i<=3;i++)for(int j=-3;j<=3;j++)
                if(!district[index(x+i,z+j)])return false;
            if(!trunks.isEmpty() && Math.abs(trunks.getFirst().getY()-p.getY())>1)return false;
            for(int y=1;y<=8;y++)if(!w.isEmptyBlock(p.above(y)))return false;
            trunks.add(p);
        }
        for(var p:trunks){
            sites[index(p.getX(),p.getZ())]=null;
            for(int h=0;h<=5;h++)w.setBlock(p.above(h),Blocks.OAK_LOG.defaultBlockState(),2);
            for(int i=-3;i<=3;i++)for(int j=-3;j<=3;j++)for(int h=4;h<=7;h++){
                int dist=Math.abs(i)+Math.abs(j)+Math.max(0,h-5);
                if(i*i+j*j+(h-5)*(h-5)*2>11 || dist>6)continue;
                var q=p.offset(i,h,j);
                if(w.isEmptyBlock(q)) w.setBlock(q,Blocks.OAK_LEAVES.defaultBlockState()
                    .setValue(LeavesBlock.DISTANCE,Math.max(1,dist)),2);
            }
        }
        return true;
    }
    private boolean oak(){
        long k=FieldPlan.mix(seed^x0*0x7af013L^z0*0x19601L);
        if(Math.floorMod(k,11)!=0) return false;
        var p=sites[136];
        if(p==null || road[136] || Math.abs(lane(x0+8,z0+8))<6) return false;
        var plot=parcel(x0+8,z0+8);
        if(plot.margin<6 || Math.floorMod(plot.key,10)<3) return false;
        for(int i=0;i<256;i++)if(road[i] && (i%16-8)*(i%16-8)+(i/16-8)*(i/16-8)<36)return false;
        return LeaningTree.grow(w,RandomSource.create(k),p,Direction.from2DDataValue((int)(k&3)),
            new LocalTree(Blocks.OAK_LOG,Blocks.OAK_LEAVES,false),true);
    }
    private boolean hedge(BlockPos p,boolean wall,int roll){
        int x=p.getX(),z=p.getZ();
        if(wall && Countryside.WALLS.get()){
            var stone=roll<28?Blocks.MOSSY_COBBLESTONE:roll<90?Blocks.COBBLESTONE:Blocks.COBBLESTONE_SLAB;
            return w.setBlock(p,stone.defaultBlockState(),2);
        }
        double growth=Connector.noise(seed^0x4fe21,x,z,8);
        Block leaves=growth>.66?Blocks.AZALEA_LEAVES:Blocks.OAK_LEAVES;
        boolean changed=w.setBlock(p,leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true),2);
        if(growth>.52 && roll>12 && w.isEmptyBlock(p.above()) && w.isEmptyBlock(p.above(2))){
            if(roll<24)leaves=Blocks.FLOWERING_AZALEA_LEAVES;
            changed|=w.setBlock(p.above(),leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true),2);
        }
        return changed;
    }
    boolean place(int x,int z,FlowerPatches flowers){
        int i=index(x,z);
        var p=sites[i];
        if(p==null || road[i] || w.getBlockState(p).is(Blocks.OAK_LOG))return false;
        int off=lane(x,z),dist=Math.abs(off);
        var plot=parcel(x,z);
        int kind=Math.floorMod(plot.key,10);
        int roll=Math.floorMod(FieldPlan.mix(seed+x*73428767L+z*912931L),100);
        int v=turned?x:z;
        if(w.getBlockState(p).is(Blocks.TALL_GRASS) && (dist<=1 || dist==3 || plot.margin<3.2 || kind<3)){
            w.setBlock(p.above(),Blocks.AIR.defaultBlockState(),2);
            w.setBlock(p,Blocks.AIR.defaultBlockState(),2);
        }
        if(w.getBlockState(p).is(Blocks.TALL_GRASS))return false;
        if(dist<=1){
            if(off==0 && roll<72) return false;
            if(!w.isEmptyBlock(p)) w.setBlock(p,Blocks.AIR.defaultBlockState(),2);
            return w.setBlock(p.below(),(roll<16?Blocks.COARSE_DIRT:Blocks.DIRT_PATH).defaultBlockState(),2);
        }
        if(dist==3){
            if(Math.floorMod(v+(off<0?14:0),39)<5 || plot.margin<3)return false;
            return hedge(p,false,roll);
        }
        if(dist<5)return false;
        if(plot.margin<.93){
            if(plot.gate<2.4)return false;
            return hedge(p,plot.wall,roll);
        }
        if(plot.margin<3.2){
            if(plot.gate<3 || roll>=23)return false;
            Block shrub=roll<5?Bushify.BLOOM.get():roll<13?Bushify.HAZEL.get():Bushify.LOW.get();
            return w.setBlock(p,shrub.defaultBlockState(),2);
        }
        Block plant=null;
        int density=Countryside.DENSITY.get();
        if(kind<3){
            int row=(plot.key&16)==0?x:z;
            int furrow=Math.floorMod(row+(int)(plot.key>>>40),19);
            if(roll>=density || furrow==0 || furrow==3)return false;
            plant=roll<2?Blocks.POPPY:kind==2?Bushify.RAPESEED.get():Bushify.WHEAT.get();
        }else if(kind<6){
            plant=flowers.choose(x,z,FieldPlan.PASTURE,Countryside.MEADOW_DENSITY.get(),roll);
            if(plant==null && roll<43)plant=Blocks.SHORT_GRASS;
        }else if(roll<13 && Connector.noise(plot.key,x,z,10)>.55){
            plant=roll<8?Bushify.CLOVER.get():Bushify.BUTTERCUP.get();
        }
        if(plant==null || !plant.defaultBlockState().canSurvive(w,p))return false;
        return w.setBlock(p,plant.defaultBlockState(),2);
    }
}
