package art.understudyitstechnically.mobile
import org.junit.Test
import org.junit.Assert.assertEquals
class StencilTest {
 @Test fun black() = assertEquals(0, Stencil.tone(0,0,0,128,false))
 @Test fun white() = assertEquals(255, Stencil.tone(255,255,255,128,false))
 @Test fun inversion() = assertEquals(255, Stencil.tone(0,0,0,128,true))
 @Test fun boundary() = assertEquals(255, Stencil.tone(128,128,128,128,false))
}
