package bushifyqa;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.fml.common.Mod;
import java.util.*;

@Mod("bushifyqa")
public class ConnectorProbe {
    boolean started;
    volatile boolean done;
    int ticks;
    public ConnectorProbe(){
        NeoForge.EVENT_BUS.addListener(this::client);
        NeoForge.EVENT_BUS.addListener(this::server);
    }
    void client(ClientTickEvent.Post e){
        var c=Minecraft.getInstance();
        if (!started && c.screen!=null && c.getOverlay()==null){
            started=true;
            c.options.pauseOnLostFocus=false;
            c.options.renderDistance().set(4);
            c.options.simulationDistance().set(5);
            String n="Bushify"+System.currentTimeMillis();
            c.execute(()->c.createWorldOpenFlows().createFreshLevel(n,
                new LevelSettings(n,GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                new WorldOptions(Long.getLong("bushify.qa.seed",25L),true,false), a -> a.registryOrThrow(Registries.WORLD_PRESET)
                .getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(),c.screen));
        }
        if(done && c.level!=null){
            c.level.disconnect();
            c.disconnect();
        } else if(done && !c.hasSingleplayerServer()) c.stop();
    }
    void server(ServerTickEvent.Post e){
        if(++ticks==210 && spring!=null){
            checkSpring(e.getServer().overworld());
            e.getServer().saveEverything(false,true,true);
            done=true;
            return;
        }
        if(ticks!=30) return;
        var level=e.getServer().overworld();
        var origin=level.getSharedSpawnPos();
        boolean cutting=level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("bushify","cutting/reed")).isPresent();
        var loot=level.getServer().getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath("bushify","loot_table/blocks/field_corn.json")).orElseThrow();
        try(var reader=loot.openAsReader()){
            boolean corn=reader.lines().anyMatch(s->s.contains("corn_delight:corn_seeds"));
            System.out.println("MODULE_RESULT cutting="+cutting+" corn="+corn);
        }catch(java.io.IOException ex){throw new RuntimeException(ex);}
        int plants=0,structures=0,water=0;
        var biomes=new TreeSet<String>();
        for(int i=-3;i<=3;i++) for(int j=-3;j<=3;j++){
            var chunk=level.getChunk((origin.getX()>>4)+i,(origin.getZ()>>4)+j);
            structures+=chunk.getAllStarts().size();
            var pos=chunk.getPos().getMiddleBlockPosition(80);
            biomes.add(level.getBiome(pos).unwrapKey().orElseThrow().location().toString());
            for(int x=-8;x<8;x++) for(int z=-8;z<8;z++){
                int y=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos.getX()+x,pos.getZ()+z);
                var p=pos.offset(x,y-80,z);
                if(!level.getFluidState(p.below()).isEmpty()) water++;
                if(BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).getNamespace().equals("bushify")) plants++;
            }
        }
        System.out.println("CONNECTOR_RESULT chunks=49 origin="+origin+" structures="+structures+" water="+water+" plants="+plants+" biomes="+biomes);
        if(Boolean.getBoolean("bushify.qa.plots")) plots(level,origin);
        if(Boolean.getBoolean("bushify.qa.caves")) caves(level);
        if(Boolean.getBoolean("bushify.qa.lanes")) lanes(level);
        if(Boolean.getBoolean("bushify.qa.roads")) roads(level);
        if(Boolean.getBoolean("bushify.qa.terrain")) terrain(level);
        if(Boolean.getBoolean("bushify.qa.downs")) downs(level);
        if(Boolean.getBoolean("bushify.qa.forest"))forest(level);
        done=spring==null;
    }
    private void forest(net.minecraft.server.level.ServerLevel level){
        var src=level.getChunkSource();
        var biomes=src.getGenerator().getBiomeSource();
        var sampler=src.randomState().sampler();
        int best=-1,ox=0,oz=0;
        for(int x=-4096;x<=4096;x+=192)for(int z=-4096;z<=4096;z+=192){
            int score=0;
            for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++){
                var b=biomes.getNoiseBiome((x>>2)+i*10,20,(z>>2)+j*10,sampler);
                if(b.is(net.minecraft.world.level.biome.Biomes.FOREST)||b.is(net.minecraft.world.level.biome.Biomes.TAIGA)
                    || b.is(net.minecraft.world.level.biome.Biomes.BIRCH_FOREST))score++;
            }
            if(score>best){best=score;ox=x;oz=z;}
        }
        System.out.println("FOREST_SITE x="+ox+" z="+oz+" score="+best);
        int[] area=new int[3],covered=new int[3],trunks=new int[3];
        for(int i=-7;i<7;i++)for(int j=-7;j<7;j++){
            var chunk=level.getChunk((ox>>4)+i,(oz>>4)+j);
            for(int x=ox+i*16;x<ox+i*16+16;x++)for(int z=oz+j*16;z<oz+j*16+16;z++){
                int y=chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,x,z);
                var p=new BlockPos(x,y,z);
                var b=level.getBiome(p);
                if(!b.is(net.minecraft.tags.BiomeTags.IS_FOREST) && !b.is(net.minecraft.tags.BiomeTags.IS_TAIGA))continue;
                double gap=bushify.ForestStand.open(level.getSeed(),x,z);
                int zone=gap>.82?2:gap>.42?1:0;
                area[zone]++;
                boolean canopy=false;
                for(int h=0;h<24;h++){
                    var state=chunk.getBlockState(p.below(h));
                    if(state.is(net.minecraft.tags.BlockTags.LEAVES))canopy=true;
                    if(state.is(net.minecraft.tags.BlockTags.LOGS) && chunk.getBlockState(p.below(h+1)).is(net.minecraft.tags.BlockTags.DIRT)){
                        trunks[zone]++;break;
                    }
                    if(state.is(net.minecraft.tags.BlockTags.DIRT)||state.is(Blocks.STONE))break;
                }
                if(canopy)covered[zone]++;
            }
        }
        System.out.println("FOREST_RESULT area="+Arrays.toString(area)+" covered="+Arrays.toString(covered)+" trunks="+Arrays.toString(trunks));
        level.getServer().saveEverything(false,true,true);
    }
    private void downs(net.minecraft.server.level.ServerLevel level){
        var src=level.getChunkSource();
        var gen=src.getGenerator();
        var state=src.randomState();
        int best=-1,ox=0,oz=0;
        for(int z=-4096;z<=4096;z+=128)for(int x=-4096;x<=4096;x+=128){
            if(!bushify.Downs.district(level.getSeed(),x,z))continue;
            var b=gen.getBiomeSource().getNoiseBiome(x>>2,20,z>>2,state.sampler());
            if(!bushify.Downs.eligible(b,80,level.getSeaLevel()))continue;
            int score=0;
            for(int i=-2;i<=2;i++) for(int j=-2;j<=2;j++){
                int a=x+i*48,c=z+j*48;
                if(!bushify.Downs.district(level.getSeed(),a,c))continue;
                var bio=gen.getBiomeSource().getNoiseBiome(a>>2,20,c>>2,state.sampler());
                if(bushify.Downs.eligible(bio,80,level.getSeaLevel()))score+=bio.is(net.minecraft.world.level.biome.Biomes.PLAINS)?4:3;
            }
            if(score>best){best=score;ox=x;oz=z;}
        }
        System.out.println("DOWNS_SITE x="+ox+" z="+oz+" score="+best);
        int hedges=0,walls=0,wheat=0,rape=0,oak=0,path=0,meadow=0,starts=0;
        for(int cx=(ox>>4)-10;cx<(ox>>4)+10;cx++)for(int cz=(oz>>4)-8;cz<(oz>>4)+14;cz++){
            var chunk=level.getChunk(cx,cz);
            starts+=chunk.getAllStarts().size();
            for(int a=cx*16;a<cx*16+16;a++)for(int c=cz*16;c<cz*16+16;c++){
                int y=chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,a,c);
                var p=new BlockPos(a,y,c);
                if(chunk.getBlockState(p).is(Blocks.DIRT_PATH))path++;
                if(chunk.getBlockState(p).is(Blocks.OAK_LOG))oak++;
                if(chunk.getBlockState(p).is(Blocks.COBBLESTONE)||chunk.getBlockState(p).is(Blocks.MOSSY_COBBLESTONE))walls++;
                var s=chunk.getBlockState(p.above());
                if(s.getBlock() instanceof LeavesBlock && s.getValue(LeavesBlock.PERSISTENT))hedges++;
                String key=BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
                if(key.equals("bushify:field_wheat"))wheat++;
                if(key.equals("bushify:rapeseed"))rape++;
                if(key.startsWith("bushify:") && !key.equals("bushify:field_wheat") && !key.equals("bushify:rapeseed"))meadow++;
            }
        }
        System.out.println("DOWNS_RESULT hedges="+hedges+" walls="+walls+" wheat="+wheat+" rape="+rape+" oak="+oak+" paths="+path+" vegetation="+meadow+" starts="+starts);
        level.getServer().saveEverything(false,true,true);
    }
    private BlockPos spring,pool;
    private net.minecraft.core.Direction downhill;
    private void findSpring(net.minecraft.server.level.ServerLevel level,int cx,int cz){
        var chunk=level.getChunk(cx,cz);
        if(spring!=null)return;
        for(int x=cx*16;x<cx*16+16;x++)for(int z=cz*16;z<cz*16+16;z++){
            int top=chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            for(int y=top;y>=top-4;y--){
                var p=new BlockPos(x,y,z);
                if(!chunk.getBlockState(p).is(Blocks.WATER)||!chunk.getBlockState(p.below()).is(Blocks.ANDESITE)) continue;
                for(var d:net.minecraft.core.Direction.Plane.HORIZONTAL){
                    for(int len:new int[]{11,9,7}){
                    var q=p.relative(d,len);
                    if(q.getX()>>4!=cx || q.getZ()>>4!=cz)continue;
                    for(int drop=4;drop<=40;drop++){
                        var end=q.below(drop);
                        if(chunk.getFluidState(p.relative(d.getClockWise(),-1)).isSource())continue;
                        if(chunk.getBlockState(end).is(Blocks.WATER)&&chunk.getBlockState(end.below()).is(Blocks.GRAVEL)
                            && chunk.getBlockState(p.relative(d)).is(Blocks.WATER)
                            && chunk.getFluidState(p).isSource() && !chunk.getFluidState(p.relative(d)).isSource()){
                            spring=p;pool=end;downhill=d;return;
                            }
                        }
                    }
                }
            }
        }
    }
    private void checkSpring(net.minecraft.server.level.ServerLevel level){
        int columns=0,spill=0;
        int length=Math.abs(spring.getX()-pool.getX())+Math.abs(spring.getZ()-pool.getZ());
        int width=level.getFluidState(spring.relative(downhill.getClockWise())).isSource()?2:1;
        for(int i=0;i<length;i++){
            boolean wet=false;
            for(int y=pool.getY();y<=spring.getY();y++){
                var p=spring.relative(downhill,i).below(spring.getY()-y);
                if(level.getBlockState(p).is(Blocks.WATER))wet=true;
                for(int s:new int[]{-1,width}) if(i<length-1 && level.getBlockState(p.relative(downhill.getClockWise(),s)).is(Blocks.WATER))spill++;
            }
            if(wet) columns++;
        }
        System.out.println("FLOW_RESULT head="+spring+" pool="+pool+" length="+length+" width="+width+" wet="+columns+" spill="+spill+" ticks=180");
    }
    private void terrain(net.minecraft.server.level.ServerLevel level){
        if(!Boolean.getBoolean("bushify.qa.skipGrid")) sampleGrid(level);
        checkValleys(level);
    }
    private void sampleGrid(net.minecraft.server.level.ServerLevel level){
        var src=level.getChunkSource();
        var gen=src.getGenerator();
        var state=src.randomState();
        StringBuilder grid=new StringBuilder("x,z,height\n");
        for(int z=-2896;z<-2384;z+=4) for(int x=-128;x<384;x+=4){
            int h=gen.getBaseHeight(x,z,net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,level,state);
            grid.append(x).append(',').append(z).append(',').append(h).append('\n');
        }
        try{
            java.nio.file.Files.writeString(java.nio.file.Path.of("terrain.csv"),grid);
        }catch(java.io.IOException e){throw new RuntimeException(e);}
        System.out.println("TERRAIN_GRID samples=16384");
    }
    private void checkValleys(net.minecraft.server.level.ServerLevel level){
        var src=level.getChunkSource();
        var gen=src.getGenerator();
        var state=src.randomState();
        int villages=0,starts=0;
        int ox=Integer.getInteger("bushify.qa.terrainX",5),oz=Integer.getInteger("bushify.qa.terrainZ",-178);
        for(int z=oz;z<oz+14;z++) for(int x=ox;x<ox+14;x++){
            var chunk=level.getChunk(x,z);
            findSpring(level,x,z);
            for(var entry:chunk.getAllStarts().entrySet()) if(entry.getValue().isValid()){
                starts++;
                var h=level.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(entry.getKey());
                if(h.is(net.minecraft.tags.StructureTags.VILLAGE)) villages++;
            }
        }
        System.out.println("TERRAIN_RESULT chunks=196 starts="+starts+" villages="+villages);
        if(spring==null){
            int checks=0;
            for(int z=-181;z<-149 && spring==null && checks<60;z++)for(int x=-8;x<24 && spring==null && checks<60;x++){
                long v=level.getSeed()^(x*16)*73428767L^(z*16)*912931L^0x3721abL;
                if(Math.floorMod(bushify.FieldPlan.mix(v),100)>=16)continue;
                int low=999,high=-999;
                for(int i=0;i<4;i++)for(int j=0;j<4;j++){
                    int h=gen.getBaseHeight(x*16+i*4,z*16+j*4,net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,level,state);
                    low=Math.min(low,h);high=Math.max(high,h);
                }
                if(high-low<7 || low<65)continue;
                checks++;
                findSpring(level,x,z);
            }
        }
        if(spring!=null){
            System.out.println("FLOW_START "+spring+" "+pool);
            level.getServer().getPlayerList().getPlayers().getFirst().teleportTo(spring.getX()+.5,spring.getY()+15,spring.getZ()+.5);
        }
    }

    private void roads(net.minecraft.server.level.ServerLevel level){
        var src=level.getChunkSource();
        var sampler=src.randomState().sampler();
        var generator=src.getGenerator();
        var spawn=level.getSharedSpawnPos();
        var tried=new HashSet<bushify.VillageRoads.Link>();
        for(int i=0;i<25;i++){
            int x=spawn.getX()+((i+3)%5-2)*768,z=spawn.getZ()+(((i+3)%25)/5-2)*768;
            var routes=bushify.VillageRoads.links(level,x,z);
            System.out.println("ROAD_SITES "+x+" "+z+" links="+routes.size());
            routes.sort(Comparator.comparingInt(link->link.x()==248 && link.z()==-2840 ? 0 : 1));
            for(var route:routes){
                if(!tried.add(route)) continue;
                for(int v=route.start()+64;v<route.end()-64;v+=5){
                    int u=route.middle(v),rx=route.sideways()?v:u,rz=route.sideways()?u:v;
                    var b=generator.getBiomeSource().getNoiseBiome(rx>>2,level.getSeaLevel()>>2,rz>>2,sampler);
                    if(!b.is(net.minecraft.tags.BiomeTags.IS_RIVER)) continue;
                    System.out.println("ROAD_CHECK "+route+" river="+rx+","+rz);
                    int villages=0;
                    for(var pos:List.of(new ChunkPos(route.x()>>4,route.z()>>4),new ChunkPos(route.endX()>>4,route.endZ()>>4))){
                        var starts=level.getChunk(pos.x,pos.z).getAllStarts();
                        for(var entry:starts.entrySet()) if(entry.getValue().isValid()){
                            var holder=level.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(entry.getKey());
                            if(holder.is(net.minecraft.tags.StructureTags.VILLAGE) || holder.unwrapKey().orElseThrow().location().getPath().startsWith("village_")) villages++;
                            System.out.println("ROAD_START "+holder.unwrapKey());
                        }
                    }
                    if(villages!=2) break;
                    int paths=0,deck=0,posts=0,covered=0;
                    for(int k=route.start();k<=route.end();k++){
                        int m=route.middle(k); boolean paved=false;
                        for(int j=m-2;j<=m+2;j++){
                            int a=route.sideways()?k:j,c=route.sideways()?j:k;
                            level.getChunk(a>>4,c>>4);
                            var p=level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,new BlockPos(a,0,c)).below();
                            var block=level.getBlockState(p);
                            if(block.is(Blocks.DIRT_PATH)) paths++;
                            if(Math.abs(j-m)<=1 && (block.is(Blocks.DIRT_PATH)||block.is(Blocks.COARSE_DIRT)||block.is(Blocks.SPRUCE_PLANKS))) paved=true;
                            if((block.is(Blocks.SPRUCE_PLANKS)||block.is(Blocks.STONE_BRICKS)) && level.getBlockState(p.below()).is(Blocks.WATER)){
                                if(deck++==0) System.out.println("ROAD_BRIDGE "+p);
                            }
                            if(block.is(Blocks.SPRUCE_FENCE)||block.is(Blocks.STONE_BRICK_WALL)) posts++;
                        }
                        if(paved) covered++;
                    }
                    System.out.println("ROAD_RESULT villages="+villages+" paths="+paths+" deck="+deck+" posts="+posts+" covered="+covered+"/"+(route.end()-route.start()+1));
                    if(deck>0 && paths>0 && villages==2) return;
                    break;
                }
                if(tried.size()>55) return;
            }
        }
    }
    private void lanes(net.minecraft.server.level.ServerLevel level){
        var recipes=level.getServer().getRecipeManager();
        int knives=0;
        for(String plant:List.of("reed","feather_grass","harebell","buttercup","wild_lupine","red_clover"))
            if(recipes.byKey(ResourceLocation.parse("bushify:cutting/"+plant)).isPresent()) knives++;
        var greens=BuiltInRegistries.ITEM.get(ResourceLocation.parse("bushify:rapeseed_greens")).getDefaultInstance();
        boolean leafy=greens.is(net.minecraft.tags.TagKey.create(Registries.ITEM,ResourceLocation.parse("c:foods/leafy_green")));
        var server=level.getServer();
        var source=server.createCommandSourceStack().withSuppressedOutput();
        var feature=level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(ResourceLocation.parse("bushify:wild_paths"));
        var random=net.minecraft.util.RandomSource.create(9812);
        int y=level.getMaxBuildHeight()-26,roads=0,walls=0,wild=0,broken=0,plots=0;
        for(int x=-832;x< -720;x+=16) for(int z=-400;z< -336;z+=16){
            var chunk=level.getChunk(x>>4,z>>4);
            if(chunk.getAllReferences().entrySet().stream().anyMatch(a->!a.getValue().isEmpty() && a.getKey().step()!=net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_STRUCTURES)) continue;
            server.getCommands().performPrefixedCommand(source,"fillbiome "+x+" "+(y-8)+" "+z+" "+(x+15)+" "+(y+7)+" "+(z+15)+" minecraft:plains");
            for(int i=x;i<x+16;i++) for(int j=z;j<z+16;j++){
                level.setBlock(new BlockPos(i,y-1,j),Blocks.DIRT.defaultBlockState(),2);
                level.setBlock(new BlockPos(i,y,j),Blocks.GRASS_BLOCK.defaultBlockState(),2);
            }
            feature.place(level,level.getChunkSource().getGenerator(),random,new BlockPos(x,y,z));
            plots++;
            for(int i=x;i<x+16;i++) for(int j=z;j<z+16;j++){
                var p=new BlockPos(i,y,j);
                var state=level.getBlockState(p.above());
                if(level.getBlockState(p).is(Blocks.DIRT_PATH)) roads++;
                if(state.getBlock() instanceof WallBlock){
                    walls++;
                    if(net.minecraft.core.Direction.Plane.HORIZONTAL.stream().noneMatch(d->level.getBlockState(p.above().relative(d)).getBlock() instanceof WallBlock)) broken++;
                }
                if(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().startsWith("farmersdelight:wild_")) wild++;
            }
        }
        System.out.println("LANE_RESULT knives="+knives+" leafy="+leafy+" plots="+plots+" paths="+roads+" walls="+walls+" isolated="+broken+" wild="+wild);
    }
    private void caves(net.minecraft.server.level.ServerLevel level){
        var recipes=level.getServer().getRecipeManager();
        for(String path:List.of("smelting/silver_ingot_compat_galosphere","blasting/silver_ingot_compat_galosphere",
                "splashing/galosphere/crushed_raw_silver","crushing/compat/galosphere/lumiere","crushing/compat/galosphere/allurite")){
            boolean active=recipes.byKey(ResourceLocation.parse("create:"+path)).isPresent();
            System.out.println("GALOSPHERE_RECIPE "+path+" active="+active);
        }
        var source=level.getChunkSource();
        var biomes=source.getGenerator().getBiomeSource();
        var sampler=source.randomState().sampler();
        var counts=new TreeMap<String,Integer>();
        var first=new TreeMap<String,BlockPos>();
        for(int i=-64;i<64;i++) for(int j=-64;j<64;j++) for(int y=-48;y<=32;y+=16){
            var key=biomes.getNoiseBiome(i*16,y>>2,j*16,sampler).unwrapKey().orElseThrow().location();
            if(key.getNamespace().equals("galosphere") || key.getNamespace().equals("yungscavebiomes")
                    || key.getPath().contains("cave") || key.getPath().equals("deep_dark")){
                counts.merge(key.toString(),1,Integer::sum);
                if(key.getNamespace().equals("galosphere")){
                    var pos=new BlockPos(i*64,y,j*64);
                    first.merge(key.toString(),pos,(a,b)->a.distSqr(BlockPos.ZERO)<b.distSqr(BlockPos.ZERO)?a:b);
                }
            }
        }
        System.out.println("CAVE_SAMPLE "+counts+" closest="+first);
        for(var entry:first.entrySet()){
            var p=entry.getValue();
            var chunk=level.getChunk(p.getX()>>4,p.getZ()>>4);
            var actual=chunk.getNoiseBiome(p.getX()>>2,p.getY()>>2,p.getZ()>>2);
            System.out.println("CAVE_CHUNK "+entry.getKey()+" actual="+actual.unwrapKey().orElseThrow().location());
        }
    }
    private void plots(net.minecraft.server.level.ServerLevel level,BlockPos origin){
        var registry=level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        var feature=registry.get(ResourceLocation.parse("bushify:habitat"));
        var server=level.getServer();
        var source=server.createCommandSourceStack().withSuppressedOutput();
        var generator=level.getChunkSource().getGenerator();
        var random=net.minecraft.util.RandomSource.create(9812);
        BlockPos plot=null;
        for(int i=-3;i<=3 && plot==null;i++) for(int j=-3;j<=3;j++){
            var chunk=level.getChunk((origin.getX()>>4)+i,(origin.getZ()>>4)+j);
            if(chunk.getAllReferences().values().stream().allMatch(java.util.Set::isEmpty)){
                plot=chunk.getPos().getMiddleBlockPosition(level.getMaxBuildHeight()-26);
                break;
            }
        }
        if(plot==null){System.out.println("REGION_QA no clear plot");return;}
        int x=plot.getX(),z=plot.getZ(),y=plot.getY();
        for(String id:List.of("minecraft:taiga","minecraft:birch_forest","minecraft:meadow","minecraft:plains",
                    "regions_unexplored:steppe","natures_spirit:chaparral")){
            server.getCommands().performPrefixedCommand(source,"fillbiome "+(x-8)+" "+(y-8)+" "+(z-8)+" "+(x+7)+" "+(y+7)+" "+(z+7)+" "+id);
            for(int i=-8;i<8;i++) for(int j=-8;j<8;j++){
                level.setBlock(plot.offset(i,0,j),Blocks.AIR.defaultBlockState(),2);
                level.setBlock(plot.offset(i,-1,j),Blocks.GRASS_BLOCK.defaultBlockState(),2);
            }
            for(int i=0;i<120;i++) feature.place(level,generator,random,plot.offset(random.nextInt(10)-5,0,random.nextInt(10)-5));
            var tally=new TreeMap<String,Integer>();
            for(int i=-8;i<8;i++) for(int j=-8;j<8;j++){
                var state=level.getBlockState(plot.offset(i,0,j));
                if(!state.isAir()) tally.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),1,Integer::sum);
            }
            System.out.println("REGION_QA "+id+" actual="+level.getBiome(plot).unwrapKey().orElseThrow().location()+" "+tally);
        }
    }
}
