package art.understudyitstechnically.mobile;
import org.junit.Test;
import static org.junit.Assert.*;

public class MaterialProofTest{
    @Test public void paperMatchesSurface(){
        for(MaterialProof.Material m:MaterialProof.Material.values())
            assertEquals(0xff000000|m.surface,MaterialProof.proofPixel(0xffffffff,false,m,100));
    }
    @Test public void fullInkMatchesMark(){
        for(MaterialProof.Material m:MaterialProof.Material.values())
            assertEquals(0xff000000|m.mark,MaterialProof.proofPixel(0xff000000,false,m,100));
    }
    @Test public void invertEquivalent(){
        for(MaterialProof.Material m:MaterialProof.Material.values())
            assertEquals(MaterialProof.proofPixel(0xff242424,false,m,85),MaterialProof.proofPixel(0xffdbdbdb,true,m,85));
    }
    @Test public void zeroContrastReturnsSurface(){assertEquals(0xff000000|MaterialProof.Material.WALNUT.surface,MaterialProof.proofPixel(0xff000000,false,MaterialProof.Material.WALNUT,0));}
    @Test public void transparentIsPaper(){assertEquals(0xff000000|MaterialProof.Material.RUBY.surface,MaterialProof.proofPixel(0x00000000,false,MaterialProof.Material.RUBY,100));}
    @Test public void inputUnchanged(){
        int[] in={0xff000000,0xffffffff};
        int[] out=MaterialProof.proof(in,false,MaterialProof.Material.RUBY,100);
        assertArrayEquals(new int[]{0xff000000,0xffffffff},in);assertFalse(in==out);
    }
    @Test(expected=IllegalArgumentException.class)public void invalidStrength(){MaterialProof.proofPixel(0,false,MaterialProof.Material.MAPLE,101);}
}
