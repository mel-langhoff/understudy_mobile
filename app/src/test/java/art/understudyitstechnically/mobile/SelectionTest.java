package art.understudyitstechnically.mobile;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public class SelectionTest {
    private final int b=0xff000000,w=0xffffffff;
    private PanePlan grid(String... rows){
        int width=rows[0].length();
        int[] art=new int[width*rows.length];
        for(int i=0;i<art.length;i++)art[i]=rows[i/width].charAt(i%width)=='#'?b:w;
        return new PanePlan(width,rows.length,art,art,false,2,false,false);
    }
    private PaneEdit island(int x,int y){return new PaneEdit(PaneEdit.Tool.ISLAND,new int[]{x,y},0,1);}
    private PaneEdit lasso(int... xy){return new PaneEdit(PaneEdit.Tool.LASSO,xy,0,1);}
    @Test public void islandDiagonalAndGap(){
        PanePlan p=grid("#..#",".#.#","...#");
        assertEquals(2,p.affected(island(0,0)));
        assertEquals(3,p.affected(island(10000,10000)));
        assertEquals(0,p.affected(island(5000,10000)));
        assertArrayEquals(new int[]{2,3},p.edited(Arrays.asList(island(0,0))).totals);
    }
    @Test public void sourcePaneLimitsIsland(){
        PanePlan p=new PanePlan(3,1,new int[]{b,b,b},new int[]{b,w,b},false,2,false,false);
        assertEquals(1,p.affected(new PaneEdit(PaneEdit.Tool.ISLAND,new int[]{0,0},1,2)));
        assertEquals(2,p.affected(new PaneEdit(PaneEdit.Tool.ISLAND,new int[]{0,0},0,2)));
    }
    @Test public void largeSolidRegion(){
        int[] pixels=new int[1024*1024];Arrays.fill(pixels,b);
        PanePlan p=new PanePlan(1024,1024,pixels,pixels,false,2,false,false);
        assertEquals(pixels.length,p.affected(island(5000,5000)));
    }
    @Test public void concaveSelection(){
        PanePlan p=grid("####","####","####","####");
        PaneEdit e=lasso(0,0,10000,0,10000,5000,5000,5000,5000,10000,0,10000);
        assertEquals(12,p.affected(e));
        assertArrayEquals(new int[]{b,b,b,b,b,b,b,b,b,b,w,w,b,b,w,w},p.edited(Arrays.asList(e)).render(1));
    }
    @Test public void reverseWinding(){
        PanePlan p=grid("###",".##","##.");
        assertEquals(7,p.affected(lasso(0,0,0,10000,10000,10000,10000,0)));
        assertEquals(7,p.affected(lasso(0,0,10000,0,10000,10000,0,10000)));
    }
    @Test public void immutableCoordinates(){
        int[] points={0,0,10000,0,0,10000};
        PaneEdit e=lasso(points);
        points[0]=600;e.points()[0]=700;
        assertTrue(e.equals(lasso(0,0,10000,0,0,10000)));
    }
    @Test public void invalidShapes(){
        for(int[] points:new int[][]{{},{0,0,1,2},{1,2,3,4,5,6,7},{0,0,0,10,0,30},{-1,0,50,60,100,10},new int[258]}){
            try{lasso(points);throw new AssertionError();}catch(IllegalArgumentException expected){}
        }
    }
    @Test public void proofExactlyMatchesMovedPixels(){
        Random rng=new Random(1234);
        for(int pass=0;pass<150;pass++){
            int[] art=new int[19*23],photo=art.clone();
            for(int i=0;i<art.length;i++){
                art[i]=rng.nextBoolean()?b:w;photo[i]=b|rng.nextInt();
            }
            int panes=2+rng.nextInt(9);
            PanePlan p=new PanePlan(19,23,art,photo,pass%2==0,panes,pass%3==0,pass%5==0);
            int[] coords=new int[pass%2==0?2:6+2*rng.nextInt(12)];
            for(int k=0;k<coords.length;k++)coords[k]=rng.nextInt(10001);
            int target=1+rng.nextInt(panes);
            int source=rng.nextInt(panes+1);
            if(source==target)source=0;
            PaneEdit m=new PaneEdit(coords.length==2?PaneEdit.Tool.ISLAND:PaneEdit.Tool.LASSO,coords,source,target);
            PanePlan.Proof proof=p.proof(m);
            int[] before=p.render(0),after=p.edited(Arrays.asList(m)).render(0);
            int n=0;
            for(int i=0;i<before.length;i++){
                boolean changed=before[i]!=after[i];
                assertTrue(changed==(proof.pixels[i]==0xffff0088));
                if(changed){
                    assertTrue(before[i]!=w);
                    assertEquals(p.colorFor(target),after[i]);
                    if(source!=0)assertEquals(p.colorFor(source),before[i]);
                    n++;
                }
            }
            assertEquals(n,proof.affected);
            assertEquals(n,p.affected(m));
        }
    }
}
