package art.understudyitstechnically.mobile;

import java.util.Locale;

/** Unique flat ZIP entries and spreadsheet-safe CSV cells. */
public final class BatchNames{
    private BatchNames(){}
    public static String entry(int zeroBased,String source){
        if(zeroBased<0||zeroBased>=30)throw new IllegalArgumentException("Invalid batch number");
        String s=(source==null?"":source).replaceAll("[^A-Za-z0-9._ -]","_").trim();
        s=s.replaceAll("^[. ]+|[. ]+$","");
        if(s.isEmpty())s="photo";
        if(s.length()>72)s=s.substring(0,72);
        return String.format(Locale.ROOT,"%02d-%s-stencil.png",zeroBased+1,s);
    }
    public static String csv(String value){
        if(value==null)value="";
        String trimmed=value.trim();
        if(!trimmed.isEmpty()&&"=+-@".indexOf(trimmed.charAt(0))>=0)value="'"+value;
        // Always quote; doubling quotes is RFC 4180 escaping.
        return "\""+value.replace("\"","\"\"")+"\"";
    }
}
