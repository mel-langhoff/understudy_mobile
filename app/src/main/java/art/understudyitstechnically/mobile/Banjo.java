package art.understudyitstechnically.mobile;

import java.util.*;
import static art.understudyitstechnically.mobile.PrintEngine.Mode;

/** Ten starting recipes in each of the five print families. */
public final class Banjo {
    public final String name,family;
    public final Mode mode;
    public final int threshold,contrast,shadow,scale,cleanup;
    public final boolean smooth;
    private Banjo(String family,String name,Mode mode,int[] v){
        this.family=family;this.name=name;this.mode=mode;
        threshold=v[0];contrast=v[1];shadow=v[2];scale=v[3];cleanup=v[4];smooth=v[5]==1;
    }
    private static void add(List<Banjo> list,String family,Mode mode,String names,int[][] settings){
        String[] titles=names.split("/");
        for(int i=0;i<titles.length;i++)list.add(new Banjo(family,titles[i],mode,settings[i]));
    }
    public static List<Banjo> catalog(){
        List<Banjo> list=new ArrayList<>();
        add(list,"Portrait",Mode.PORTRAIT,"Soft light/Stage door/Close-up/Velvet shadow/Backlight/High key/Whiskers/Crown jewels/Matinee/Noir",new int[][]{
            {101,95,24,7,8,1},{149,105,30,10,4,1},{147,100,20,4,3,1},{116,112,47,9,12,1},{162,94,15,10,5,1},
            {92,110,12,8,3,1},{159,110,22,3,1,0},{139,125,29,6,4,1},{122,105,37,12,11,1},{103,140,52,10,16,1}});
        add(list,"Woodcut",Mode.WOODCUT,"Basswood/Walnut/Letterpress/Black cherry/Linocut/Broadside/Block poster/Relief/Oak grain/Midnight",new int[][]{
            {78,111,20,10,12,1},{144,120,50,12,18,1},{103,145,34,5,6,0},{117,125,42,8,8,1},{100,119,35,16,24,1},
            {134,135,49,18,28,1},{163,155,54,22,36,1},{97,100,22,14,12,1},{155,105,30,4,2,0},{178,139,60,9,7,1}});
        add(list,"Drypoint",Mode.DRYPOINT,"Hairline/Etched frost/Filigree/Glass pen/Graphite/Field sketch/Chisel/Silverpoint/Charcoal/Incision",new int[][]{
            {105,105,5,3,1,0},{142,110,10,5,2,1},{169,120,12,4,2,0},{119,119,22,7,6,1},{133,90,20,10,4,1},
            {148,105,33,8,5,1},{94,149,51,13,12,1},{75,96,0,6,2,1},{168,122,50,14,8,1},{126,135,38,16,12,1}});
        add(list,"Halftone",Mode.HALFTONE,"Newsprint/Marquee/Pop print/Ben Day/Pin dots/Offset/Disco/Spotlight/Screen test/Billboard",new int[][]{
            {127,112,44,6,0,1},{160,135,42,15,0,1},{133,158,62,11,0,1},{100,120,38,13,0,1},{119,101,33,3,0,0},
            {170,126,56,8,0,1},{153,147,70,19,0,1},{88,139,25,10,0,1},{125,108,74,7,0,1},{148,129,45,24,0,1}});
        add(list,"Pointillism",Mode.POINTILLISM,"Stardust/Embers/Porcelain/Sugar glass/Champagne/Snowfall/Constellation/Pebbles/Sandblast/Confetti",new int[][]{
            {97,120,16,4,0,1},{158,110,43,7,0,1},{111,145,31,6,0,1},{147,98,33,5,0,1},{123,114,63,9,0,1},
            {93,93,57,11,0,1},{79,128,24,13,0,1},{182,121,80,16,0,1},{157,115,60,3,0,0},{126,135,75,21,0,1}});
        return Collections.unmodifiableList(list);
    }
}
