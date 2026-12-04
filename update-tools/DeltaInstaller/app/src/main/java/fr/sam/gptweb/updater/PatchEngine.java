package fr.sam.gptweb.updater;

import java.io.*;
import java.util.Arrays;
import java.security.MessageDigest;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipEntry;

/** Format GPTD2/1 ; ne déploie jamais de bytes non vérifiés. */
public final class PatchEngine {
    private static final byte[] MAGIC=new byte[]{'G','P','T','D','2',1};
    private PatchEngine(){}

    private static byte[] hash(File file) throws Exception {
        MessageDigest dig=MessageDigest.getInstance("SHA-256");
        try(InputStream f=new BufferedInputStream(new FileInputStream(file))){
            byte[] buf=new byte[65536];int n;
            while((n=f.read(buf))>=0)if(n>0)dig.update(buf,0,n);
        }
        return dig.digest();
    }
    private static long longLE(DataInputStream in) throws IOException {
        return Long.reverseBytes(in.readLong());
    }
    private static int intLE(DataInputStream in) throws IOException {
        return Integer.reverseBytes(in.readInt());
    }
    private static void transfer(InputStream input,OutputStream output,long remaining) throws IOException {
        byte[] buf=new byte[65536];
        while(remaining>0){
            int n=input.read(buf,0,(int)Math.min(buf.length,remaining));
            if(n<0)throw new EOFException("correctif tronqué");
            if(n==0)continue;
            output.write(buf,0,n);
            remaining-=n;
        }
    }
    public static void apply(File source,InputStream compressedPatch,File output) throws Exception {
        if(!source.isFile()||source.length()<=0)throw new IOException("APK source absent");
        if(output.getCanonicalPath().equals(source.getCanonicalPath()))
            throw new IOException("Le fichier source doit être conservé");
        if(output.exists()&&!output.delete())throw new IOException("Résultat précédent verrouillé");
        boolean ok=false;
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(compressedPatch));
            RandomAccessFile old=new RandomAccessFile(source,"r")){
            ZipEntry entry=zip.getNextEntry();
            if(entry==null||!"patch.bin".equals(entry.getName()))
                throw new IOException("Correctif non reconnu");
            DataInputStream in=new DataInputStream(zip);
            byte[] magic=new byte[6];in.readFully(magic);
            if(!Arrays.equals(magic,MAGIC))throw new IOException("Version du correctif inconnue");
            long oldSize=longLE(in),newSize=longLE(in);
            if(oldSize<1||newSize<1||newSize>800L*1024*1024)
                throw new IOException("Longueur APK incorrecte");
            byte[] oldHash=new byte[32],newHash=new byte[32];
            in.readFully(oldHash);in.readFully(newHash);
            if(old.length()!=oldSize||!Arrays.equals(hash(source),oldHash))
                throw new IOException("Version installée incompatible avec ce correctif");
            int count=intLE(in);
            if(count<=0||count>100000)throw new IOException("Nombre de blocs invalide");
            long written=0;
            try(OutputStream target=new BufferedOutputStream(new FileOutputStream(output))){
                byte[] tmp=new byte[65536];
                for(int n=0;n<count;n++){
                    int op=in.readUnsignedByte();
                    long offset=-1,length;
                    if(op=='C'){offset=longLE(in);length=longLE(in);}
                    else if(op=='L'){length=longLE(in);}
                    else throw new IOException("Instruction inconnue");
                    if(length<0||length>newSize-written ||
                        (op=='C' && (offset<0||offset>oldSize-length)))
                        throw new IOException("Correctif hors limites");
                    if(op=='L')transfer(in,target,length);
                    else{
                        old.seek(offset);
                        long left=length;
                        while(left>0){
                            int size=(int)Math.min(tmp.length,left);
                            old.readFully(tmp,0,size);
                            target.write(tmp,0,size);
                            left-=size;
                        }
                    }
                    written+=length;
                }
            }
            if(written!=newSize || in.read()!=-1)throw new IOException("Longueur corrigée invalide");
            zip.closeEntry();
            if(zip.getNextEntry()!=null)throw new IOException("Fichiers supplémentaires interdits");
            if(!Arrays.equals(hash(output),newHash))throw new IOException("SHA-256 incorrect");
            ok=true;
        }finally{
            if(!ok && output.exists())output.delete();
        }
    }
}
