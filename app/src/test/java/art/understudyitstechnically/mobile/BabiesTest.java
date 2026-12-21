package art.understudyitstechnically.mobile;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class BabiesTest {
    private int[] draw(int[] p,int w,int id,boolean inverse){
        return PrintEngine.render(p,w,p.length/w,PrintEngine.Mode.GLOBAL,128,0,100,0,true,inverse,32,7,id);
    }
    @Test public void namesAndSearch(){
        Set<String> names=new HashSet<>(),files=new HashSet<>();
        for(StyleBook s:StyleBook.ALL)names.add(s.name);
        int id=0;
        for(Babies.Technique t:Babies.ALL){
            assertEquals(++id,t.number);
            assertTrue(t.matches(t.code()));
            assertTrue(t.matches(t.name));
            assertTrue(names.add(t.name));
            assertTrue(files.add(t.filename()));
        }
        assertEquals(57,id);
        assertEquals(114,names.size());
        assertTrue(Babies.ALL.get(50).matches("Nouveau"));
    }
    @Test public void boundaries(){
        for(int w:new int[]{1,3,9,37,184})for(int h:new int[]{1,4,13,159}){
            int[] p=new int[w*h];Arrays.fill(p,0xff555555);
            for(int id=1;id<=57;id++)assertEquals(p.length,draw(p,w,id,false).length);
        }
    }
    @Test public void clearAndWhite(){
        int[] p=new int[32*61];
        for(int i=0;i<p.length;i++)p[i]=i%2==0?0x00ff0000:0xffffffff;
        for(int id=1;id<=57;id++)for(int c:draw(p,32,id,false))assertEquals(-1,c);
    }
    @Test public void uniqueRepeatableBinaryPlates(){
        Set<Integer> hashes=new HashSet<>();
        int[] p=new Random(57).ints(204*286).map(i->i|0xff000000).toArray(),copy=p.clone();
        for(int id=1;id<=57;id++){
            int[] first=draw(p,204,id,false),second=draw(p,204,id,true);
            assertArrayEquals(first,draw(p,204,id,false));
            assertTrue(hashes.add(Arrays.hashCode(first)));
            int count=0;
            for(int i=0;i<p.length;i++){
                assertTrue(first[i]==-1||first[i]==0xff000000);
                assertEquals(first[i]^0xffffff,second[i]);
                if(first[i]!=-1)count++;
            }
            if(count==0||count==p.length)throw new AssertionError("Empty or solid "+id);
        }
        assertArrayEquals(p,copy);
    }
    @Test(expected=IllegalArgumentException.class) public void rejectUnknown(){draw(new int[]{-1},1,58,false);}
    @Test public void originalModesUnchanged(){
        int[] p={-1,0,0xff331122,0xff776655};
        for(PrintEngine.Mode m:PrintEngine.Mode.values())assertArrayEquals(
            PrintEngine.render(p,2,2,m,128,0,100,0,true,false),
            PrintEngine.render(p,2,2,m,128,0,100,0,true,false,32,7,0));
    }
}
