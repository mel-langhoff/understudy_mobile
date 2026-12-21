package art.understudyitstechnically.mobile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/** U2-Net preprocessing (RGB, channel-first, image max normalization), and mask compositing. */
public final class MaskMath {
    private static final float[] MEAN={.485f,.456f,.406f}, STD={.229f,.224f,.225f};
    private MaskMath(){}
    static int channel(int p,int shift){
        int alpha=p>>>24, value=(p>>>shift)&255;
        return (value*alpha+255*(255-alpha)+127)/255;
    }
    public static FloatBuffer input(int[] rgb){
        if(rgb.length==0)throw new IllegalArgumentException("Empty image");
        int max=1;
        for(int p:rgb) for(int shift=0;shift<=16;shift+=8) max=Math.max(max,channel(p,shift));
        FloatBuffer dst=ByteBuffer.allocateDirect(rgb.length*3*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        for(int c=0;c<3;c++)for(int p:rgb)dst.put((channel(p,16-8*c)/(float)max-MEAN[c])/STD[c]);
        dst.rewind();return dst;
    }
    public static int[] mask(float[] score){
        if(score.length==0)throw new IllegalArgumentException("Empty mask");
        float lo=Float.POSITIVE_INFINITY,hi=Float.NEGATIVE_INFINITY;
        for(float f:score){
            if(!Float.isFinite(f))throw new IllegalArgumentException("Non-finite model output");
            lo=Math.min(lo,f);hi=Math.max(hi,f);
        }
        if(hi-lo<1e-5f)throw new IllegalArgumentException("Model produced a uniform mask; keeping original photo");
        int[] out=new int[score.length];
        for(int i=0;i<score.length;i++){
            int v=Math.max(0,Math.min(255,Math.round((score[i]-lo)/(hi-lo)*255)));
            out[i]=0xff000000|(v<<16)|(v<<8)|v;
        }
        return out;
    }
    public static int applyAlpha(int argb,int mask){
        int a=((argb>>>24)*(mask&255)+127)/255;
        return (a<<24)|(argb&0x00ffffff);
    }
}
