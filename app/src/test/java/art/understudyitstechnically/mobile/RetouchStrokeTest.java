package art.understudyitstechnically.mobile;
import org.junit.Test;
import static org.junit.Assert.*;
public class RetouchStrokeTest {
    @Test public void immutableAndEquivalent(){
        int[] p={0,10000,1234,5678};
        RetouchStroke a=new RetouchStroke(true,50,p);p[0]=9;
        a.points()[0]=8;
        assertEquals(0,a.x(0));assertTrue(a.equals(new RetouchStroke(true,50,new int[]{0,10000,1234,5678})));
        assertEquals(2,a.count());
    }
    @Test public void inkInversion(){
        RetouchStroke a=new RetouchStroke(true,80,new int[]{5000,5000});
        RetouchStroke b=new RetouchStroke(false,80,new int[]{5000,5000});
        assertEquals(0xff000000,a.color(false));assertEquals(0xffffffff,a.color(true));
        assertEquals(0xffffffff,b.color(false));assertEquals(0xff000000,b.color(true));
    }
    @Test public void brushScale(){RetouchStroke s=new RetouchStroke(true,200,new int[]{10000,10000});
        assertEquals(20,s.diameter(1000,2000),.001);assertEquals(999,s.px(0,1000),.001);
    }
    @Test public void aspectAndLetterbox(){
        RetouchStroke.Viewport v=new RetouchStroke.Viewport(300,400,400,200,1,100,100);
        assertEquals(125,v.top,.001);assertEquals(0,v.left,.001);
        assertFalse(v.contains(150,124));assertTrue(v.contains(150,200));
        assertEquals(5000,v.normalizedX(150));assertEquals(5000,v.normalizedY(200));
    }
    @Test public void panLimitsAndRoundtrip(){
        RetouchStroke.Viewport v=new RetouchStroke.Viewport(300,400,400,200,4,999,-999);
        assertEquals(450,v.panX,.001);assertEquals(-100,v.panY,.001);
        for(int n:new int[]{0,1234,5000,10000}){
            assertEquals(n,v.normalizedX(v.viewX(n)));assertEquals(n,v.normalizedY(v.viewY(n)));
        }
        assertEquals(0,v.normalizedX(-1e5f));assertEquals(10000,v.normalizedY(1e5f));
    }
    @Test(expected=IllegalArgumentException.class)public void rejectsOutside(){new RetouchStroke(true,80,new int[]{-1,0});}
    @Test(expected=IllegalArgumentException.class)public void rejectsMalformedPoints(){new RetouchStroke(true,80,new int[]{0,1,2});}
    @Test(expected=IllegalArgumentException.class)public void rejectsOversizedBrush(){new RetouchStroke(true,1501,new int[]{0,0});}
}
