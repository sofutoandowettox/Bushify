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
public class Probe {
    boolean started;
    volatile boolean done;
    int ticks, frames;
    volatile boolean ready;
    volatile int scene;
    static final List<String> TARGETS=List.of("shrubs","field","reed","hazel","rhododendron","young_spruce","night");
    net.minecraft.core.BlockPos origin;
    volatile BlockPos sample;
    public Probe(){
        NeoForge.EVENT_BUS.addListener(this::client);
        NeoForge.EVENT_BUS.addListener(this::server);
    }
    void client(ClientTickEvent.Post e){
        var c=Minecraft.getInstance();
        if (!started && c.screen!=null && c.getOverlay()==null){
            started=true;
            c.options.pauseOnLostFocus=false;
            c.options.renderDistance().set(7);
            c.options.simulationDistance().set(5);
            String n="Bushify"+System.currentTimeMillis();
            c.execute(()->c.createWorldOpenFlows().createFreshLevel(n,
                new LevelSettings(n,GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                new WorldOptions(25L,false,false), a -> a.registryOrThrow(Registries.WORLD_PRESET)
                .getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(),c.screen));
        }
        if(ready && c.player!=null){
            c.options.hideGui=true;
            if(++frames==75 && sample!=null && scene<=2) {
                var state=c.level.getBlockState(sample);
                System.out.println("BUSHIFY_TINT "+scene+" "+state+" "+Integer.toHexString(c.getBlockColors().getColor(state,c.level,sample,0)));
            }
            if(scene==6 ? frames==135 || frames==190 : frames==85) net.minecraft.client.Screenshot.grab(c.gameDirectory,c.getMainRenderTarget(),msg->System.out.println(msg));
            if(frames>=(scene==6?220:110)){frames=0; scene++; ready=false;}
        } else if(done && !ready) c.stop();
    }
    void server(ServerTickEvent.Post e){
        var w=e.getServer().overworld();
        if(ready || done || w.players().isEmpty() || ++ticks<140) return;
        var player=w.players().getFirst();
        if(origin==null){
        origin=player.blockPosition();
        var center=player.chunkPosition();
        Map<String,Integer> counts=new TreeMap<>();
        int chunks=0;
        for(int i=-8;i<=8;i++) for(int j=-8;j<=8;j++){
            var chunk=w.getChunkSource().getChunkNow(center.x+i,center.z+j);
            if(chunk==null) continue;
            chunks++;
            for(var s:chunk.getSections()) if(!s.hasOnlyAir()) s.getStates().count((state,num)->{
                var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
                if(id.getNamespace().equals("bushify")) counts.merge(id.getPath()+(state.hasProperty(net.minecraft.world.level.block.DoublePlantBlock.HALF) ? "/"+state.getValue(net.minecraft.world.level.block.DoublePlantBlock.HALF) : ""),num,Integer::sum);
            });
        }
        System.out.println("BUSHIFY_RESULT "+chunks+" "+counts+" "+center);
        w.setDayTime(2000L);
        player.setGameMode(GameType.SPECTATOR);
        }
        if(scene<2) {
            BlockPos plot=new BlockPos(origin.getX(),115,origin.getZ());
            if(scene==0){
                for(int x=-13;x<=13;x++) for(int z=-15;z<=10;z++)
                    w.setBlock(plot.offset(x,-1,z),Blocks.GRASS_BLOCK.defaultBlockState(),2);
                String[][] rows={{"woodrush","ground_rose","royal_fern","woodrush","ground_rose"},
                    {"blooming_rose","woodland_rose","hazel","hazel","blooming_rose","woodland_rose"},
                    {"young_spruce","rhododendron","rhododendron","ivory_rhododendron","young_spruce"},
                    {"feather_grass","wild_lupine","wild_lupine","yellow_iris","bank_sedge","yellow_iris"},
                    {"wild_lupine","feather_grass","feather_grass","reed","reed","reed"}};
                for(int k=0;k<rows.length;k++) for(int j=0;j<rows[k].length;j++){
                    var b=plot.offset(j-rows[k].length/2,0,k<3?k:k-12);
                    var state=BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("bushify",rows[k][j])).defaultBlockState();
                    if(state.getBlock() instanceof DoublePlantBlock) DoublePlantBlock.placeAt(w,state,b,2);
                    else w.setBlock(b,state,2);
                }
                sample=plot.south();
                e.getServer().getCommands().performPrefixedCommand(e.getServer().createCommandSourceStack(),"season set mid_summer");
                player.teleportTo(w,plot.getX()+0.5,115.5,plot.getZ()-3.6,0,16);
            } else {
                player.teleportTo(w,plot.getX(),115.5,plot.getZ()-13.2,0,17);
            }
            System.out.println("BUSHIFY_PHOTO "+TARGETS.get(scene));
            ready=true;
            return;
        }
        while(scene<TARGETS.size()){
            String target=TARGETS.get(scene);
            if(target.equals("night")){
                w.setDayTime(14000L);
                target="reed";
            }
            for(var pos:net.minecraft.core.BlockPos.spiralAround(origin,110,net.minecraft.core.Direction.EAST,net.minecraft.core.Direction.SOUTH)){
                if(!w.hasChunkAt(pos)) continue;
                int y=w.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos.getX(),pos.getZ());
                var b=new net.minecraft.core.BlockPos(pos.getX(),y,pos.getZ());
                if(y>102) continue;
                if(!BuiltInRegistries.BLOCK.getKey(w.getBlockState(b).getBlock()).toString().equals("bushify:"+target)) continue;
                for(var d:net.minecraft.core.Direction.Plane.HORIZONTAL){
                    boolean clear=true;
                    for(int i=1;i<=4;i++) if(!w.isEmptyBlock(b.relative(d,i).above()) ||
                        !w.isEmptyBlock(b.relative(d,i).above(2))) clear=false;
                    if(!clear) continue;
                    var camera=b.relative(d,4);
                    player.teleportTo(w,camera.getX()+0.5,y+0.65,camera.getZ()+0.5,d.getOpposite().toYRot(),scene==6?6:15);
                    System.out.println("BUSHIFY_PHOTO "+TARGETS.get(scene)+" "+b+" "+w.getBiome(b).unwrapKey());
                    ready=true;
                    return;
                }
            }
            System.out.println("BUSHIFY_MISSING "+target);
            scene++;
        }
        checkBiomes(w);
        done=true;
    }

    // Isolated grass plots outside the photo scene; exercise the real configured feature.
    void checkBiomes(net.minecraft.server.level.ServerLevel level){
        var server=level.getServer();
        var source=server.createCommandSourceStack().withSuppressedOutput();
        int x=origin.getX()+32,z=origin.getZ();
        for(String row:List.of("plains wild_lupine","savanna feather_grass","swamp yellow_iris")){
            String[] ids=row.split(" ");
            var b=new BlockPos(x,124,z);
            for(int i=-8;i<8;i++) for(int j=-8;j<8;j++)
                level.setBlock(b.offset(i,-1,j),Blocks.GRASS_BLOCK.defaultBlockState(),2);
            server.getCommands().performPrefixedCommand(source,"fillbiome "+(x-12)+" 116 "+(z-12)+" "+(x+12)+" 132 "+(z+12)+" minecraft:"+ids[0]);
            for(int n=0;n<40;n++)
                server.getCommands().performPrefixedCommand(source,"place feature bushify:habitat "+(x+n%10-5)+" 124 "+(z+n/10*3-5));
            int found=0;
            for(int i=-8;i<8;i++) for(int j=-8;j<8;j++)
                if(BuiltInRegistries.BLOCK.getKey(level.getBlockState(b.offset(i,0,j)).getBlock()).toString().equals("bushify:"+ids[1])) found++;
            System.out.println("BUSHIFY_PLOT "+level.getBiome(b).unwrapKey()+" "+ids[1]+" "+found);
            z+=30;
        }
    }
}
