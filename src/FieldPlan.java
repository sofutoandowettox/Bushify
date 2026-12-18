package bushify;

/** Seeded field boundaries shared across chunks. All coordinates here are local to the estate. */
public final class FieldPlan {
    public static final int NONE=-1, LANE=-2, HEDGE=-3, STONE=-4, PASTURE=5, VEGETABLES=6;
    public final int cx,cz,width,length,first;
    public final boolean turned,active;
    private final long salt;
    private final double phase;
    private final int paddock;

    public FieldPlan(long seed,int x,int z,int chance,int size) {
        this(seed,x,z,chance,size,100);
    }
    public FieldPlan(long seed,int x,int z,int chance,int size,int frequency) {
        int a=Math.floorDiv(x,224), b=Math.floorDiv(z,224);
        salt=mix(seed ^ a*0x632be59bd9b4e019L ^ b*0x9e3779b97f4a7c15L);
        active=Math.floorMod(salt,100)<chance && Math.floorMod(mix(salt ^ 0x7ae6121L),100)<frequency;
        turned=(salt & 256)!=0;
        cx=a*224+((salt&512)==0 ? 104:120);
        cz=b*224+((salt&1024)==0 ? 104:120);
        width=2*size-((int)(salt>>>13)&7);
        length=2*size+4+((int)(salt>>>16)&3);
        first=(int)((salt>>>21)%6);
        paddock=(int)((salt>>>28)%4);
        phase=((salt>>>8)&255)*0.02454;
    }
    public static long mix(long v) {
        v=(v^(v>>>30))*0xbf58476d1ce4e5b9L;
        v=(v^(v>>>27))*0x94d049bb133111ebL;
        return v^(v>>>31);
    }
    public int lateral(int x,int z){return turned ? z-cz : x-cx;}
    public int along(int x,int z){return turned ? x-cx : z-cz;}
    public int bend(int v){return (int)Math.round(4*Math.sin(v*.046+phase)+1.4*Math.cos(v*.103-phase));}
    public int roll(int x,int z){return Math.floorMod(mix(salt+x*73428767L+z*912931L),100);}
    public int at(int x,int z) {
        if(!active) return NONE;
        int u=lateral(x,z),v=along(x,z),side=u-bend(v),d=Math.abs(side);
        double a=(u+5*Math.sin(v*.069+phase))/width;
        double b=(v+4*Math.sin(u*.083-phase))/length;
        double edge=a*a+b*b+.075*Math.sin(.11*u+.052*v+phase)+.055*Math.cos(.126*v-.04*u-phase);
        if(edge>1) return NONE;
        int cross=(int)Math.round((side<0?-1:1)*length*.14+7*Math.sin(u*.053+phase)+u*.12);
        int delta=v-cross;
        int plot=(side<0?0:2)+(delta>0?1:0);
        boolean pasture=plot==paddock;
        if(d<=1 || delta==0) return LANE;
        if(d==2) return Math.abs(delta)<=2 || Math.floorMod(v+6,35)<3 ? NONE:HEDGE;
        if(Math.abs(delta)==1) return d<5 ? NONE:HEDGE;
        if(edge>.935) return pasture ? STONE:HEDGE;
        if(pasture) {
            int divider=(int)Math.round(width*.44+4*Math.sin(v*.077+phase));
            if(Math.abs(side)==divider && Math.abs(delta)>4 && Math.floorMod(v,29)>3)
                return STONE;
            return PASTURE;
        }
        int crop=(first+plot)%6;
        return crop==5 ? VEGETABLES:crop;
    }
}
