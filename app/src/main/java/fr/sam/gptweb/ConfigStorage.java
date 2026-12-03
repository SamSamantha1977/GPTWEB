package fr.sam.gptweb;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Lecture/écriture Config.ini dans Carte SD/Apps/GPTWEB, sur consentement SAF.
 * Ne jamais créer ni remplacer un Config.ini inaccessible ou inconnu.
 */
final class ConfigStorage {
    static final int REQUEST_TREE=83;
    private static final String PREF_TREE="configTreeUri";
    private static final int MAX_BYTES=256*1024;
    private final Activity activity;
    private final SharedPreferences preferences;
    private final Logger logger;
    private Uri treeUri;
    private Uri configUri;
    private String previousText;
    private AppIni loaded=AppIni.parse("");
    private String digest="";

    interface Logger {
        void log(String message,int type);
    }
    ConfigStorage(Activity context,SharedPreferences prefs,Logger logger){
        this.activity=context;this.preferences=prefs;this.logger=logger;
        String old=prefs.getString(PREF_TREE,"");
        if(old!=null && !old.isEmpty()){
            try{treeUri=Uri.parse(old);}catch(Exception ignored){treeUri=null;}
        }
    }

    boolean available(){return configUri!=null && previousText!=null;}
    boolean treeSelected(){return treeUri!=null;}
    AppIni config(){return loaded;}
    void selectFolder(){
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        try{
            Uri initial=PublicScaffold.initialUri(activity);
            if(initial!=null)intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI,initial);
        }catch(Exception ignored){}
        try{activity.startActivityForResult(intent,REQUEST_TREE);}
        catch(Exception e){
            logger.log("INI: selecteur de dossier indisponible",3);
            Toast.makeText(activity,"Impossible de choisir Apps/GPTWEB",Toast.LENGTH_LONG).show();
        }
    }

    boolean onFolderSelected(int result,Intent data){
        if(result!=Activity.RESULT_OK || data==null || data.getData()==null){
            logger.log("INI: sélection du dossier annulée",2);
            return false;
        }
        Uri selected=data.getData();
        String id;
        try{id=DocumentsContract.getTreeDocumentId(selected);}
        catch(Exception ex){id="";}
        if(!PublicScaffold.allowSelection(activity,id)){
            Toast.makeText(activity,"Choisis Carte SD / Apps ou Carte SD / Apps / GPTWEB",Toast.LENGTH_LONG).show();
            logger.log("INI: choix du dossier invalide ou mauvais volume",2);
            return false;
        }
        int flags=data.getFlags() &
            (Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        if((flags & Intent.FLAG_GRANT_READ_URI_PERMISSION)==0 ||
           (flags & Intent.FLAG_GRANT_WRITE_URI_PERMISSION)==0){
            Toast.makeText(activity,"Autorise la lecture et la modification du dossier GPTWEB",Toast.LENGTH_LONG).show();
            logger.log("INI: permission de lecture/ecriture incomplète",2);
            return false;
        }
        try{
            activity.getContentResolver().takePersistableUriPermission(selected,flags);
            PublicScaffold.provision(activity,selected);
            treeUri=selected;
            preferences.edit().putString(PREF_TREE,selected.toString()).apply();
            reload();
            if(available())ensureDocumented();
            return available();
        }catch(Exception e){
            logger.log("INI: permission persistante refusée",3);
            Toast.makeText(activity,"Impossible d'enregistrer l'accès au Config.ini",Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private Uri child(Uri parent,String name){
        if(treeUri==null)return null;
        String id=DocumentsContract.getDocumentId(parent);
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(treeUri,id);
        String[] columns={
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        };
        try(Cursor cursor=activity.getContentResolver().query(children,columns,null,null,null)){
            if(cursor==null)return null;
            while(cursor.moveToNext()){
                String found=cursor.getString(1);
                if(name.equalsIgnoreCase(found))
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri,cursor.getString(0));
            }
        }
        return null;
    }
    private Uri root(){
        if(treeUri==null)return null;
        return PublicScaffold.targetRoot(activity,treeUri);
    }
    private Uri lookup(String name){
        Uri base=root();
        return base==null?null:child(base,name);
    }
    private String readText(Uri uri) throws Exception {
        try(InputStream stream=activity.getContentResolver().openInputStream(uri)){
            if(stream==null)throw new IllegalStateException("flux absent");
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            byte[] buf=new byte[16384];
            int len;
            while((len=stream.read(buf))!=-1){
                if(bytes.size()+len>MAX_BYTES)throw new IllegalStateException("Config.ini dépasse 256 Kio");
                bytes.write(buf,0,len);
            }
            return StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes.toByteArray())).toString();
        }
    }
    private static String hash(String content) throws Exception {
        byte[] bytes=MessageDigest.getInstance("SHA-256")
            .digest(content.getBytes(StandardCharsets.UTF_8));
        StringBuilder builder=new StringBuilder();
        for(byte b:bytes)builder.append(String.format(Locale.ROOT,"%02x",b&0xff));
        return builder.toString();
    }

    boolean reload(){
        try{
            Uri ini=lookup("Config.ini");
            if(ini==null){
                configUri=null;
                previousText=null;
                logger.log("INI: fichier Config.ini absent dans Apps/GPTWEB",2);
                return false;
            }
            String text=readText(ini);
            String nextHash=hash(text);
            if(!nextHash.equals(digest)){
                loaded=AppIni.parse(text);
                digest=nextHash;
                previousText=text;
                configUri=ini;
                logger.log("INI: configuration chargée depuis la carte SD",1);
                return true;
            }
            configUri=ini;
            previousText=text;
            return false;
        }catch(Exception e){
            logger.log("INI: lecture refusée "+e.getClass().getSimpleName(),3);
            return false;
        }
    }
    private void savePrivateBackup(String content) throws Exception{
        File backup=new File(activity.getFilesDir(),
            "Config_INI_BACKUP_"+new java.text.SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.ROOT)
                .format(new java.util.Date())+".ini");
        if(backup.exists())throw new IllegalStateException("Collision de nom de sauvegarde");
        try(FileOutputStream output=new FileOutputStream(backup)){
            output.write(content.getBytes(StandardCharsets.UTF_8));
        }
        // Les copies transactionnelles dans les données privées Android sont bornées.
        File[] copies=activity.getFilesDir().listFiles((dir,name)->
            name.startsWith("Config_INI_BACKUP_") && name.endsWith(".ini"));
        if(copies!=null && copies.length>5){
            java.util.Arrays.sort(copies,(a,b)->Long.compare(b.lastModified(),a.lastModified()));
            for(int i=5;i<copies.length;i++)copies[i].delete();
        }
    }
    private boolean persist(String changed){
        if(configUri==null || previousText==null)return false;
        try{
            // The file might have been modified outside GPTWEB. Do not overwrite unseen changes.
            String latest=readText(configUri);
            if(!latest.equals(previousText)){
                loaded=AppIni.parse(latest);
                previousText=latest;
                digest=hash(latest);
                logger.log("INI: fichier modifié hors de GPTWEB ; écriture interrompue",2);
                Toast.makeText(activity,"Config.ini a été modifié. Recharge avant d'appliquer.",Toast.LENGTH_LONG).show();
                return false;
            }
            savePrivateBackup(latest);
            try(OutputStream output=activity.getContentResolver().openOutputStream(configUri,"wt")){
                if(output==null)throw new IllegalStateException("flux ecriture absent");
                output.write(changed.getBytes(StandardCharsets.UTF_8));
                output.flush();
            }
            String confirmed=readText(configUri);
            if(!changed.equals(confirmed))
                throw new IllegalStateException("verification lecture/écriture échouée");
            previousText=confirmed;
            digest=hash(confirmed);
            loaded=AppIni.parse(confirmed);
            logger.log("INI: écrit et relu avec succès",1);
            return true;
        }catch(Exception e){
            logger.log("INI: écriture refusée "+e.getClass().getSimpleName(),3);
            Toast.makeText(activity,"Échec d'écriture du Config.ini (copie de secours privée conservée)",Toast.LENGTH_LONG).show();
            reload();
            return false;
        }
    }
    boolean ensureDocumented(){
        if(!available())return false;
        String expanded=loaded.withMissingDocumentation();
        if(expanded.equals(previousText))return true;
        boolean ok=persist(expanded);
        if(ok)Toast.makeText(activity,"Options commentées ajoutées à Config.ini",Toast.LENGTH_LONG).show();
        return ok;
    }
    boolean update(Map<String,String> changes){
        if(!available())return false;
        String result=previousText;
        for(Map.Entry<String,String> entry:changes.entrySet()){
            if(!AppIni.schema().containsKey(entry.getKey().toLowerCase(Locale.ROOT)))continue;
            result=AppIni.setLine(result,entry.getKey(),entry.getValue());
        }
        return persist(result);
    }
    /** Tree permission already granted to Apps/GPTWEB, never access arbitrary paths. */
    Uri tree(){return treeUri;}

    private static String safeRelative(String raw){
        if(raw==null)return null;
        String path=raw.trim().replace('\\','/');
        if(path.isEmpty())return null;
        String[] prefixes={"/Carte SD/Apps/GPTWEB/","Carte SD/Apps/GPTWEB/",
            "Apps/GPTWEB/"};
        boolean stripped=false;
        for(String pre:prefixes){
            if(path.regionMatches(true,0,pre,0,pre.length())){
                path=path.substring(pre.length());stripped=true;break;
            }
        }
        if(!stripped){
            // Formes Android multi-appareils, UUID specifique au support.
            String lower=path.toLowerCase(Locale.ROOT);
            int idx=lower.indexOf("/apps/gptweb/");
            if(lower.startsWith("/storage/") && idx>9)
                path=path.substring(idx+"/apps/gptweb/".length());
            else if(path.matches("(?i)^[A-Za-z0-9_-]+:Apps/GPTWEB/.+"))
                path=path.substring(path.indexOf(':')+":Apps/GPTWEB/".length());
        }
        while(path.startsWith("/"))path=path.substring(1);
        // Only a relative path below Apps/GPTWEB. Never traverse outside.
        if(path.contains(":")||path.contains("//")||path.contains("%")||path.length()>400)return null;
        String[] parts=path.split("/");
        if(parts.length==0)return null;
        for(String part:parts){
            if(part.isEmpty()||part.equals(".")||part.equals("..")||
                part.indexOf('\\')>=0||part.indexOf((char)0)>=0)return null;
        }
        return path;
    }
    Uri document(String configured){
        if(treeUri==null)return null;
        String path=safeRelative(configured);
        if(path==null)return null;
        try{
            Uri item=root();
            for(String segment:path.split("/")){
                item=child(item,segment);
                if(item==null)return null;
            }
            return item;
        }catch(Exception e){
            logger.log("INI: chemin introuvable dans Apps/GPTWEB",2);
            return null;
        }
    }
    Uri promptFolder(){
        return document(loaded.get("DossierPrompts"));
    }
    Bitmap resourceIcon(String configured){
        if(treeUri==null||configured==null||configured.trim().isEmpty())return null;
        String request=configured.trim();
        if(!request.toLowerCase(Locale.ROOT).endsWith(".png"))return null;
        String relative=safeRelative(request);
        if(relative==null)return null;
        // A bare filename is resolved under the configurable resource directory.
        if(!relative.contains("/")){
            String folder=loaded.get("DossierRessources");
            request=folder+(folder.endsWith("/")?"":"/")+relative;
        }
        try{
            Uri file=document(request);
            if(file==null)return null;
            try(InputStream stream=activity.getContentResolver().openInputStream(file)){
                if(stream==null)return null;
                BitmapFactory.Options opts=new BitmapFactory.Options();
                opts.inJustDecodeBounds=true;
                BitmapFactory.decodeStream(stream,null,opts);
                if(opts.outWidth<1||opts.outHeight<1||
                    opts.outWidth>8192||opts.outHeight>8192)return null;
            }
            try(InputStream input=activity.getContentResolver().openInputStream(file)){
                if(input==null)return null;
                BitmapFactory.Options opt=new BitmapFactory.Options();
                opt.inSampleSize=2;
                return BitmapFactory.decodeStream(input,null,opt);
            }
        }catch(Exception e){
            logger.log("INI: image PNG introuvable ou inaccessible",2);
            return null;
        }
    }
    Bitmap modelIcon(){
        return resourceIcon(loaded.get("IconeBoutonModele"));
    }
}
