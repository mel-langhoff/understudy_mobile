package art.understudyitstechnically.mobile;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public class PaneEditTest {
    private final int b=0xff000000,w=0xffffffff;
    private PanePlan sample(){return new PanePlan(2,2,new int[]{b,b,w,b},new int[]{b,w,b,b},false,2,false,false);}
    @Test public void moveTopRowOnly(){
        PanePlan p=sample();
        PaneEdit m=new PaneEdit(10000,5000,0,0,0,2);
        assertEquals(1,p.affected(m));
        PanePlan q=p.edited(Arrays.asList(m));
        assertArrayEquals(new int[]{2,1},p.totals);
        assertArrayEquals(new int[]{1,2},q.totals);
        assertArrayEquals(new int[]{b,b,w,w},q.render(2));
        assertEquals(0,q.affected(m));
    }
    @Test public void replayOrderAndSource(){
        PaneEdit a=new PaneEdit(0,0,10000,10000,1,2),c=new PaneEdit(0,0,5000,5000,2,1);
        assertArrayEquals(new int[]{1,2},sample().edited(Arrays.asList(a,c)).totals);
        assertArrayEquals(new int[]{0,3},sample().edited(Arrays.asList(c,a)).totals);
    }
    @Test public void singleCornerPixel(){
        assertEquals(1,sample().affected(new PaneEdit(9999,9999,10000,10000,0,2)));
        assertEquals(0,sample().affected(new PaneEdit(0,9999,1,10000,0,2)));
    }
    @Test public void rejectsBadInput(){
        for(int[] v:new int[][]{{-1,0,100,100,0,2},{0,0,0,1,0,1},{0,0,10,10,1,1},{0,0,10,10,0,3},{0,0,10,10,0,0}}){
            try{sample().affected(new PaneEdit(v[0],v[1],v[2],v[3],v[4],v[5]));throw new AssertionError();}
            catch(IllegalArgumentException expected){}
        }
    }
    @Test public void randomizedReconstruction(){
        Random random=new Random(57);
        for(int n=2;n<=10;n++)for(int flags=0;flags<8;flags++){
            int[] art=new int[31*37],photo=art.clone();
            for(int i=0;i<art.length;i++){art[i]=random.nextBoolean()?b:w;photo[i]=random.nextInt()|b;}
            boolean inverse=(flags&1)!=0;
            PanePlan p=new PanePlan(31,37,art,photo,inverse,n,(flags&2)!=0,(flags&4)!=0);
            List<PaneEdit> edits=new ArrayList<>();
            for(int k=0;k<24;k++)edits.add(new PaneEdit(random.nextInt(5000),random.nextInt(5000),
                5001+random.nextInt(5000),5001+random.nextInt(5000),0,1+random.nextInt(n)));
            PanePlan result=p.edited(edits);
            int[] hits=new int[art.length];
            for(int j=1;j<=n;j++){
                int[] page=result.render(j);int total=0;
                for(int i=0;i<art.length;i++)if(page[i]==b){hits[i]++;total++;}
                assertEquals(total,result.totals[j-1]);
            }
            for(int i=0;i<art.length;i++)assertEquals(art[i]==(inverse?w:b)?1:0,hits[i]);
        }
    }
}
