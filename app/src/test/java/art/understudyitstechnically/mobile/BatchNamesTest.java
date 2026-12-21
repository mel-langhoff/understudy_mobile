package art.understudyitstechnically.mobile;
import org.junit.Test;
import static org.junit.Assert.*;
public class BatchNamesTest{
    @Test public void pathCannotEscape(){String s=BatchNames.entry(0,"../../my image");assertFalse(s.contains("/"));assertTrue(s.startsWith("01-"));assertTrue(s.endsWith(".png"));}
    @Test public void duplicatesDistinct(){assertFalse(BatchNames.entry(0,"same").equals(BatchNames.entry(1,"same")));}
    @Test public void lengthBounded(){assertTrue(BatchNames.entry(29,"x".repeat(500)).length()<100);}
    @Test public void csvEscaping(){assertTrue(BatchNames.csv("a,\"b\"").equals("\"a,\"\"b\"\"\""));}
    @Test public void csvFormulaNeutralized(){assertTrue(BatchNames.csv("=1+2").equals("\"'=1+2\""));assertTrue(BatchNames.csv(" @a").startsWith("\"'"));}
    @Test(expected=IllegalArgumentException.class) public void rejectsInvalidIndex(){BatchNames.entry(30,"x");}
}
