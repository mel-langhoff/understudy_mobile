package art.understudyitstechnically.mobile;
import org.junit.Test;
public class RegionTest {
    @Test public void region(){
        for(int k=0;k<5;k++){
            int[] p=new int[99];
            for(int i=0;i<p.length;i++)p[i]=i%7<3?-1:0xff000000;
            int[] copy=p.clone();
            Region.apply(p,11,1,2,10,8,k);
            for(int i=0;i<p.length;i++){
                if((i%11<1||i%11>=10||i/11<2||i/11>=8)&&p[i]!=copy[i])throw new AssertionError();
                System.out.print(p[i]==-1?"0":"1");
            }
            System.out.println();
        }
        try{Region.apply(new int[9],3,1,1,1,2,0);throw new AssertionError();}
        catch(IllegalArgumentException expected){}
    }
    public static void main(String[] a){new RegionTest().region();}
}
