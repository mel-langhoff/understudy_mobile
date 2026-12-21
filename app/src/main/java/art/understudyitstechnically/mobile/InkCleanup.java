package art.understudyitstechnically.mobile;

/** Remove small 8-connected ink components without eroding thin connected contours. */
public final class InkCleanup {
    private InkCleanup() {}
    public static int clean(int[] pixels,int width,int height,int maxArea,boolean inverted){
        if(width<1||height<1||(long)width*height!=pixels.length||maxArea<0||maxArea>64)
            throw new IllegalArgumentException("Invalid cleanup settings");
        if(maxArea==0)return 0;
        int ink=inverted?0xffffffff:0xff000000;
        int paper=inverted?0xff000000:0xffffffff;
        boolean[] seen=new boolean[pixels.length];
        int[] queue=new int[pixels.length];
        int removed=0;
        for(int start=0;start<pixels.length;start++){
            if(seen[start]||pixels[start]!=ink)continue;
            int tail=1;
            queue[0]=start;seen[start]=true;
            for(int k=0;k<tail;k++){
                int i=queue[k],x=i%width,y=i/width;
                for(int yy=Math.max(0,y-1);yy<=Math.min(height-1,y+1);yy++)
                    for(int xx=Math.max(0,x-1);xx<=Math.min(width-1,x+1);xx++){
                        int j=yy*width+xx;
                        if(!seen[j]&&pixels[j]==ink){seen[j]=true;queue[tail++]=j;}
                    }
            }
            if(tail<=maxArea){
                for(int i=0;i<tail;i++)pixels[queue[i]]=paper;
                removed+=tail;
            }
        }
        return removed;
    }
    public static double effectiveDpi(int w,int h,float pageW,float pageH,float margin){
        float[] rect=PrintEngine.fit(w,h,pageW*72,pageH*72,margin*72);
        return Math.min(w*72.0/(rect[2]-rect[0]),h*72.0/(rect[3]-rect[1]));
    }
}
