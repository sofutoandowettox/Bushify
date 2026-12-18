package bushify;

import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.neoforged.fml.ModList;

final class Connector {
    private static boolean loaded(String id){return ModList.get().isLoaded(id);}
    static final boolean FARMERS=loaded("farmersdelight"), CORN=loaded("corn_delight");
    static final boolean TECTONIC=loaded("tectonic"), WATER=loaded("dynamicwaters"),
        GEO=loaded("geogradient"), GEOPHILIC=loaded("geophilic"), NP=loaded("naturalphilosophy");
    static final boolean EXTERNAL=TECTONIC || WATER || loaded("reterraforged") || loaded("terralith");
    private static boolean version(String id,String expected){
        return ModList.get().getModContainerById(id)
            .map(mod->mod.getModInfo().getVersion().toString().equals(expected)).orElse(false);
    }
    static final boolean LIVING=version("tectonic","3.0.28") && version("lithostitched","1.8.1")
        && !loaded("reterraforged") && !loaded("terralith") && !WATER;
    static void terrainPack(net.neoforged.neoforge.event.AddPackFindersEvent event){
        if(event.getPackType()!=net.minecraft.server.packs.PackType.SERVER_DATA) return;
        if(FARMERS) add(event,"farmersdelight");
        if(CORN) add(event,"corn_delight");
        if(LIVING) add(event,"living_landscapes");
    }
    private static void add(net.neoforged.neoforge.event.AddPackFindersEvent event,String pack){
        event.addPackFinders(ResourceLocation.fromNamespaceAndPath("bushify","packs/"+pack),
            event.getPackType(),net.minecraft.network.chat.Component.literal( "Living Landscapes / "+pack),
            net.minecraft.server.packs.repository.PackSource.BUILT_IN,true,
            net.minecraft.server.packs.repository.Pack.Position.TOP);
    }
    static void report(){
        System.out.println("[Bushify] farmersdelight="+FARMERS+" corn_delight="+CORN+" local hydrology="+!WATER);
        System.out.println("[Bushify] Living Landscapes adapter="+LIVING);
        System.out.println("[Bushify] external terrain="+EXTERNAL+" tectonic="+TECTONIC+
            " dynamicwaters="+WATER+" geogradient="+GEO+" lithostitched="+loaded("lithostitched")+
            " terrablender="+loaded("terrablender")+" geophilic="+GEOPHILIC+
            " regions_unexplored="+loaded("regions_unexplored")+" natures_spirit="+loaded("natures_spirit"));
        if(NP && GEOPHILIC) System.err.println("[Bushify] Overlapping vanilla biome files: Natural Philosophy and Geophilic");
    }
    static boolean protectedSite(WorldGenLevel w,BlockPos p){
        var chunk=w.getChunk(p.getX()>>4,p.getZ()>>4);
        for(var e:chunk.getAllReferences().entrySet()){
            if(e.getValue().isEmpty()) continue;
            var step=e.getKey().step();
            if(step!=GenerationStep.Decoration.UNDERGROUND_STRUCTURES) return true;
        }
        int height=w.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.getX(),p.getZ());
        for(var start:chunk.getAllStarts().values())
            if(start.isValid() && start.getBoundingBox().maxY()>=height-8) return true;
        return false;
    }
    static boolean inside(BlockPos c,int x,int z){
        return (c.getX()>>4)==(x>>4) && (c.getZ()>>4)==(z>>4);
    }
    record Site(double warmth,double moisture,double cover,double inland,double rugged){
        boolean cold(){return warmth<.27;}
        boolean dry(){return moisture<.31;}
    }
    static Site sample(WorldGenLevel w,BlockPos p){
        var b=w.getBiome(p);
        var t=w.getLevel().getChunkSource().randomState().sampler().sample(
            QuartPos.fromBlock(p.getX()),QuartPos.fromBlock(p.getY()),QuartPos.fromBlock(p.getZ()));
        double elevation=Math.max(0,p.getY()-w.getSeaLevel()-22)/135.;
        double warmth=b.value().getBaseTemperature()-(elevation*.55)+(GEO?0:t.temperature()/50000.);
        double inland=t.continentalness()/10000.;
        double rugged=Math.max(0,-t.erosion()/10000.)+.25*Math.abs(t.weirdness()/10000.);
        double moisture=.5+t.humidity()/17500.-inland*.11;
        if(b.is(Habitat.WET) || b.is(Habitat.JUNGLE)) moisture+=.34;
        if(b.is(Habitat.DRY) || b.is(Habitat.SAVANNA)) moisture-=.32;
        double patch=noise(w.getSeed(),p.getX(),p.getZ(),36)*.72+
                noise(~w.getSeed(),p.getX(),p.getZ(),11)*.28;
        // Blend the forest edge using the actual biome palette of this chunk.
        int woods=0;
        for(int i=2;i<=14;i+=4) for(int j=2;j<=14;j+=4){
            var other=w.getBiome(new BlockPos((p.getX()&~15)+i,p.getY(),(p.getZ()&~15)+j));
            if(other.is(Habitat.WOODS) || other.is(Habitat.JUNGLE)) woods++;
        }
        double opening=opening(w.getSeed(),p.getX(),p.getZ());
        double cover=.08+.15*woods/16.+patch*.85+.32*(moisture-.5)-.28*elevation-.14*rugged;
        cover*=1-.92*opening;
        if(GEOPHILIC && b.unwrapKey().map(k->k.location().getNamespace().equals("minecraft")).orElse(false)) cover*=.76;
        if(NP) cover*=.5;
        return new Site(warmth,moisture,Math.clamp(cover,.06,.95),inland,rugged);
    }
    static double opening(long seed,int x,int z){
        if(Countryside.FOREST.get()) return ForestStand.open(seed,x,z);
        if(!Countryside.MOSAIC.get()) return 0;
        double v=.75*noise(seed^0x75c19aL,x,z,52)+.25*noise(seed^0x3d112aL,x,z,17);
        return Math.clamp((v-.52)*4,0,1);
    }
    static double noise(long seed,int x,int z,int size){
        int a=Math.floorDiv(x,size),b=Math.floorDiv(z,size);
        double u=Math.floorMod(x,size)/(double)size,v=Math.floorMod(z,size)/(double)size;
        u=u*u*(3-2*u);v=v*v*(3-2*v);
        return (1-v)*((1-u)*cell(seed,a,b)+u*cell(seed,a+1,b))
             +v*((1-u)*cell(seed,a,b+1)+u*cell(seed,a+1,b+1));
    }
    private static double cell(long seed,int a,int b){
        return (FieldPlan.mix(seed^a*73428767L^b*912931L)>>>11)*0x1.0p-53;
    }
    static Block nativePlant(WorldGenLevel w,BlockPos p,Site s,Block fallback){
        String ns=w.getBiome(p).unwrapKey().orElseThrow().location().getNamespace();
        String id=switch(ns){
            case "natures_spirit" -> s.cold()?"frigid_grass":s.dry()?"scorched_grass":s.moisture()>.6?"lush_fern":"melic_grass";
            case "regions_unexplored" -> s.cold()?"frozen_grass":s.dry()?"bladed_grass":"clover";
            default -> null;
        };
        if(id==null) return fallback;
        var block=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(ns,id)).orElse(null);
        return block instanceof BushBlock && !(block instanceof DoublePlantBlock) &&
            block.defaultBlockState().canSurvive(w,p)?block:fallback;
    }
}
