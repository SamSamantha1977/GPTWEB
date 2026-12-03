package fr.sam.gptweb;

import android.content.Context;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Préférences GeckoView : supprimer uniquement les mises en cache HTTP sur disque.
 * Les cookies, bases d'identification, historique et IndexedDB restent dans le profil prive.
 */
final class GeckoStoragePolicy {
    private static final String CONFIG_NAME="GeckoCachePolicy.yaml";
    private static final String CONFIG=
        "prefs:\n"+
        "  browser.cache.disk.enable: false\n"+
        "  browser.cache.disk.capacity: 0\n";
    private GeckoStoragePolicy(){}

    static String prepare(Context context){
        File file=new File(context.getFilesDir(),CONFIG_NAME);
        byte[] expected=CONFIG.getBytes(StandardCharsets.UTF_8);
        try{
            if(file.exists()){
                if(file.length()!=expected.length)return null;
                byte[] found=new byte[expected.length];
                try(FileInputStream in=new FileInputStream(file)){
                    int offset=0;
                    while(offset<found.length){
                        int n=in.read(found,offset,found.length-offset);
                        if(n<0)return null;
                        offset+=n;
                    }
                    if(in.read()!=-1 || !Arrays.equals(found,expected))return null;
                }
            }else{
                try(FileOutputStream out=new FileOutputStream(file,false)){
                    out.write(expected);
                    out.flush();
                    out.getFD().sync();
                }
            }
            return file.getAbsolutePath();
        }catch(Exception exception){
            return null;
        }
    }
}
