package art.understudyitstechnically.mobile;
import org.junit.Test;
import java.util.Arrays;
public class ApprenticeTest {
    @Test public void ink(){
        int[] src=new int[81];Arrays.fill(src,-1);
        src[0]=0;src[40]=src[41]=0xff000000;
        for(int mode=0;mode<3;mode++){
            int[] out=Apprentice.finish(src,src,9,9,128,mode,null);
            if(out[0]!=-1||out[40]!=0xff000000||out[80]!=-1)throw new AssertionError();
            for(int p:out)if(p!=-1&&p!=0xff000000)throw new AssertionError();
        }
        int[] row=Apprentice.histogram(src,src,9,9);
        if(Arrays.stream(row).sum()!=81)throw new AssertionError();
        int[] example=new int[512];example[456]=42;
        int[] model=Apprentice.train(new int[][]{example,example});
        if(model[200]!=0||model[201]!=255||Apprentice.overlap(example,model)!=100||Apprentice.overlap(example,null)!=0)throw new AssertionError();
        try{Apprentice.train(new int[][]{row});throw new AssertionError();}catch(IllegalArgumentException expected){}
    }
    public static void main(String[] args){new ApprenticeTest().ink();}
}
