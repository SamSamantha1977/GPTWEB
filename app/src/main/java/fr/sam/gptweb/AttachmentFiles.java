package fr.sam.gptweb;

import android.content.Context;
import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;
import java.io.*;
import java.util.UUID;

/** Adaptation des URI Android lisibles en fichiers physiques pour GeckoView. */
final class AttachmentFiles {
    private AttachmentFiles(){}

    static Uri stage(Context context,Uri source) throws IOException {
        ContentResolver resolver=context.getContentResolver();
        String name=null;
        try(Cursor cursor=resolver.query(source,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(cursor!=null && cursor.moveToFirst())name=cursor.getString(0);
        }catch(Exception ignored){}
        if(name==null || name.trim().isEmpty()){
            String mime=resolver.getType(source);
            String ext=mime==null?null:MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
            name="Attachment"+(ext==null?"":"."+ext);
        }
        try(InputStream input=resolver.openInputStream(source)){
            if(input==null)throw new IOException("flux absent");
            return Uri.fromFile(copy(input,new File(context.getCacheDir(),"gptweb-attachments"),name));
        }
    }

    static String safeName(String name){
        if(name==null)return "Attachment";
        String clean=name.replace('/','_').replace((char)92,'_');
        StringBuilder safe=new StringBuilder();
        for(int i=0;i<clean.length();i++){
            char ch=clean.charAt(i);
            safe.append(Character.isISOControl(ch)?'_':ch);
        }
        clean=safe.toString().trim();
        if(clean.isEmpty() || clean.equals(".") || clean.equals(".."))return "Attachment";
        return clean;
    }

    static File copy(InputStream input,File root,String name) throws IOException {
        if(!root.isDirectory() && !root.mkdirs())throw new IOException("cache indisponible");
        File dir=new File(root,UUID.randomUUID().toString());
        if(!dir.mkdir())throw new IOException("cache temporaire indisponible");
        File target=new File(dir,safeName(name));
        boolean success=false;
        try{
            try(OutputStream output=new FileOutputStream(target)){
                byte[] buffer=new byte[65536];
                int n;
                while((n=input.read(buffer))!=-1)output.write(buffer,0,n);
            }
            success=true;
            return target;
        }finally{
            if(!success){target.delete();dir.delete();}
        }
    }
}
