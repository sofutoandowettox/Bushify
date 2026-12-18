package bushify;

import java.util.function.IntBinaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.EventHooks;

/** Small rural features, wholly contained within the current generation chunk. */
final class Farmstead {
    private final WorldGenLevel w;
    private final int x0,z0;
    private final long key;
    private final Direction front,right;
    private final boolean[] road,district;
    private final BlockPos[] sites;
    private final IntBinaryOperator lane;
    private BlockPos origin;

    Farmstead(WorldGenLevel w,int x,int z,long key,Direction front,boolean[] road,boolean[] district,
              BlockPos[] sites,IntBinaryOperator lane){
        this.w=w; x0=x; z0=z; this.key=key; this.front=front; right=front.getClockWise();
        this.road=road; this.district=district; this.sites=sites; this.lane=lane;
    }
    private BlockPos at(int u,int h,int v){
        return origin.relative(right,u).relative(front,v).above(h);
    }
    private int index(BlockPos p){return p.getX()-x0+16*(p.getZ()-z0);}
    private int ground(BlockPos p){
        return w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.getX(),p.getZ())-1;
    }
    private void put(int u,int h,int v,Block block){w.setBlock(at(u,h,v),block.defaultBlockState(),2);}
    private void state(int u,int h,int v,BlockState s){w.setBlock(at(u,h,v),s,2);}
    private int roll(int u,int v){return Math.floorMod(FieldPlan.mix(key+u*73428767L+v*912931L),100);}
    private boolean clear(BlockState b){
        return b.isAir() || b.is(Blocks.SHORT_GRASS) || b.is(Blocks.TALL_GRASS) || b.is(Blocks.FERN)
            || b.is(BlockTags.SMALL_FLOWERS) || sitesCover(b);
    }
    private boolean sitesCover(BlockState b){
        String id=BuiltInRegistries.BLOCK.getKey(b.getBlock()).toString();
        return id.equals("regions_unexplored:grass_sprouts") || id.equals("wilderflowers:clovers");
    }
    // Preflight the full bounding box, including eaves, support and entrance.
    private boolean fit(int a,int b,int height,int slope){
        for(int[] shift:new int[][]{{0,0},{-1,-1},{1,1},{1,-1},{-1,1}}){
            origin=new BlockPos(x0+8+shift[0],0,z0+8+shift[1]);
            int low=Integer.MAX_VALUE,high=Integer.MIN_VALUE;
            boolean ok=true;
            outer:for(int u=-a;u<=a;u++)for(int v=-b;v<=b;v++){
                var p=at(u,0,v);
                int i=index(p);
                if(!district[i] || road[i] || Math.abs(lane.applyAsInt(p.getX(),p.getZ()))<=3){ok=false;break outer;}
                int y=ground(p);
                low=Math.min(low,y);high=Math.max(high,y);
                p=p.atY(y);
                if(high-low>slope || !w.getBlockState(p).is(Blocks.GRASS_BLOCK)
                    || !Woodland.soil(w.getBlockState(p.below())) || !clear(w.getBlockState(p.above()))
                    || !w.getFluidState(p.above()).isEmpty()){ok=false;break outer;}
                for(int h=2;h<=height+slope;h++){
                    var s=w.getBlockState(p.above(h));
                    if(!s.isAir() && !(h==2 && s.is(Blocks.TALL_GRASS))){ok=false;break outer;}
                }
            }
            if(!ok) continue;
            origin=origin.atY(high);
            for(int u=-a;u<=a;u++)for(int v=-b;v<=b;v++){
                var p=at(u,0,v);
                sites[index(p)]=null;
            }
            return true;
        }
        return false;
    }
    private void clearTop(BlockPos p){
        if(w.getBlockState(p.above()).is(Blocks.TALL_GRASS))w.setBlock(p.above(2),Blocks.AIR.defaultBlockState(),2);
        if(!w.isEmptyBlock(p.above()))w.setBlock(p.above(),Blocks.AIR.defaultBlockState(),2);
    }
    private void support(int u,int v,Block surface){
        var p=at(u,0,v);
        int y=ground(p);
        clearTop(p.atY(y));
        for(;y<p.getY();y++)w.setBlock(p.atY(y),Blocks.COBBLESTONE.defaultBlockState(),2);
        put(u,0,v,surface);
    }
    boolean build(int kind){
        String name;
        if(kind<3){
            if(!fit(5,5,10,2))return false;
            boolean barn=kind==2;
            house(barn);name=barn?"barn":"cottage";
        }else if(kind<5){
            if(!fit(4,4,4,1))return false;
            pen();name="pasture";
        }else if(kind<7){
            if(!fit(5,5,7,3))return false;
            orchard();name="orchard";
        }else if(kind<9){
            if(!fit(4,4,3,1))return false;
            pond();name="pond";
        }else{
            if(!fit(4,3,4,2))return false;
            ruin();name="ruin";
        }
        if(Boolean.getBoolean("bushify.qa.downs"))System.out.println("FARM_SITE "+name+" "+origin+" facing="+front);
        return true;
    }

    private void house(boolean barn){
        for(int u=-4;u<=4;u++)for(int v=-3;v<=3;v++){
            boolean end=Math.abs(u)==4,edge=end||Math.abs(v)==3;
            support(u,v,edge?Blocks.STONE_BRICKS:barn?Blocks.PACKED_MUD:Blocks.OAK_PLANKS);
            if(!edge)continue;
            for(int h=1;h<=4;h++){
                if(v==3 && Math.abs(u)<=(barn?1:0) && h<=(barn?3:2))continue;
                boolean post=end && Math.abs(v)==3 || barn && !end && Math.abs(u)==2;
                Block material=post?Blocks.STRIPPED_DARK_OAK_LOG:
                    h==4?Blocks.DARK_OAK_PLANKS:barn?Blocks.SPRUCE_PLANKS:
                    (roll(u+h,v)<26?Blocks.TUFF_BRICKS:Blocks.STONE_BRICKS);
                if(!post && h==2 && (end?v==0:Math.abs(u)==2))material=Blocks.GLASS;
                put(u,h,v,material);
            }
            if(end)for(int h=5;h<=7-Math.abs(v);h++)put(u,h,v,h==6&&v==0?Blocks.GLASS:Blocks.SPRUCE_PLANKS);
        }
        for(int u=-5;u<=5;u++)for(int v=-4;v<=4;v++){
            int h=8-Math.abs(v);
            if(v==0)put(u,h,v,Blocks.DEEPSLATE_TILE_SLAB);
            else state(u,h,v,(barn?Blocks.DARK_OAK_STAIRS:Blocks.DEEPSLATE_TILE_STAIRS).defaultBlockState()
                    .setValue(StairBlock.FACING,v<0?front:front.getOpposite()));
        }
        for(int u=-3;u<=3;u++)put(u,7,0,Blocks.DARK_OAK_PLANKS);
        put(0,1,-1,Blocks.LANTERN);
        if(barn){
            for(int u:new int[]{-3,2,3})for(int h=1;h<=(u==3?3:1);h++)put(u,h,-2,Blocks.HAY_BLOCK);
            put(-3,1,1,Blocks.COMPOSTER);
        }else{
            var door=Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,front);
            state(0,1,3,door);state(0,2,3,door.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
            state(3,1,-1,Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING,right.getOpposite()));
            for(int h=2;h<=9;h++)put(3,h,-1,Blocks.BRICKS);
            put(3,10,-1,Blocks.BRICK_SLAB);
            put(-3,1,-2,Blocks.CRAFTING_TABLE);
            put(-2,1,-2,Blocks.BOOKSHELF);
            put(-2,1,1,Blocks.OAK_PLANKS);
            state(-2,1,2,Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,front));
            put(2,1,2,Blocks.BARREL);
        }
        for(int v=4;v<=5;v++)for(int u=-1;u<=1;u++)
            support(u,v,v==4?Blocks.COBBLESTONE:Blocks.COARSE_DIRT);
        entrance(6);
    }

    private void entrance(int first){
        for(int v=first;v<=9;v++){
            var p=at(0,0,v);
            if((p.getX()>>4)!=(x0>>4) || (p.getZ()>>4)!=(z0>>4))break;
            int idx=index(p);
            if(sites[idx]==null || road[idx])break;
            p=sites[idx].below();
            clearTop(p);
            w.setBlock(p,Blocks.DIRT_PATH.defaultBlockState(),2);
            sites[idx]=null;
        }
    }

    private void animal(EntityType<?> type,BlockPos p){
        if(!Countryside.STOCK.get() || !w.getLevel().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING))return;
        if(!(type.create(w.getLevel()) instanceof Mob mob))return;
        mob.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,roll(p.getX(),p.getZ())*3.6f,0);
        EventHooks.finalizeMobSpawn(mob,w,w.getCurrentDifficultyAt(p),MobSpawnType.CHUNK_GENERATION,null);
        w.addFreshEntity(mob);
    }
    private void pen(){
        for(int u=-3;u<=3;u++)for(int v=-3;v<=3;v++){
            support(u,v,Blocks.GRASS_BLOCK);
            if(Math.abs(u)<3 && Math.abs(v)<3)continue;
            if(u==0 && v==3)state(u,1,v,Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING,front));
            else{
                var s=Blocks.OAK_FENCE.defaultBlockState();
                for(var d:Direction.Plane.HORIZONTAL){
                    var q=at(u,1,v).relative(d);
                    int r=Math.max(Math.abs(q.getX()-origin.getX()),Math.abs(q.getZ()-origin.getZ()));
                    if(r==3)s=s.setValue(switch(d){case NORTH->FenceBlock.NORTH;case SOUTH->FenceBlock.SOUTH;case EAST->FenceBlock.EAST;default->FenceBlock.WEST;},true);
                }
                state(u,1,v,s);
            }
        }
        support(0,4,Blocks.COARSE_DIRT);
        entrance(5);
        var breed=(key&128)==0?EntityType.SHEEP:EntityType.COW;
        animal(breed,at(-1,1,-1));animal(breed,at(1,1,1));
    }
    private void orchard(){
        var logs=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("bountifulfares:apple_log"));
        var foliage=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("bountifulfares:apple_leaves"));
        var flowers=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("bountifulfares:flowering_apple_leaves"));
        boolean apples=logs.isPresent() && foliage.isPresent();
        for(int u:new int[]{-3,3})for(int v:new int[]{-3,3}){
            var p=at(u,0,v);
            p=p.atY(ground(p));clearTop(p);
            int h=3+roll(u,v)%2;
            for(int i=1;i<=h;i++)w.setBlock(p.above(i),(apples?logs.get():Blocks.OAK_LOG).defaultBlockState(),2);
            for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++)for(int k=-1;k<=1;k++){
                if(i*i+j*j+2*k*k>5 || i==0 && j==0 && k<=0)continue;
                var q=p.offset(i,h+k,j);
                Block leaf=apples?(roll(i+u,j+v)<23?flowers.orElse(foliage.get()):foliage.get()):Blocks.OAK_LEAVES;
                var s=leaf.defaultBlockState();
                if(s.hasProperty(LeavesBlock.DISTANCE))s=s.setValue(LeavesBlock.DISTANCE,Math.abs(i)+Math.abs(j)+Math.max(k,0));
                if(w.isEmptyBlock(q))w.setBlock(q,s,2);
            }
        }
    }
    private void pond(){
        int y=origin.getY()-1;
        for(int u=-3;u<=3;u++)for(int v=-3;v<=3;v++){
            if(u*u+2*v*v>8+roll(u,v)%4)continue;
            var p=at(u,0,v);clearTop(p.atY(ground(p)));
            if(ground(p)>y)w.setBlock(p,Blocks.AIR.defaultBlockState(),2);
            w.setBlock(p.atY(y-1),Blocks.CLAY.defaultBlockState(),2);
            w.setBlock(p.atY(y),Blocks.WATER.defaultBlockState(),2);
            if(u==-1 && v==1)w.setBlock(p.atY(y+1),Blocks.LILY_PAD.defaultBlockState(),2);
        }
        BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse("naturalist:duck")).ifPresent(type->animal(type,origin));
    }
    private void ruin(){
        for(int u=-3;u<=3;u++)for(int v=-2;v<=2;v++){
            if(Math.abs(u)!=3 && Math.abs(v)!=2 || v==2 && Math.abs(u)<=1)continue;
            var p=at(u,0,v);p=p.atY(ground(p));
            int h=roll(u,v)%3+(u==-3?1:0);
            if(h==0)continue;
            clearTop(p);
            for(int k=1;k<=h;k++)w.setBlock(p.above(k),(roll(k+u,v)<50?Blocks.MOSSY_STONE_BRICKS:
                Blocks.CRACKED_STONE_BRICKS).defaultBlockState(),2);
            if(roll(u,v)<40)w.setBlock(p.above(h+1),Blocks.MOSS_CARPET.defaultBlockState(),2);
        }
    }
}
