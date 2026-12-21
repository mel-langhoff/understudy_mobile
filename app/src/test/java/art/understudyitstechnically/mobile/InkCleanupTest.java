package art.understudyitstechnically.mobile;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;
public class InkCleanupTest{
    private final int b=0xff000000,w=0xffffffff;
    @Test public void singleSpeck(){int[] p={b,w,w,b,b};assertEquals(1,InkCleanup.clean(p,5,1,1,false));assertArrayEquals(new int[]{w,w,w,b,b},p);}
    @Test public void keepsDiagonals(){int[] p={b,w,w,w,b,w,w,w,b};assertEquals(0,InkCleanup.clean(p,3,3,2,false));}
    @Test public void rowsDoNotWrap(){int[] p={w,w,w,b,b,w,w,w};assertEquals(2,InkCleanup.clean(p,4,2,1,false));}
    @Test public void reversed(){int[] p={b,w,b,b,w,w};assertEquals(1,InkCleanup.clean(p,6,1,1,true));assertEquals(b,p[1]);}
    @Test public void disabled(){int[] p={b};assertEquals(0,InkCleanup.clean(p,1,1,0,false));assertEquals(b,p[0]);}
    @Test public void largeRegionIterative(){int[] p=new int[500000];Arrays.fill(p,b);assertEquals(0,InkCleanup.clean(p,1000,500,64,false));}
    @Test public void dpi(){assertEquals(300,InkCleanup.effectiveDpi(1200,1800,4,6,0),.01);}
    @Test public void wideArt(){assertEquals(400,InkCleanup.effectiveDpi(1600,400,4,6,0),.01);}
    @Test public void highThresholdWhite(){for(PrintEngine.Mode m:PrintEngine.Mode.values())assertEquals(w,PrintEngine.render(new int[]{w},1,1,m,255,0,100,0,false,false)[0]);}
    @Test public void noInkInTransparentArea(){for(PrintEngine.Mode m:PrintEngine.Mode.values())assertEquals(w,PrintEngine.render(new int[]{0,b},2,1,m,250,-100,25,2,true,false)[0]);}
    @Test(expected=IllegalArgumentException.class) public void rejectInvalid(){InkCleanup.clean(new int[1],3,4,1,false);}
}
