package bushify;

/** Compute only this chunk's slice of a shared, seed-derived height field. */
final class ReliefPlan {
    private static final int GRID=48;
    private final double[] offsets=new double[256];
    private final int x0,z0;

    ReliefPlan(long seed,int x0,int z0,int chance) {
        this.x0=x0;
        this.z0=z0;
        // A centre is at most 10 blocks off the cell centre. The longest axis is 30.
        int gx=Math.floorDiv(x0,GRID),gz=Math.floorDiv(z0,GRID);
        for(int a=gx-1;a<=gx+1;a++) for(int b=gz-1;b<=gz+1;b++){
            long key=FieldPlan.mix(seed ^ 0x6a09e667f3bcc909L ^ a*0x632be59bd9b4e019L ^ b*0x9e3779b97f4a7c15L);
            // Keep one chance roll per chunk, but merge successes into one landform.
            boolean enabled=false;
            for(int n=0;n<9;n++) if(Math.floorMod(FieldPlan.mix(key+n),100)<chance){
                enabled=true;
                break;
            }
            if(!enabled) continue;
            int cx=a*GRID+14+(int)((key>>>8)%21);
            int cz=b*GRID+14+(int)((key>>>16)%21);
            if(Math.abs(cx-x0-8)>40 || Math.abs(cz-z0-8)>40) continue;
            add(cx,cz,FieldPlan.mix(key^0x517cc1b727220a95L));
        }
    }

    private void add(int cx,int cz,long h){
        int kind=(int)((h>>>12)%8);
        boolean ravine=kind==0 || kind==1;
        double angle=(h&1023)*Math.PI/1024,cs=Math.cos(angle),sn=Math.sin(angle);
        double length=22+((h>>>25)%9),width=(ravine?6:14)+((h>>>19)%5);
        double phase=((h>>>36)&255)*Math.PI/128;
        int height=5+(int)((h>>>48)%3);
        for(int z=0;z<16;z++) for(int x=0;x<16;x++){
            int dx=x+x0-cx,dz=z+z0-cz;
            double v=dz*cs-dx*sn;
            if(Math.abs(v)>=length) continue;
            double u=dx*cs+dz*sn+(ravine?4:2.5)*Math.sin(v*.19+phase);
            double d=u*u/(width*width)+v*v/(length*length);
            if(d>=1) continue;
            double t=1-d;
            double smooth=t*t*(3-2*t);
            double rise=switch(kind){
                case 0,1 -> -5*t*t;
                case 2 -> -4*smooth;
                case 3 -> 2*Math.floor(3.35*smooth);
                default -> height*smooth;
            };
            offsets[z*16+x]+=rise;
        }
    }

    int delta(int x,int z){
        return (int)Math.round(Math.max(-5,Math.min(7,offsets[(z-z0)*16+x-x0])));
    }
}
