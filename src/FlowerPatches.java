package bushify;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Neighbouring chunks calculate the same centres using only coordinates. */
final class FlowerPatches {
    private static final String[] WILD={"wild_onions","wild_cabbages","wild_carrots",
            "wild_beetroots","wild_tomatoes","wild_potatoes"};
    private final double[] distance=new double[256];
    private final int[] species=new int[256];
    private final int x0,z0;

    FlowerPatches(long seed,int x0,int z0) {
        this.x0=x0; this.z0=z0;
        java.util.Arrays.fill(distance,Double.POSITIVE_INFINITY);
        for(int gx=Math.floorDiv(x0-10,11);gx<=Math.floorDiv(x0+25,11);gx++)
            for(int gz=Math.floorDiv(z0-10,11);gz<=Math.floorDiv(z0+25,11);gz++){
                long h=FieldPlan.mix(seed ^ 0x7d9132c5L ^ gx*0x632be59bd9b4e019L ^ gz*0x9e3779b97f4a7c15L);
                int cx=gx*11+1+(int)((h>>>8)%9), cz=gz*11+1+(int)((h>>>17)%9);
                double angle=(h&255)*.02454, cos=Math.cos(angle), sin=Math.sin(angle);
                double rx=4.5+((h>>>32)&3), rz=3.0+((h>>>36)&3);
                for(int x=Math.max(x0,cx-10);x<=Math.min(x0+15,cx+10);x++)
                    for(int z=Math.max(z0,cz-10);z<=Math.min(z0+15,cz+10);z++) {
                        double u=((x-cx)*cos+(z-cz)*sin)/rx;
                        double v=((z-cz)*cos-(x-cx)*sin)/rz;
                        double d=u*u+v*v+.14*Math.sin(5*u+angle)*Math.sin(4*v);
                        int idx=index(x,z);
                        if(d<distance[idx]) {
                            distance[idx]=d;
                            species[idx]=(int)(h>>>40);
                        }
                    }
            }
    }
    private int index(int x,int z){return (z-z0)*16+x-x0;}

    static Block wildCrop(int index){
        String id=WILD[Math.floorMod(index,WILD.length)];
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("farmersdelight",id)).orElse(null);
    }

    Block choose(int x,int z,int kind,int density,int roll) {
        int i=index(x,z);
        boolean tulip=kind==2, sunflower=kind==4;
        double d=distance[i];
        if(tulip || sunflower) {
            if(roll>=density*Math.max(0,1.14-d*.62)) return null;
            return tulip ? Countryside.TULIPS[species[i]%4] : Bushify.SUN.get();
        }
        if(roll>=density*Math.max(0,1-d)) return null;
        if(kind==FieldPlan.VEGETABLES) {
            return Connector.FARMERS ? wildCrop(species[i]) : Bushify.YARROW.get();
        }
        return switch(species[i]%10) {
            case 0,1 -> Bushify.CLOVER.get();
            case 2 -> Bushify.LUPINE.get();
            case 3 -> Bushify.YARROW.get();
            case 4 -> Bushify.BUTTERCUP.get();
            case 5 -> Bushify.BELL.get();
            case 6 -> Blocks.CORNFLOWER;
            case 7 -> Blocks.POPPY;
            case 8 -> Blocks.OXEYE_DAISY;
            default -> Blocks.ALLIUM;
        };
    }
}
