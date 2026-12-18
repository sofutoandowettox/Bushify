package bushify;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/** Predict surface village sites without loading or searching distant chunks. */
public final class VillageRoads extends Feature<NoneFeatureConfiguration> {
    public VillageRoads(){super(NoneFeatureConfiguration.CODEC);}
    private static final Set<String> SURFACE_SETS=Set.of("minecraft:villages","integrated_villages:regular_villages",
        "towns_and_towers:towns","repurposed_structures:villages_overworld","nova_structures:villages_birch",
        "nova_structures:villages_jungle","nova_structures:villages_swamp");
    private static final int RANGE=1152;
    private static final Map<ChunkGeneratorStructureState,Cache> CACHES=new WeakHashMap<>();
    private static synchronized Cache cache(ChunkGeneratorStructureState state){
        return CACHES.computeIfAbsent(state,k->new Cache());
    }
    private record Key(String set,long chunk){}
    private static final Set<String> VANILLA=Set.of("minecraft:village_desert","minecraft:village_plains",
        "minecraft:village_snowy","minecraft:village_savanna","minecraft:village_taiga");

    // Integrated Villages cancels these five starts in tryGenerateStructure, after placement checks.
    private static boolean vanillaDisabled(){
        if(!net.neoforged.fml.ModList.get().isLoaded("integrated_villages")) return false;
        try{
            var type=Class.forName("com.craisinlord.integrated_villages.IntegratedVillages");
            var config=type.getField("CONFIG").get(null);
            var general=config.getClass().getField("general").get(config);
            boolean disabled=general.getClass().getField("disableVanillaVillages").getBoolean(general);
            System.out.println("[Bushify] Integrated Villages disables vanilla villages="+disabled);
            return disabled;
        }catch(ReflectiveOperationException | LinkageError | RuntimeException e){
            System.err.println("[Bushify] Cannot read Integrated Villages config: "+e);
            return false;
        }
    }
    private static class Cache extends LinkedHashMap<Key,Boolean>{
        final boolean omitVanilla=vanillaDisabled();
        protected boolean removeEldestEntry(Map.Entry<Key,Boolean> e){return size()>4096;}
    }
    private static boolean village(WorldGenLevel w,StructureSet set,ChunkPos pos,boolean omitVanilla){
        var level=w.getLevel();
        var src=level.getChunkSource();
        var gen=src.getGenerator();
        for(var entry:set.structures()){
            var holder=entry.structure();
            var key=holder.unwrapKey().orElse(null);
            if(key==null || (omitVanilla && VANILLA.contains(key.location().toString()))) continue;
            if(!holder.is(StructureTags.VILLAGE) && !key.location().getPath().startsWith("village_")) continue;
            var structure=holder.value();
            var ctx=new Structure.GenerationContext(level.registryAccess(),gen,gen.getBiomeSource(),
                src.randomState(),level.getStructureManager(),w.getSeed(),pos,level,structure.biomes()::contains);
            var point=structure.findValidGenerationPoint(ctx);
            if(point.isPresent() && point.get().position().getY()>=w.getSeaLevel()-3) return true;
        }
        return false;
    }

    private static List<ChunkPos> sites(WorldGenLevel w,int x,int z){
        var state=w.getLevel().getChunkSource().getGeneratorState();
        var cache=cache(state);
        var sites=new ArrayList<ChunkPos>();
        for(var ref:state.possibleStructureSets()){
            String id=ref.unwrapKey().map(k->k.location().toString()).orElse("");
            if(!SURFACE_SETS.contains(id)) continue;
            if(!(ref.value().placement() instanceof RandomSpreadStructurePlacement grid) || grid.spacing()<8) continue;
            int s=grid.spacing(),r=RANGE/16+2;
            for(int i=Math.floorDiv((x>>4)-r,s);i<=Math.floorDiv((x>>4)+r,s);i++)
            for(int j=Math.floorDiv((z>>4)-r,s);j<=Math.floorDiv((z>>4)+r,s);j++){
                var pos=grid.getPotentialStructureChunk(w.getSeed(),i*s,j*s);
                if(Math.hypot(pos.getMiddleBlockX()-x,pos.getMiddleBlockZ()-z)>RANGE+32) continue;
                var key=new Key(id,pos.toLong());
                Boolean ok;
                synchronized(cache){ok=cache.get(key);}
                if(ok==null){
                    ok=grid.isStructureChunk(state,pos.x,pos.z) && village(w,ref.value(),pos,cache.omitVanilla);
                    synchronized(cache){cache.put(key,ok);}
                }
                if(ok && !sites.contains(pos)) sites.add(pos);
            }
        }
        return sites;
    }

    // Gabriel graph: omit a link if a third village lies inside its diameter circle.
    public record Link(int x,int z,int endX,int endZ){
        public boolean sideways(){return Math.abs(endX-x)>Math.abs(endZ-z);}
        public int start(){return sideways()?x:z;}
        public int end(){return sideways()?endX:endZ;}
        public int middle(int v){
            double t=(v-start())/(double)(end()-start());
            double bend=Math.sin(t*Math.PI)*(5*Math.sin(v*.034)+3*Math.cos(v*.061));
            return (int)Math.round((sideways()?z+(endZ-z)*t:x+(endX-x)*t)+bend);
        }
    }
    public static List<Link> links(WorldGenLevel w,int x,int z){
        var points=sites(w,x,z);
        var routes=new ArrayList<Link>();
        for(var a:points) for(var b:points){
            int ax=a.getMiddleBlockX(),az=a.getMiddleBlockZ(),bx=b.getMiddleBlockX(),bz=b.getMiddleBlockZ();
            if(Math.abs(bx-ax)>Math.abs(bz-az)?ax>=bx:az>=bz) continue;
            int d=(bx-ax)*(bx-ax)+(bz-az)*(bz-az);
            if(d>RANGE*RANGE || d<96*96) continue;
            boolean keep=true;
            for(var c:points){
                int cx=c.getMiddleBlockX(),cz=c.getMiddleBlockZ();
                if((cx-ax)*(cx-bx)+(cz-az)*(cz-bz)<0){keep=false;break;}
            }
            if(keep) routes.add(new Link(ax,az,bx,bz));
        }
        return routes;
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        var w=ctx.level();
        if(!Countryside.ROADS.get() || w.getLevel().dimension()!=Level.OVERWORLD ||
            !w.getLevel().getServer().getWorldData().worldGenOptions().generateStructures()) return false;
        // Structure references can cover a whole chunk even for a buried bunker.
        // Query starts via the generation region, never the live server chunk cache.
        if(!(w instanceof net.minecraft.server.level.WorldGenRegion region)) return false;
        var bounds=new ArrayList<BoundingBox>();
        int x=ctx.origin().getX()&~15,z=ctx.origin().getZ()&~15;
        boolean changed=false;
        var routes=links(w,x+8,z+8);
        if(routes.isEmpty()) return false;
        var manager=w.getLevel().structureManager().forWorldGenRegion(region);
        for(var start:manager.startsForStructure(new ChunkPos(x>>4,z>>4),s->true))
            for(var piece:start.getPieces()) bounds.add(piece.getBoundingBox());
        for(var line:routes){
            changed|=RoadPlanner.build(w,x,z,line,bounds);
        }
        return changed;
    }
}
