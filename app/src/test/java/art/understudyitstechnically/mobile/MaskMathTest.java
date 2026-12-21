package art.understudyitstechnically.mobile;
import org.junit.Test;
import static org.junit.Assert.*;
public class MaskMathTest{
    @Test public void channelsAndShape(){
        java.nio.FloatBuffer f=MaskMath.input(new int[]{0xffff0000,0xff0000ff});
        assertEquals(6,f.remaining());assertEquals((1-.485)/.229,f.get(0),.0001);
        assertEquals(-.485/.229,f.get(1),.0001);assertEquals((1-.406)/.225,f.get(5),.0001);
    }
    @Test public void blackInputStaysFinite(){java.nio.FloatBuffer f=MaskMath.input(new int[]{0xff000000});while(f.hasRemaining())assertTrue(Float.isFinite(f.get()));}
    @Test public void scalingMask(){assertArrayEquals(new int[]{0xff000000,0xff808080,0xffffffff},MaskMath.mask(new float[]{.25f,.5f,.75f}));}
    @Test public void alphaPreserved(){assertEquals(0x40010203,MaskMath.applyAlpha(0x80010203,128));assertEquals(0x00010203,MaskMath.applyAlpha(0xff010203,0));}
    @Test(expected=IllegalArgumentException.class) public void flatMaskRejected(){MaskMath.mask(new float[]{.5f,.5f});}
    @Test(expected=IllegalArgumentException.class) public void nanRejected(){MaskMath.mask(new float[]{Float.NaN,1});}
}
