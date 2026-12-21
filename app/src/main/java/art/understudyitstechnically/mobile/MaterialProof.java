package art.understudyitstechnically.mobile;

/** Flat color simulation, not optical or physical modelling. Never modifies the stencil. */
public final class MaterialProof {
    private MaterialProof(){}
    public enum Material{
        CLEAR("Clear glass (dark backing)",0x273947,0xeaf8ff),
        RUBY("Ruby glass",0x6f0829,0xffdbe6),
        COBALT("Cobalt glass",0x123c91,0xdcecff),
        EMERALD("Emerald glass",0x07563d,0xd7fff1),
        MAPLE("Maple",0xe3c599,0x51321e),
        WALNUT("Walnut",0x74503a,0x20120d);
        public final String label;
        public final int surface,mark;
        Material(String label,int surface,int mark){this.label=label;this.surface=surface;this.mark=mark;}
    }
    public static int proofPixel(int stencil,boolean inverted,Material material,int strength){
        if(material==null||strength<0||strength>100)throw new IllegalArgumentException("Invalid proof settings");
        int gray=PrintEngine.luminance(stencil);
        int alpha=((inverted?gray:255-gray)*strength+50)/100;
        int color=0xff000000;
        for(int shift=0;shift<=16;shift+=8){
            int a=(material.surface>>>shift)&255,b=(material.mark>>>shift)&255;
            color|=((a*(255-alpha)+b*alpha+127)/255)<<shift;
        }
        return color;
    }
    public static int[] proof(int[] stencil,boolean inverted,Material material,int strength){
        int[] result=new int[stencil.length];
        for(int i=0;i<result.length;i++)result[i]=proofPixel(stencil[i],inverted,material,strength);
        return result;
    }
}
