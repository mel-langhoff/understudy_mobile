package art.understudyitstechnically.mobile;

import java.util.BitSet;

/** Fixed-seed color range prevents drift across a smooth gradient. Four-connected. */
public final class ColorLift {
    private ColorLift(){}
    private static boolean match(int a,int b,int tolerance){
        if((b>>>24)==0)return false;
        int red=((a>>16)&255)-((b>>16)&255);
        int green=((a>>8)&255)-((b>>8)&255);
        int blue=(a&255)-(b&255);
        return 2*red*red+3*green*green+blue*blue<=6*tolerance*tolerance;
    }
    public static int[] cut(int[] pixels,int w,int h,int[] seeds,int tolerance){
        if(w<1||h<1||(long)w*h!=pixels.length||tolerance<0||tolerance>120||seeds.length>16)
            throw new IllegalArgumentException("Invalid background selection");
        int[] result=pixels.clone();
        BitSet seen=new BitSet(result.length);
        int[] stack=new int[result.length];
        for(int seed:seeds){
            if(seed<0||seed>=result.length)throw new IllegalArgumentException("Tap outside photo");
            int color=pixels[seed];
            if((color>>>24)==0)continue;
            seen.clear();seen.set(seed);stack[0]=seed;int n=1;
            while(n>0){
                int i=stack[--n];
                if(!match(color,pixels[i],tolerance))continue;
                result[i]=0;
                int x=i%w;
                if(x>0&&!seen.get(i-1)){seen.set(i-1);stack[n++]=i-1;}
                if(x<w-1&&!seen.get(i+1)){seen.set(i+1);stack[n++]=i+1;}
                if(i>=w&&!seen.get(i-w)){seen.set(i-w);stack[n++]=i-w;}
                if(i<result.length-w&&!seen.get(i+w)){seen.set(i+w);stack[n++]=i+w;}
            }
        }
        return result;
    }
}
