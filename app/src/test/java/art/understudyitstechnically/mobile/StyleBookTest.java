package art.understudyitstechnically.mobile;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;
public class StyleBookTest {
    @Test public void idsAndFilenames(){
        Set<String> names=new HashSet<>(),files=new HashSet<>();
        int n=0;
        for(StyleBook s:StyleBook.ALL){
            assertEquals(++n,s.number);
            assertTrue(names.add(s.name));
            assertTrue(files.add(s.filename()));
            assertTrue(s.filename().matches("[0-9]{2}-[A-Za-z0-9-]+[.]png"));
        }
        assertEquals(57,n);
    }
    @Test public void families(){
        Map<String,Integer> totals=new HashMap<>();
        for(StyleBook s:StyleBook.ALL)totals.merge(s.family,1,Integer::sum);
        assertEquals(6,totals.size());
        for(String f:totals.keySet())assertEquals(f.equals("Classics")?7:10,totals.get(f).intValue());
    }
    @Test public void searches(){
        assertTrue(StyleBook.ALL.get(8).matches(" DOOR   portrait "));
        assertTrue(StyleBook.ALL.get(8).matches("09"));
        assertFalse(StyleBook.ALL.get(8).matches("woodcut"));
        assertTrue(StyleBook.ALL.get(56).matches("57"));
    }
    @Test public void stableClassics(){
        assertEquals(1,StyleBook.ALL.get(2).thickness);
        assertTrue(StyleBook.ALL.get(6).mode==PrintEngine.Mode.GRAYSCALE);
        assertFalse(StyleBook.ALL.get(5).smooth);
        assertEquals(110,StyleBook.ALL.get(1).contrast);
    }
    @Test public void renderAll(){
        int[] src=new Random(12).ints(192*256).map(n->n|0xff000000).toArray();
        for(StyleBook r:StyleBook.ALL){
            int[] out=PrintEngine.render(src,192,256,r.mode,r.threshold,0,r.contrast,r.thickness,r.smooth,false,r.shadow,r.scale);
            assertEquals(src.length,out.length);
            for(int c:out)assertTrue(r.mode==PrintEngine.Mode.GRAYSCALE||c==-1||c==0xff000000);
        }
    }
}
