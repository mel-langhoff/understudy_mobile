package art.understudyitstechnically.mobile;

import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.util.zip.*;

public class CostumeTakeTest {
    private static byte[] png(){
        byte[] p=new byte[33];
        byte[] sig={(byte)137,80,78,71,13,10,26,10};
        System.arraycopy(sig,0,p,0,8);
        return p;
    }
    private static byte[] archive(String extra,boolean omit,boolean bad) throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(bytes)){
            for(String name:new String[]{"source.png","raw.png","art.png","take.json"}){
                if(omit&&name.equals("art.png"))continue;
                zip.putNextEntry(new ZipEntry(name));
                zip.write(name.endsWith("json")?"{}".getBytes():bad?new byte[33]:png());zip.closeEntry();
            }
            if(extra!=null){zip.putNextEntry(new ZipEntry(extra));zip.write(new byte[]{1});zip.closeEntry();}
        }
        return bytes.toByteArray();
    }
    @Test public void preservesArtworkBytes() throws Exception{
        CostumeTake take=CostumeTake.read(new ByteArrayInputStream(archive(null,false,false)));
        assertArrayEquals(png(),take.get("art.png"));
    }
    @Test public void refusesMissingArtwork() throws Exception{ reject(archive(null,true,false)); }
    @Test public void refusesNonPng() throws Exception{ reject(archive(null,false,true)); }
    @Test public void refusesTraversal() throws Exception{ reject(archive("../escape",false,false)); }
    @Test public void refusesUnexpectedEntry() throws Exception{ reject(archive("unknown.txt",false,false)); }
    private void reject(byte[] data) throws Exception{
        try{CostumeTake.read(new ByteArrayInputStream(data));fail("Expected IOException");}
        catch(IOException expected){}
    }
}
