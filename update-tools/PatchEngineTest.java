import fr.sam.gptweb.updater.PatchEngine;
import java.io.*;
import java.security.*;
import java.util.HexFormat;
public final class PatchEngineTest {
    static String sha(File f)throws Exception{
        MessageDigest dig=MessageDigest.getInstance("SHA-256");
        try(InputStream s=new FileInputStream(f)){
            byte[] b=new byte[1048576];int n;while((n=s.read(b))!=-1)dig.update(b,0,n);
        }
        return HexFormat.of().formatHex(dig.digest());
    }
    public static void main(String[] args)throws Exception{
        File old=new File(args[0]),patch=new File(args[1]),output=new File(args[2]);
        try(InputStream s=new FileInputStream(patch)){PatchEngine.apply(old,s,output);}
        String expected="30118383d92d9a427bf39f03f39770a20d1b9fd1a052f18926825a30ab0a5deb";
        if(!sha(output).equals(expected))throw new AssertionError("APK content mismatch");
        if(output.length()!=211197248L)throw new AssertionError("APK size mismatch");
        if(!output.delete())throw new AssertionError("cannot clean output");
        boolean rejected=false;
        try(InputStream s=new FileInputStream(patch)){
            PatchEngine.apply(new File(args[3]),s,output);
        }catch(IOException ex){rejected=true;}
        if(!rejected)throw new AssertionError("mismatch 0.4.8 was accepted");
        System.out.println("PATCH_ENGINE_JAVA_PASS=2");
    }
}
