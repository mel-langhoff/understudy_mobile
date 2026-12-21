package art.understudyitstechnically.mobile;

import java.util.Arrays;

/** Immutable stroke in finished-artwork coordinates. No Android dependency. */
public final class RetouchStroke {
    public static final int UNIT=10_000, MAX_POINTS=512, MAX_STROKES=100;
    public final boolean ink;
    public final int width;
    private final int[] xy;
    public RetouchStroke(boolean ink,int width,int[] xy) {
        if(width<10||width>1500||xy==null||xy.length<2||xy.length%2!=0||xy.length>2*MAX_POINTS)
            throw new IllegalArgumentException("Invalid touch-up stroke");
        for(int v:xy)if(v<0||v>UNIT)throw new IllegalArgumentException("Stroke outside artwork");
        this.ink=ink;this.width=width;this.xy=xy.clone();
    }
    public int[] points(){return xy.clone();}
    public int count(){return xy.length/2;}
    public int x(int i){return xy[2*i];}
    public int y(int i){return xy[2*i+1];}
    public float diameter(int w,int h){return Math.max(1f,Math.min(w,h)*width/(float)UNIT);}
    public float px(int i,int w){return x(i)*(Math.max(0,w-1)/(float)UNIT);}
    public float py(int i,int h){return y(i)*(Math.max(0,h-1)/(float)UNIT);}
    public int color(boolean inverted){return ink!=inverted?0xff000000:0xffffffff;}
    @Override public boolean equals(Object o){
        if(!(o instanceof RetouchStroke))return false;
        RetouchStroke s=(RetouchStroke)o;return ink==s.ink&&width==s.width&&Arrays.equals(xy,s.xy);
    }
    @Override public int hashCode(){return 31*(31*Boolean.hashCode(ink)+width)+Arrays.hashCode(xy);}

    /** Fit, zoom, pan and map touches without accidentally painting letterbox margins. */
    public static final class Viewport{
        public final float left,top,width,height,zoom,panX,panY;
        public Viewport(int viewW,int viewH,int imageW,int imageH,float zoom,float panX,float panY){
            if(viewW<1||viewH<1||imageW<1||imageH<1||!Float.isFinite(zoom)||!Float.isFinite(panX)||!Float.isFinite(panY))
                throw new IllegalArgumentException("Invalid viewport");
            this.zoom=Math.max(1,Math.min(8,zoom));
            float scale=Math.min(viewW/(float)imageW,viewH/(float)imageH)*this.zoom;
            width=imageW*scale;height=imageH*scale;
            float maxX=Math.max(0,(width-viewW)/2),maxY=Math.max(0,(height-viewH)/2);
            this.panX=Math.max(-maxX,Math.min(maxX,panX));this.panY=Math.max(-maxY,Math.min(maxY,panY));
            left=(viewW-width)/2+this.panX;top=(viewH-height)/2+this.panY;
        }
        public boolean contains(float x,float y){return x>=left&&x<=left+width&&y>=top&&y<=top+height;}
        public int normalizedX(float x){return normalized((x-left)/width);}
        public int normalizedY(float y){return normalized((y-top)/height);}
        private static int normalized(float n){return Math.max(0,Math.min(UNIT,Math.round(n*UNIT)));}
        public float viewX(int x){return left+width*x/UNIT;}
        public float viewY(int y){return top+height*y/UNIT;}
    }
}
