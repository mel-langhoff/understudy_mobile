package art.understudyitstechnically.mobile;

import java.util.*;
import static art.understudyitstechnically.mobile.PrintEngine.Mode;

/** Stable display order shared by the device, exports and the JVM proof renderer. */
public final class StyleBook {
    public final int number, threshold, contrast, shadow, scale, cleanup, thickness;
    public final String name,family,caption;
    public final Mode mode;
    public final boolean smooth;
    private StyleBook(int number,String name,String family,String caption,Mode mode,int threshold,int contrast,
                      int shadow,int scale,int cleanup,int thickness,boolean smooth){
        this.number=number;this.name=name;this.family=family;this.caption=caption;this.mode=mode;
        this.threshold=threshold;this.contrast=contrast;this.shadow=shadow;this.scale=scale;
        this.cleanup=cleanup;this.thickness=thickness;this.smooth=smooth;
    }
    private static void classic(List<StyleBook> all,String name,String caption,Mode mode,int threshold,int contrast,int thickness,boolean smooth){
        all.add(new StyleBook(all.size()+1,name,"Classics",caption,mode,threshold,contrast,32,7,0,thickness,smooth));
    }
    public static final List<StyleBook> ALL=library();
    private static List<StyleBook> library(){
        List<StyleBook> all=new ArrayList<>();
        classic(all,"StrokeNet","Learned edges and shadows",Mode.STROKENET,128,100,0,true);
        classic(all,"Fine engraving","Fine contours and selective shadows",Mode.HYBRID,128,110,0,true);
        classic(all,"Bold silhouette","Solid black and white shapes",Mode.GLOBAL,135,150,1,true);
        classic(all,"Open sketch","Light, clean contours",Mode.CONTOUR,125,125,0,true);
        classic(all,"Local detail","Reveal detail in mixed lighting",Mode.ADAPTIVE,140,120,0,true);
        classic(all,"Dot screen","Regular dot screen",Mode.STIPPLE,128,120,0,false);
        classic(all,"Tone study","Grayscale study",Mode.GRAYSCALE,128,135,0,false);
        for(Banjo r:Banjo.catalog()){
            String caption;
            switch(r.mode){
                case PORTRAIT: caption="Contours and shadows";break;
                case WOODCUT: caption="Carved shapes";break;
                case DRYPOINT: caption="Etched edges";break;
                case HALFTONE: caption="Printed dots";break;
                default: caption="Scattered stippling";
            }
            all.add(new StyleBook(all.size()+1,r.name,r.family,caption,r.mode,r.threshold,r.contrast,r.shadow,r.scale,r.cleanup,0,r.smooth));
        }
        return Collections.unmodifiableList(all);
    }
    public String filename(){return String.format(Locale.ROOT,"%02d-%s.png",number,name.replace(' ','-'));}
    public boolean matches(String text){
        String q=text.trim().toLowerCase(Locale.ROOT);
        String fields=(filename()+" "+name+" "+caption+" "+family+" "+mode.name()).toLowerCase(Locale.ROOT);
        for(String term:q.split("\\s+"))if(!fields.contains(term))return false;
        return true;
    }
}
