package fr.sam.gptweb;

import android.content.Context;
import android.content.ContentResolver;
import android.content.res.AssetManager;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.database.Cursor;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

/** Provisionnement SAF idempotent : aucun droit tous fichiers, aucun effacement. */
final class PublicScaffold {
    private static final String APP_FOLDER="GPTWEB";
    private PublicScaffold(){}

    static Uri initialUri(Context context){
        StorageManager manager=(StorageManager)context.getSystemService(Context.STORAGE_SERVICE);
        if(manager==null)return null;
        for(StorageVolume vol:manager.getStorageVolumes()){
            if(vol.isRemovable() && "mounted".equals(vol.getState()) && vol.getUuid()!=null)
                return DocumentsContract.buildDocumentUri(
                    "com.android.externalstorage.documents",vol.getUuid()+":Apps");
        }
        return DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents","primary:Apps");
    }

    static boolean allowSelection(Context context,String id){
        if(SetupPathRules.folderType(id)==0)return false;
        String volume=SetupPathRules.volume(id);
        StorageManager manager=(StorageManager)context.getSystemService(Context.STORAGE_SERVICE);
        if(manager==null)return false;
        boolean externalMounted=false;
        boolean actual=false;
        for(StorageVolume sv:manager.getStorageVolumes()){
            if(!"mounted".equals(sv.getState()))continue;
            if(sv.isRemovable() && sv.getUuid()!=null){
                externalMounted=true;
                if(volume.equalsIgnoreCase(sv.getUuid()))actual=true;
            }
        }
        if(externalMounted)return actual;
        return "primary".equalsIgnoreCase(volume);
    }

    private static Uri doc(Uri tree,String id){
        return DocumentsContract.buildDocumentUriUsingTree(tree,id);
    }
    private static Uri find(Context context,Uri tree,Uri parent,String name){
        ContentResolver resolver=context.getContentResolver();
        Uri list=DocumentsContract.buildChildDocumentsUriUsingTree(
            tree,DocumentsContract.getDocumentId(parent));
        String[] cols={DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                       DocumentsContract.Document.COLUMN_DISPLAY_NAME};
        try(Cursor c=resolver.query(list,cols,null,null,null)){
            if(c==null)return null;
            while(c.moveToNext()){
                if(name.equalsIgnoreCase(c.getString(1)))
                    return doc(tree,c.getString(0));
            }
        }
        return null;
    }
    private static Uri selectedRoot(Uri tree){
        return doc(tree,DocumentsContract.getTreeDocumentId(tree));
    }
    static Uri targetRoot(Context context,Uri tree){
        if(tree==null)return null;
        int kind=SetupPathRules.folderType(DocumentsContract.getTreeDocumentId(tree));
        if(kind==2)return selectedRoot(tree);
        if(kind==1)return find(context,tree,selectedRoot(tree),APP_FOLDER);
        return null;
    }
    private static Uri ensureDir(Context context,Uri tree,Uri parent,String name) throws Exception {
        Uri found=find(context,tree,parent,name);
        if(found!=null){
            String mime=context.getContentResolver().getType(found);
            if(!DocumentsContract.Document.MIME_TYPE_DIR.equals(mime))
                throw new IOException("Un fichier remplace le dossier "+name);
            return found;
        }
        Uri created=DocumentsContract.createDocument(context.getContentResolver(),parent,
            DocumentsContract.Document.MIME_TYPE_DIR,name);
        if(created==null)throw new IOException("Impossible de creer "+name);
        return created;
    }
    private static void ensureAsset(Context context,Uri tree,Uri parent,
                                    String filename,String asset) throws Exception {
        if(find(context,tree,parent,filename)!=null)return;
        ContentResolver resolver=context.getContentResolver();
        Uri created=DocumentsContract.createDocument(resolver,parent,
                filename.toLowerCase(Locale.ROOT).endsWith(".png")?
                    "image/png":"text/plain",filename);
        if(created==null)throw new IOException("Impossible de creer "+filename);
        boolean success=false;
        try(InputStream input=context.getAssets().open("defaults/"+asset);
            OutputStream output=resolver.openOutputStream(created,"wt")){
            if(output==null)throw new IOException("Flux de sortie absent");
            byte[] buf=new byte[32768];int n;
            while((n=input.read(buf))!=-1)output.write(buf,0,n);
            output.flush();
            success=true;
        }finally{
            if(!success){
                try{DocumentsContract.deleteDocument(resolver,created);}
                catch(Exception ignored){}
            }
        }
        if(find(context,tree,parent,filename)==null)
            throw new IOException("Verification impossible "+filename);
    }
    static Uri provision(Context context,Uri tree) throws Exception{
        String id=DocumentsContract.getTreeDocumentId(tree);
        int kind=SetupPathRules.folderType(id);
        if(kind==0 || !allowSelection(context,id))
            throw new IOException("Le dossier choisi n'est pas Apps/GPTWEB sur le volume autorise");
        Uri root=kind==2?selectedRoot(tree):
            ensureDir(context,tree,selectedRoot(tree),APP_FOLDER);
        Uri prompts=ensureDir(context,tree,root,"RaccBtPpt");
        Uri resources=ensureDir(context,tree,root,"Ressources");
        if(prompts==null || resources==null)throw new IOException("Dossiers absents");
        ensureAsset(context,tree,root,"Config.ini","Config.ini");
        ensureAsset(context,tree,root,"GPTWEB.MD","GPTWEB.MD");
        ensureAsset(context,tree,resources,"Dots.png","Dots.png");
        ensureAsset(context,tree,resources,"Ppts.png","Ppts.png");
        ensureAsset(context,tree,resources,"Fleche-raccourci.png","Fleche-raccourci.png");
        return root;
    }
}
