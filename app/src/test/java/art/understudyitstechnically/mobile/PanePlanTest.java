package art.understudyitstechnically.mobile;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class PanePlanTest {
    static final int B=0xff000000,W=0xffffffff;
    @Test public void reconstructEveryArrangement(){
        Random rng=new Random(47);
        for(int n=2;n<=10;n++)for(int flags=0;flags<8;flags++){
            boolean inv=(flags&1)>0;
            int[] a=new int[1333],p=new int[a.length];
            for(int i=0;i<a.length;i++){a[i]=rng.nextBoolean()?B:W;p[i]=rng.nextInt()|B;}
            PanePlan plan=new PanePlan(31,43,a,p,inv,n,(flags&2)>0,(flags&4)>0);
            int[] hits=new int[a.length];
            for(int j=1;j<=n;j++){
                int[] layer=plan.render(j);int count=0;
                for(int i=0;i<a.length;i++)if(layer[i]==B){hits[i]++;count++;}
                assertEquals(plan.totals[j-1],count);
            }
            for(int i=0;i<a.length;i++)assertEquals(a[i]==(inv?W:B)?1:0,hits[i]);
        }
    }
    @Test public void diagonalStrokeStaysTogether(){
        int[] a={B,W,W,B};
        assertEquals(1,new PanePlan(2,2,a,new int[]{B,B,B,W},false,10,true,false).active());
    }
    @Test public void reversedOrder(){
        int[] a={B,B,B,B};int[] p={B,0xff404040,0xff909090,W};
        PanePlan x=new PanePlan(4,1,a,p,false,4,false,false),y=new PanePlan(4,1,a,p,false,4,false,true);
        assertEquals(4,x.active());for(int i=1;i<=4;i++)assertArrayEquals(x.render(i),y.render(5-i));
    }
    @Test public void blank(){assertEquals(0,new PanePlan(1,1,new int[]{W},new int[]{B},false,10,true,false).active());}
    @Test public void stackBounds(){PanePlan p=new PanePlan(1,1,new int[]{B},new int[]{B},false,10,true,false);
        for(int i=-10;i<=10;i++)assertEquals(100,p.stack(10,10,i).length);}
    @Test(expected=IllegalArgumentException.class)public void wrongShape(){new PanePlan(2,2,new int[1],new int[1],false,10,false,false);}
    @Test(expected=IllegalArgumentException.class)public void invalidLayer(){new PanePlan(1,1,new int[1],new int[1],false,10,false,false).render(11);}
    @Test public void networkSeparatesBlackWhite(){
        assertTrue(StrokeNet.score(0,0,0,0,0)>0);
        assertTrue(StrokeNet.score(255,255,255,255,255)<0);
    }
    @Test public void networkThresholdMonotone(){
        int[] a=new int[1024];Random r=new Random(10);
        for(int i=0;i<a.length;i++)a[i]=r.nextInt()|B;
        int last=0;
        for(int t=0;t<256;t+=7){
            int[] o=PrintEngine.render(a,32,32,PrintEngine.Mode.STROKENET,t,0,100,0,true,false);
            int count=0;for(int v:o)if(v==B)count++;
            assertTrue(count>=last);last=count;
        }
    }
}
