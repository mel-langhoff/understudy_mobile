package art.understudyitstechnically.mobile;

import static java.lang.Math.*;

final class Apprentice {
    // Input is the aligned original and the selected style. Keep shade on
    // the dark side of a contour to avoid outlining both sides of every edge.
    static int[] finish(int[] photo,int[] art,int w,int h,int cut,int profile,int[] model){
        if(photo.length!=w*h || art.length!=w*h || w<1 || h<1)throw new IllegalArgumentException();
        int[] out=Wardrobe.ink(art,w,h,cut,model);
        if(profile!=0 && model==null){
            int[] tone=new int[art.length];
            for(int i=0;i<tone.length;i++) tone[i]=(photo[i]>>>24)<64?255:PrintEngine.luminance(photo[i]);
            int[] sums=PrintEngine.integral(tone,w,h);
            int radius=max(2,min(w,h)/75);
            for(int i=0;i<tone.length;i++){
                int x=i%w,y=i/w;
                int local=PrintEngine.mean(sums,w,h,x,y,radius);
                int soft=PrintEngine.mean(sums,w,h,x,y,1);
                int v=(tone[i]+soft)/2;
                int texture=profile==1?22:12;
                boolean edge=local-v>texture+(128-cut)/6;
                boolean shadow=(v+PrintEngine.luminance(art[i])*2)/3<cut*(profile==1?55:68)/100;
                boolean accent=out[i]==0xff000000 && local-v>5 && v<cut+40;
                out[i]=edge||shadow||accent?0xff000000:0xffffffff;
            }
            int[] copy=out.clone();
            for(int y=1;y<h-1;y++)for(int x=1;x<w-1;x++){
                int i=y*w+x,count=0;
                for(int j=-1;j<=1;j++)for(int k=-1;k<=1;k++)if(copy[i+j*w+k]!=-1)count++;
                if(count<=1)out[i]=-1;
                if(count>=8)out[i]=0xff000000;
            }
        }
        for(int i=0;i<out.length;i++)if((photo[i]>>>24)<64)out[i]=-1;
        return out;
    }
    // First 256 bins are paper, second 256 are ink.
    static int[] histogram(int[] art,int[] target,int w,int h){
        int[] bins=Wardrobe.mapInk(art,w,h,128,new int[256],true);
        int[] counts=new int[512];
        for(int i=0;i<bins.length;i++)counts[bins[i]+(PrintEngine.luminance(target[i])<128?256:0)]++;
        return counts;
    }
    static int[] train(int[][] rows){
        if(rows.length<2)throw new IllegalArgumentException("Approve two training photos first");
        double[] vote=new double[256];
        for(int[] row:rows){
            long n=0;
            for(int a:row)n+=a;
            if(n==0)throw new IllegalArgumentException();
            for(int i=0;i<256;i++)vote[i]+=(row[i+256]-row[i])/(double)n;
        }
        int[] lookup=new int[256];
        for(int i=0;i<256;i++)lookup[i]=vote[i]+(i<128?.0005:-.0005)>0?0:255;
        return lookup;
    }
    static int overlap(int[] held,int[] lut){
        long both=0,union=0;
        for(int i=0;i<256;i++){
            union+=held[i+256];
            if(lut==null?i<128:lut[i]==0){both+=held[i+256];union+=held[i];}
        }
        return (int)(100*both/max(1L,union));
    }
}
