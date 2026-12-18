package bushify;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.*;

record LocalTree(Block log, Block leaves, boolean pine) {
    static LocalTree at(WorldGenLevel w,BlockPos p) {
        var b=w.getBiome(p);
        if(Ecosystem.at(b)==Ecosystem.BIRCH || b.is(Biomes.BIRCH_FOREST) || b.is(Biomes.OLD_GROWTH_BIRCH_FOREST))
            return new LocalTree(Blocks.BIRCH_LOG,Blocks.BIRCH_LEAVES,false);
        if(b.is(Biomes.CHERRY_GROVE)) return new LocalTree(Blocks.CHERRY_LOG,Blocks.CHERRY_LEAVES,false);
        if(b.is(Biomes.DARK_FOREST)) return new LocalTree(Blocks.DARK_OAK_LOG,Blocks.DARK_OAK_LEAVES,false);
        // Look for standing trunks near ground, ignoring branches and stripped wood.
        int x0=p.getX() & ~15,z0=p.getZ() & ~15;
        var registry=BuiltInRegistries.BLOCK;
        for(int d=1;d<=9;d++) for(int dx=-d;dx<=d;dx++) for(int dz=-d;dz<=d;dz++){
            if(Math.max(Math.abs(dx),Math.abs(dz))!=d) continue;
            var q=p.offset(dx,1,dz);
            if(q.getX()<x0 || q.getX()>x0+15 || q.getZ()<z0 || q.getZ()>z0+15) continue;
            var state=w.getBlockState(q);
            if(!state.is(BlockTags.LOGS) || !state.hasProperty(RotatedPillarBlock.AXIS)
                    || state.getValue(RotatedPillarBlock.AXIS)!=net.minecraft.core.Direction.Axis.Y
                    || !w.getBlockState(q.above()).is(state.getBlock())) continue;
            var id=registry.getKey(state.getBlock());
            if(!id.getPath().endsWith("_log") || id.getPath().startsWith("stripped_")) continue;
            var leaf=registry.getOptional(id.withPath(id.getPath().replaceFirst("_log$","_leaves"))).orElse(null);
            if(leaf instanceof LeavesBlock)
                return new LocalTree(state.getBlock(),leaf,leaf==Blocks.SPRUCE_LEAVES || leaf.defaultBlockState().is(Woodland.CONIFERS));
        }
        if(b.is(BiomeTags.IS_TAIGA) || b.is(Biomes.GROVE)) return new LocalTree(Blocks.SPRUCE_LOG,Blocks.SPRUCE_LEAVES,true);
        return new LocalTree(Blocks.OAK_LOG,Blocks.OAK_LEAVES,false);
    }
}
