package art.understudyitstechnically.mobile;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class StudioV2Test {
    private static final int b=0xff000000,w=0xffffffff;
    private static int[] sample(){
        int[] p=new int[317*256];
        Random rand=new Random(57);
        for(int i=0;i<p.length;i++){
            int x=i%317,y=i/317;
            int shade=(int)(x*.6+y*.1+27*Math.sin(x*.11)+25*Math.cos(y*.15)+rand.nextInt(11));
            if(x>122&&x<178&&y>85&&y<120)shade=30;
            p[i]=b|0x10101*Math.max(0,Math.min(255,shade));
        }
        return p;
    }
    private static int[] render(int[] p,Banjo r,boolean invert){
        return PrintEngine.render(p,317,256,r.mode,r.threshold,0,r.contrast,0,r.smooth,invert,r.shadow,r.scale);
    }
    @Test public void catalogDiversity(){
        Set<String> names=new HashSet<>();Set<Integer> hashes=new HashSet<>();
        int[] p=sample();
        for(Banjo r:Banjo.catalog()){
            assertTrue(names.add(r.name));
            int[] result=render(p,r,false);
            hashes.add(Arrays.hashCode(result));
            assertTrue(Arrays.stream(result).anyMatch(i->i==b));
            assertTrue(Arrays.stream(result).anyMatch(i->i==w));
        }
        assertEquals(50,names.size());assertEquals(50,hashes.size());
    }
    @Test public void repeatableDotPatterns(){
        int[] p=sample();
        for(Banjo r:Banjo.catalog())if(r.mode==PrintEngine.Mode.POINTILLISM||r.mode==PrintEngine.Mode.HALFTONE)
            assertArrayEquals(render(p,r,false),render(p,r,false));
    }
    @Test public void invertAllRecipes(){
        int[] p=sample(),copy=p.clone();
        for(Banjo r:Banjo.catalog()){
            int[] a=render(p,r,false),c=render(p,r,true);
            for(int i=0;i<a.length;i++)assertTrue(a[i]==w&&c[i]==b||a[i]==b&&c[i]==w);
        }
        assertArrayEquals(copy,p);
    }
    @Test public void portraitKeepsDarkFeatures(){
        int[] p=new int[81*81];Arrays.fill(p,0xffbbbbbb);
        for(int y=32;y<=43;y++)for(int x=30;x<52;x++)p[y*81+x]=0xff222222;
        p[36*81+40]=w;
        int[] result=PrintEngine.render(p,81,81,PrintEngine.Mode.PORTRAIT,128,0,100,0,false,false,32,8);
        assertEquals(w,result[0]);assertEquals(b,result[39*81+40]);assertEquals(w,result[36*81+40]);
    }
    @Test public void floodStopsAtBoundary(){
        int[] p={w,b,w,w,b,w,w,b,w};int[] copy=p.clone();
        assertArrayEquals(new int[]{0,b,w,0,b,w,0,b,w},ColorLift.cut(p,3,3,new int[]{0},20));
        assertArrayEquals(new int[]{0,b,0,0,b,0,0,b,0},ColorLift.cut(p,3,3,new int[]{2,0},20));
        assertArrayEquals(copy,p);
    }
    @Test public void floodDoesNotDrift(){
        int[] p={b,0xff0a0a0a,0xff141414,0xff1e1e1e};
        assertArrayEquals(new int[]{0,0,p[2],p[3]},ColorLift.cut(p,4,1,new int[]{0},10));
    }
    @Test public void floodIgnoresClear(){
        assertArrayEquals(new int[]{0,w},ColorLift.cut(new int[]{0,w},2,1,new int[]{0},100));
    }
    @Test public void floodNoWrapping(){
        assertArrayEquals(new int[]{b,0,w,b},ColorLift.cut(new int[]{b,w,w,b},2,2,new int[]{1},0));
    }
    @Test public void largeFlood(){
        int[] p=new int[1600*1600];Arrays.fill(p,w);
        assertEquals(0,Arrays.stream(ColorLift.cut(p,1600,1600,new int[]{1},0)).sum());
    }
    @Test(expected=IllegalArgumentException.class) public void floodBounds(){ColorLift.cut(new int[]{w},1,1,new int[]{1},0);}
    @Test public void transparentInk(){
        int[] p={w,b,0xff808080};
        StudioFilters.transparentInk(p,false,0x670064);
        assertArrayEquals(new int[]{0,0xff670064,0x7f670064},p);
        int[] inv={w,b};StudioFilters.transparentInk(inv,true,0xffffff);
        assertArrayEquals(new int[]{w,0},inv);
    }
    @Test public void tinyDimensions(){
        for(int width:new int[]{1,2,5,13})for(int height:new int[]{1,3,7,12}){
            int[] p=new int[width*height];Arrays.fill(p,w);
            for(Banjo r:Banjo.catalog())assertArrayEquals(p,PrintEngine.render(p,width,height,r.mode,r.threshold,0,r.contrast,0,r.smooth,false,r.shadow,r.scale));
        }
    }
}
