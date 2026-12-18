package bushify;

import java.util.*;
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
import net.minecraft.world.level.material.Fluids;

final class Landscape extends Feature<NoneFeatureConfiguration> {
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.biome.Biome> LAND=Habitat.tag("landscapes");
    private final boolean late;
    Landscape(boolean late){super(NoneFeatureConfiguration.CODEC); this.late=late;}

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        var w=ctx.level();
        if(Connector.protectedSite(w,ctx.origin())) return false;
        var r=ctx.random();
        int x=ctx.origin().getX() & ~15,z=ctx.origin().getZ() & ~15;
        if(!late && w.getLevel().dimension()!=net.minecraft.world.level.Level.OVERWORLD) return false;
        if(!late && Countryside.RELIEF.get()==0) return false;
        if(late && !Countryside.LANES.get() && !Countryside.TRAILS.get() && !Countryside.GLADES.get() && !Countryside.MOSAIC.get()) return false;
        var plan=new FieldPlan(w.getSeed(),x,z,Countryside.CHANCE.get(),Countryside.SIZE.get(),Countryside.FREQUENCY.get());

        for(var s:w.getChunk(x>>4,z>>4).getAllReferences().keySet())
            if(s.step()==GenerationStep.Decoration.SURFACE_STRUCTURES) return false;
        var c=ground(w,x+8,z+8);
        if(c==null) return false;
        var b=w.getBiome(c);
        boolean nearFarm=plan.active && b.is(Countryside.FARMS)
                && Math.abs(plan.cx-x-8)<plan.width+24 && Math.abs(plan.cz-z-8)<plan.length+24;
        if(late && Downs.eligible(b,c.getY(),w.getSeaLevel()) && Downs.district(w.getSeed(),x+8,z+8)) return false;
        if(late){
            if(nearFarm || !(b.is(LAND) || b.is(Countryside.FARMS))) return false;
            if(b.is(BiomeTags.IS_RIVER)) return Countryside.MOSAIC.get() && Mosaic.bank(w,r,c);
            boolean woods=b.is(Habitat.WOODS) || b.is(Habitat.JUNGLE);
            boolean route=Countryside.LANES.get() && !woods && CountryLane.place(w,c);
            return route || finish(w,r,c,woods);
        }
        if(!nearFarm && b.is(LAND) && !b.is(BiomeTags.IS_OCEAN) && !b.is(BiomeTags.IS_BEACH)
                && !b.is(BiomeTags.IS_RIVER) && !b.is(Habitat.DRY) && c.getY()>=w.getSeaLevel()+5
                && Cascade.place(w,x,z)) return true;
        if(Connector.EXTERNAL) return false;
        if(b.is(BiomeTags.IS_MOUNTAIN) || b.is(BiomeTags.IS_BEACH)) return false;
        int chance=Countryside.RELIEF.get();
        boolean changed=sculpt(w,x,z,plan,new ReliefPlan(w.getSeed(),x,z,chance));
        if(!nearFarm && Countryside.WATER.get() && b.is(LAND) && !b.is(BiomeTags.IS_RIVER)
                && r.nextInt(100)<chance){
            for(int i=0;i<4;i++){
                var site=ground(w,x+7+(i&1),z+7+(i>>1));
                if(soil(w,site) && pond(w,r,site)) return true;
            }
        }
        return changed;
    }

    private static BlockPos ground(WorldGenLevel w,int x,int z){
        int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
        return y<=w.getMinBuildHeight()+5 || y>=w.getMaxBuildHeight()-9?null:new BlockPos(x,y,z);
    }
    private static boolean soil(WorldGenLevel w,BlockPos p){
        return p!=null && Woodland.soil(w.getBlockState(p)) && w.isEmptyBlock(p.above());
    }
    private static boolean solid(WorldGenLevel w,BlockPos p){
        var s=w.getBlockState(p);
        return Woodland.soil(s) || s.is(Blocks.STONE) || s.is(Blocks.ANDESITE) || s.is(Blocks.GRANITE);
    }
    private static void set(WorldGenLevel w,BlockPos p,Block block){
        w.setBlock(p,block.defaultBlockState(),2);
    }

    private static boolean sculpt(WorldGenLevel w,int x0,int z0,FieldPlan farm,ReliefPlan relief){
        BlockPos[] surface=new BlockPos[256];
        int[] delta=new int[256];
        for(int i=0;i<256;i++){
            int x=x0+(i&15),z=z0+(i>>4);
            int d=relief.delta(x,z);
            if(d==0) continue;
            var p=ground(w,x,z);
            if(!soil(w,p)) continue;
            var biome=w.getBiome(p);
            if(!biome.is(LAND) || biome.is(BiomeTags.IS_RIVER)) continue;
            if(farm.active && biome.is(Countryside.FARMS)){
                int margin=Math.max(Math.abs(x-farm.cx)-farm.width,Math.abs(z-farm.cz)-farm.length);
                d=Integer.signum(d)*Math.min(Math.abs(d),Math.max(0,margin-10));
            }
            if(d<0) d=Math.max(d,w.getMinBuildHeight()+2-p.getY());
            if(d==0 || !solid(w,p.below())) continue;
            int safe=0;
            if(d>0){
                while(safe<d && w.isEmptyBlock(p.above(safe+2))) safe++;
            }else{
                while(safe>d && solid(w,p.above(safe-1)) && solid(w,p.above(safe-2))){
                    boolean wet=false;
                    for(var dir:Direction.Plane.HORIZONTAL){
                        var q=p.above(safe).relative(dir);
                        if((q.getX()>>4)!=(x0>>4) || (q.getZ()>>4)!=(z0>>4)) continue;
                        if(!w.getFluidState(q).isEmpty()){wet=true;break;}
                    }
                    if(wet) break;
                    safe--;
                }
            }
            surface[i]=p;
            delta[i]=safe;
        }
        // Taper around water, protected soil and obstructions, leaving chunk edges unconstrained.
        for(int pass=0;pass<7;pass++){
            boolean modified=false;
            for(int i=0;i<256;i++){
                int d=delta[i];
                if(d==0) continue;
                int limit=Math.abs(d);
                if((i&15)>0) limit=Math.min(limit,1+Math.abs(delta[i-1]));
                if((i&15)<15) limit=Math.min(limit,1+Math.abs(delta[i+1]));
                if(i>=16) limit=Math.min(limit,1+Math.abs(delta[i-16]));
                if(i<240) limit=Math.min(limit,1+Math.abs(delta[i+16]));
                if(limit<Math.abs(d)){
                    delta[i]=Integer.signum(d)*limit;
                    modified=true;
                }
            }
            if(!modified) break;
        }
        boolean changed=false;
        for(int i=0;i<256;i++){
            int d=delta[i];
            if(d==0) continue;
            var p=surface[i];
            var top=w.getBlockState(p);
            for(int h=0;h>d;h--) set(w,p.above(h),Blocks.AIR);
            for(int h=0;h<d;h++) set(w,p.above(h),Blocks.DIRT);
            if(d<=-4) set(w,p.above(d),Blocks.ANDESITE);
            else w.setBlock(p.above(d),top,2);
            changed=true;
        }
        return changed;
    }

    // A continuous solid rim and floor are required before the first water block is written.
    private static boolean pond(WorldGenLevel w,RandomSource r,BlockPos c){
        double phase=r.nextDouble()*6.28;
        var pool=new LinkedHashMap<BlockPos,Integer>();
        for(int i=-5;i<=5;i++) for(int j=-4;j<=4;j++){
            double d=i*i/18.0+j*j/11.0+.14*Math.sin(i+phase)*Math.cos(.7*j);
            if(d>1) continue;
            var p=c.offset(i,0,j);
            int depth=d<.33?2:1;
            var surface=ground(w,p.getX(),p.getZ());
            if(!soil(w,surface) || surface.getY()<c.getY() || surface.getY()>c.getY()+1) return false;
            for(int h=0;h<=depth;h++){
                var q=p.below(h);
                if(!solid(w,q)) return false;
                for(var side:Direction.Plane.HORIZONTAL) if(!solid(w,q.relative(side))) return false;
            }
            if(!solid(w,p.below(depth+1))) return false;
            pool.put(p,depth);
        }
        for(var e:pool.entrySet()){
            var p=e.getKey();
            if(!w.isEmptyBlock(p.above())) set(w,p.above(),Blocks.AIR);
            for(int h=0;h<e.getValue();h++) set(w,p.below(h),Blocks.WATER);
            set(w,p.below(e.getValue()),r.nextInt(4)==0?Blocks.CLAY:Blocks.GRAVEL);
        }
        if(r.nextBoolean()) for(var dir:Direction.Plane.HORIZONTAL){
            var outlet=c;
            while(pool.containsKey(outlet.relative(dir))) outlet=outlet.relative(dir);
            if(spring(w,r,outlet,dir)) break;
        }
        return true;
    }

    private static boolean spring(WorldGenLevel w,RandomSource r,BlockPos outlet,Direction back){
        // Recess the source into a sloping rock bank. Only the pool-facing side is open.
        var lip=outlet.relative(back);
        if(!w.isEmptyBlock(lip.above(3))) return false;
        var side=back.getClockWise();
        var rocks=new LinkedHashSet<BlockPos>();
        for(int i=-1;i<=1;i++) for(int j=0;j<=1;j++){
            var base=lip.relative(side,i).relative(back,j);
            if(!solid(w,base) || !solid(w,base.below())) return false;
            for(int h=1;h<=3;h++){
                var q=base.above(h);
                if(!w.isEmptyBlock(q) && (!solid(w,q) || h==3)) return false;
                if(i==0 && j==0 && h==2) continue;
                if(h<=2 || (j==1 && r.nextBoolean())) rocks.add(q);
            }
        }
        if(!w.isEmptyBlock(outlet.above()) || !w.isEmptyBlock(outlet.above(2))) return false;
        for(var p:rocks) set(w,p,r.nextInt(3)==0?Blocks.MOSSY_COBBLESTONE:Blocks.ANDESITE);
        var source=lip.above(2);
        set(w,source,Blocks.WATER);
        w.scheduleTick(source,Fluids.WATER,1);
        return true;
    }

    private static boolean outcrop(WorldGenLevel w,RandomSource r,BlockPos c,boolean forest){
        var climate=Connector.sample(w,c);
        boolean rocky=Ecosystem.at(w.getBiome(c))==Ecosystem.ALPINE || climate.rugged()>.34 || climate.inland()<-.13 || c.getY()>w.getSeaLevel()+44;
        if(!rocky && !forest) return false;
        int x=c.getX()+r.nextInt(7)-3,z=c.getZ()+r.nextInt(7)-3;
        var center=ground(w,x,z);
        if(center==null) return false;
        boolean changed=false;
        for(int dx=-2;dx<=2;dx++) for(int dz=-2;dz<=2;dz++){
            int d=dx*dx+dz*dz;
            if(d>5 || r.nextInt(8)<d) continue;
            var p=ground(w,x+dx,z+dz);
            if(p==null || Math.abs(center.getY()-p.getY())>1 || !solid(w,p) || !solid(w,p.below())
                    || !w.isEmptyBlock(p.above()) || !w.isEmptyBlock(p.above(2)) || Woodland.bank(w,p.above())) continue;
            if(rocky && d<=2){
                Block stone=w.getBlockState(p).is(Blocks.GRANITE)?Blocks.GRANITE:Blocks.ANDESITE;
                set(w,p.above(),stone);
                if(d==0) set(w,p.above(2),stone);
                changed=true;
            }else if(forest && Woodland.soil(w.getBlockState(p)) && climate.cover()>.42){
                set(w,p,climate.cold()?Blocks.PODZOL:Blocks.COARSE_DIRT);
                if(climate.moisture()>.52 && r.nextBoolean()) set(w,p.above(),Blocks.MOSS_CARPET);
                changed=true;
            }
        }
        return changed;
    }

    // Follow steep exposed slopes with discontinuous runs of bedrock and loose stone.
    // Read all elevations before writing, and never reach outside the decorated chunk.
    private static boolean talus(WorldGenLevel w,BlockPos c){
        int x=c.getX()&~15,z=c.getZ()&~15;
        long seed=w.getSeed()^0x7d16b35aL;
        if(Connector.noise(seed,x+8,z+8,46)<.28) return false;
        int[] h=new int[256];
        for(int i=0;i<256;i++)
            h[i]=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x+(i&15),z+(i>>4))-1;
        boolean changed=false;
        for(int i=0;i<256;i++){
            int u=i&15,v=i>>4,y=h[i];
            if(y<w.getSeaLevel()+5 || y+2>=w.getMaxBuildHeight()) continue;
            int rise=0;
            for(int j:new int[]{i-Math.min(4,u),i+Math.min(4,15-u),
                i-16*Math.min(4,v),i+16*Math.min(4,15-v)}){
                if(h[j]>=y+3 && h[j]<=y+12 && solid(w,new BlockPos(x+(j&15),h[j],z+(j>>4))))
                    rise=Math.max(rise,h[j]-y);
            }
            if(rise<3) continue;
            var p=new BlockPos(x+u,y,z+v);
            if(!solid(w,p) || !solid(w,p.below()) || !w.isEmptyBlock(p.above())
                || w.getHeight(Heightmap.Types.MOTION_BLOCKING,x+u,z+v)>y+1) continue;
            double patch=Connector.noise(seed,x+u,z+v,46)*.62+Connector.noise(~seed,x+u,z+v,9)*.38;
            if(patch<(rise>=5?.46:.59)) continue;
            int roll=Math.floorMod(FieldPlan.mix(seed^(x+u)*73428767L^(z+v)*912931L),100);
            if(roll>=82) continue;
            Block rock=rise>=5?(roll<52?Blocks.STONE:Blocks.ANDESITE)
                :(roll<30?Blocks.GRAVEL:roll<67?Blocks.ANDESITE:Blocks.COBBLESTONE);
            changed|=w.setBlock(p,rock.defaultBlockState(),2);
        }
        return changed;
    }

    private static boolean finish(WorldGenLevel w,RandomSource r,BlockPos c,boolean forest){
        boolean changed=false;
        if(Countryside.MOSAIC.get()){
            changed=Mosaic.place(w,r,c,forest);
            if(Connector.LIVING && Countryside.GLADES.get()) changed|=talus(w,c);
        }
        if(Countryside.TRAILS.get() && forest) changed|=trail(w,c);
        if(!Countryside.GLADES.get()) return changed;
        if(r.nextDouble()<.2*Ecosystem.at(w.getBiome(c)).rock) changed|=outcrop(w,r,c,forest);
        if(r.nextInt(4)!=0) return changed;
        int radius=3+r.nextInt(4);
        int low=Integer.MAX_VALUE,high=Integer.MIN_VALUE,open=0;
        var patch=new ArrayList<BlockPos>();
        double phase=r.nextDouble()*6.28;
        for(int i=-radius;i<=radius;i++) for(int j=-radius;j<=radius;j++){
            if(i*i+j*j>radius*radius*(.89+.14*Math.sin(i+phase)+.1*Math.cos(j))) continue;
            var p=ground(w,c.getX()+i,c.getZ()+j);
            if(p==null || !Woodland.soil(w.getBlockState(p))) continue;
            var cover=w.getBlockState(p.above());
            if(!cover.isAir() && !cover.is(Blocks.SHORT_GRASS)) continue;
            if(w.getHeight(Heightmap.Types.MOTION_BLOCKING,p.getX(),p.getZ())<=p.getY()+2) open++;
            patch.add(p);
            low=Math.min(low,p.getY());
            high=Math.max(high,p.getY());
        }
        if(patch.size()<radius*radius || open<radius*radius/2) return changed;
        boolean glade=high-low<3;
        if(glade && !forest) return changed;
        boolean scree=!glade && high-low>=5 && r.nextBoolean();
        var region=Ecosystem.at(w.getBiome(c));
        Block bloom=switch(r.nextInt(5)){
            case 0 -> Bushify.LUPINE.get();
            case 1 -> Bushify.BUTTERCUP.get();
            case 2 -> Bushify.YARROW.get();
            case 3 -> Bushify.BELL.get();
            default -> Blocks.OXEYE_DAISY;
        };
        for(var p:patch){
            int dx=p.getX()-c.getX(),dz=p.getZ()-c.getZ();
            if(scree){
                if(Connector.WATER && Woodland.bank(w,p.above())) continue;
                if(!w.isEmptyBlock(p.above()) || !solid(w,p.below()) || r.nextInt(100)>=55) continue;
                set(w,p,r.nextInt(3)==0?Blocks.GRAVEL:Blocks.ANDESITE);
                if(r.nextInt(6)==0) set(w,p.above(),Blocks.COBBLESTONE_SLAB);
                changed=true;
            }else{
                boolean inner=dx*dx+dz*dz<radius*radius*.35;
                if(glade && inner){
                    if(w.getBlockState(p.above()).is(Blocks.SHORT_GRASS)){
                        set(w,p.above(),Blocks.AIR);
                        changed=true;
                    }
                    continue;
                }
                if(r.nextInt(100)>=(glade?32:44)) continue;
                Block preferred=switch(region){
                    case TUNDRA -> Bushify.GRASS.get();
                    case JAPANESE -> Bushify.BELL.get();
                    case TROPICAL -> Bushify.BROMELIAD.get();
                    case STEPPE -> Bushify.FEATHER.get();
                    case KARELIAN -> Bushify.GRASS.get();
                    case BIRCH -> Bushify.BELL.get();
                    case MEDITERRANEAN -> Bushify.LUPINE.get();
                    case PASTURE -> Bushify.CLOVER.get();
                    default -> bloom;
                };
                var flower=(region!=Ecosystem.TUNDRA && r.nextInt(5)==0?bloom:preferred).defaultBlockState();
                if(flower.canSurvive(w,p.above())) changed|=w.setBlock(p.above(),flower,2);
            }
        }
        return changed;
    }

    // One winding route per strip. Absolute coordinates keep the centreline continuous.
    private static boolean trail(WorldGenLevel w,BlockPos c){
        long seed=FieldPlan.mix(w.getSeed() ^ 0x645336afL);
        boolean turn=(seed&1)==0;
        int u=turn?c.getZ():c.getX(),v=turn?c.getX():c.getZ();
        int strip=Math.floorDiv(u,144);
        var hash=FieldPlan.mix(seed+strip*73428767L);
        double phase=(hash&255)*.02454;
        int base=strip*144+48+(int)((hash>>>10)%48);
        if(Math.abs(base-u)>40) return false;
        boolean old=(hash&1024)!=0,changed=false;
        for(int j=v-8;j<v+8;j++){
            int mid=base+(int)Math.round(18*Math.sin(.028*j+phase)+5*Math.cos(.09*j-phase));
            for(int i=mid-1;i<=mid+1;i++){
                if(i<u-8 || i>=u+8) continue;
                int roll=Math.floorMod(FieldPlan.mix(hash+912931L*i+73428767L*j),100);
                if(roll>=(old?(i==mid?69:44):(i==mid?98:14))) continue;
                var p=ground(w,turn?j:i,turn?i:j);
                if(p==null || !w.getBlockState(p).is(Blocks.GRASS_BLOCK)) continue;
                var plant=w.getBlockState(p.above());
                if(!plant.isAir() && !plant.is(Blocks.SHORT_GRASS)) continue;
                if(!w.isEmptyBlock(p.above(2))) continue;
                if(!plant.isAir()) set(w,p.above(),Blocks.AIR);
                Block surface=old?(roll<15?Blocks.MOSSY_COBBLESTONE:roll<30?Blocks.COBBLESTONE:Blocks.COARSE_DIRT)
                        :(roll<21?Blocks.COARSE_DIRT:Blocks.DIRT_PATH);
                set(w,p,surface);
                changed=true;
            }
        }
        return changed;
    }
}
