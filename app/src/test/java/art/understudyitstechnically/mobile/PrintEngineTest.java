package art.understudyitstechnically.mobile;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;
public class PrintEngineTest {
    static int px(int v){return 0xff000000|(v<<16)|(v<<8)|v;}
    static int[] image(int...values){return Arrays.stream(values).map(PrintEngineTest::px).toArray();}
    @Test public void transparentBecomesWhite(){assertEquals(255,PrintEngine.luminance(0x00000000));assertTrue(PrintEngine.luminance(0x80000000)>125);}
    @Test public void thresholdsAndInversion(){
        assertArrayEquals(image(0,0,255,255),PrintEngine.render(image(0,127,128,255),4,1,PrintEngine.Mode.GLOBAL,128,0,100,0,false,false));
        assertArrayEquals(image(255,255,0,0),PrintEngine.render(image(0,127,128,255),4,1,PrintEngine.Mode.GLOBAL,128,0,100,0,false,true));
    }
    @Test public void allBinaryModesStayBinary(){
        int[] p=new int[30*30];for(int i=0;i<p.length;i++)p[i]=px(i%256);
        for(PrintEngine.Mode m:PrintEngine.Mode.values()){
            if(m==PrintEngine.Mode.GRAYSCALE)continue;
            for(int q:PrintEngine.render(p,30,30,m,128,10,125,1,true,false))assertTrue(q==px(0)||q==px(255));
        }
    }
    @Test public void blankWhiteDoesNotInventInk(){
        int[] p=new int[9];Arrays.fill(p,px(255));
        for(PrintEngine.Mode m: PrintEngine.Mode.values())
            assertArrayEquals(p,PrintEngine.render(p,3,3,m,128,0,100,0,true,false));
    }
    @Test public void growAndThin(){
        int[] p=new int[25];Arrays.fill(p,px(255));p[12]=px(0);
        int[] grown=PrintEngine.render(p,5,5,PrintEngine.Mode.GLOBAL,128,0,100,1,false,false);
        assertEquals(5,Arrays.stream(grown).filter(x->x==px(0)).count());
        int[] thinned=PrintEngine.render(p,5,5,PrintEngine.Mode.GLOBAL,128,0,100,-1,false,false);
        assertEquals(0,Arrays.stream(thinned).filter(x->x==px(0)).count());
    }
    @Test public void directorHasPolarityAndBlankSupport(){
        PrintEngine.Report r=PrintEngine.inspect(image(255,255,0,255),2,2,false);
        assertEquals(25,r.coverage,0);assertEquals(100,r.purity,0);assertEquals(25,r.bounds,0);assertFalse(r.blank);
        assertEquals(r.coverage,PrintEngine.inspect(image(0,0,255,0),2,2,true).coverage,0);
        assertTrue(PrintEngine.inspect(image(255),1,1,false).blank);
        assertTrue(PrintEngine.inspect(image(0),1,1,false).blank);
    }
    @Test public void printFitPreservesAspectAndMargins(){
        float[] fit=PrintEngine.fit(100,200,288,432,9);
        assertArrayEquals(new float[]{40.5f,9,247.5f,423},fit,.001f);
    }
    @Test(expected=IllegalArgumentException.class) public void invalidDimensions(){PrintEngine.inspect(new int[1],2,2,false);}
    @Test(expected=IllegalArgumentException.class) public void impossibleMargins(){PrintEngine.fit(10,10,10,10,5);}
    @Test public void whitePixelsStayWhiteWithAlpha(){
        assertArrayEquals(image(255),PrintEngine.render(new int[]{0},1,1,PrintEngine.Mode.GLOBAL,128,0,100,0,false,false));
    }
}
