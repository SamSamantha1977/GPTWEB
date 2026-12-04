package fr.sam.gptweb.updater;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final String APP="fr.sam.gptweb";
    private static final String ORIGINAL_VERSION="0.4.11";
    private static final String NEXT_VERSION="0.4.12";
    private static final String SHA_CODE24="ae32995aeb4a869981e0d45db05b83793c675b819362cd88b89fc33d10fbba54";
    private static final String SHA_CODE23="2a50260dd246c3196630bccf72bf13cec09836c23b59c9e68e8ebd09e82ad2d0";
    private static final String NEXT_SHA="3fd9c006faacab4e3299a5b1c59ac593101179108e719207f5edf60dcd25e83e";
    private static final String DELTA_CODE24_SHA="8db562c0be3e66cdeebbb93ccb9292d3bf07e4c651f1bc6fcc1d54d8457509c6";
    private static final String DELTA_CODE23_SHA="d3fc2297b2585fe8ed10b69410de9087b9f1d416a2fee8a36939acf5deb7c575";
    private static final String RELEASE="https://github.com/SamSamantha1977/GPTWEB/releases/download/v0.4.12-beta/";
    private String patchDownload;
    private String patchSha;
    private static final int PATCH_LIMIT=8*1024*1024;
    private static final long APK_SIZE=211197248L;
    private TextView status;
    private Button action;
    private boolean running=false;
    private File prepared;

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout content=new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(35,40,35,35);
        TextView heading=new TextView(this);
        heading.setText("GPTWEB : mise à jour 0.4.11 vers 0.4.12");
        heading.setTextSize(21);
        content.addView(heading);
        TextView detail=new TextView(this);
        detail.setText("Correctif : environ 1,96 Mio via GitHub. Les deux compilations de GPTWEB 0.4.11 sont reconnues automatiquement. La version 0.4.12 sera reconstruite localement, sans toucher à la carte SD.");
        detail.setTextSize(16);
        content.addView(detail);
        status=new TextView(this);
        status.setTextSize(16);
        status.setText("Vérification de la version de GPTWEB à effectuer.");
        status.setPadding(0,30,0,20);
        content.addView(status);
        action=new Button(this);
        action.setText("Vérifier et appliquer le correctif");
        action.setOnClickListener(v->runUpdate());
        content.addView(action);
        TextView info=new TextView(this);
        info.setPadding(0,20,0,0);
        info.setText("L'installation de GPTWEB nécessite votre confirmation Android. Une autorisation d'installation depuis cette application peut être demandée une seule fois.");
        content.addView(info);
        ScrollView scroll=new ScrollView(this);
        scroll.addView(content);
        setContentView(scroll);
    }
    private void state(String value){
        runOnUiThread(()->{
            if(isFinishing()||isDestroyed())return;
            status.setText(value);
            action.setEnabled(!running);
        });
    }
    private static String hex(byte[] data){
        StringBuilder s=new StringBuilder();
        for(byte b:data)s.append(String.format(Locale.ROOT,"%02x",b&0xff));
        return s.toString();
    }
    private static String hash(File file)throws Exception{
        MessageDigest dig=MessageDigest.getInstance("SHA-256");
        try(InputStream f=new BufferedInputStream(new FileInputStream(file))){
            byte[] buf=new byte[65536];int n;
            while((n=f.read(buf))!=-1)if(n>0)dig.update(buf,0,n);
        }
        return hex(dig.digest());
    }
    private File source()throws Exception{
        PackageManager manager=getPackageManager();
        PackageInfo pkg=manager.getPackageInfo(APP,0);
        if(!ORIGINAL_VERSION.equals(pkg.versionName)){
            if(NEXT_VERSION.equals(pkg.versionName))
                throw new IOException("GPTWEB 0.4.12 est déjà installé : aucune mise à jour nécessaire.");
            throw new IOException("Version "+pkg.versionName+" incompatible. Ce correctif exige GPTWEB 0.4.11.");
        }
        ApplicationInfo app=manager.getApplicationInfo(APP,0);
        if(app.splitSourceDirs!=null && app.splitSourceDirs.length>0)
            throw new IOException("Installation fractionnée incompatible avec ce correctif.");
        File apk=new File(app.sourceDir);
        if(!apk.isFile()||apk.length()<100_000_000L)
            throw new IOException("APK source inaccessible depuis Android.");
        state("Vérification cryptographique de GPTWEB 0.4.11 installé...");
        String digest=hash(apk);
        if(SHA_CODE24.equals(digest)){
            patchDownload=RELEASE+"GPTWEB-0.4.11-code24-to-0.4.12.gptdelta";
            patchSha=DELTA_CODE24_SHA;
        }else if(SHA_CODE23.equals(digest)){
            patchDownload=RELEASE+"GPTWEB-0.4.11-code23-to-0.4.12.gptdelta";
            patchSha=DELTA_CODE23_SHA;
        }else{
            throw new IOException("APK 0.4.11 différent des deux références. Aucun téléchargement effectué.");
        }
        return apk;
    }
    private File download(File target)throws Exception{
        if(patchDownload==null||patchSha==null)
            throw new IOException("Correctif sans base vérifiée");
        URL address=new URL(patchDownload);
        HttpURLConnection conn=(HttpURLConnection)address.openConnection();
        conn.setConnectTimeout(18000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent","GPTWEB-DeltaInstaller/1.0");
        try{
            if(conn.getResponseCode()!=200)throw new IOException("GitHub indisponible : HTTP "+conn.getResponseCode());
            URL finalUrl=conn.getURL();
            if(!"https".equalsIgnoreCase(finalUrl.getProtocol()))
                throw new IOException("Téléchargement non sécurisé");
            long len=conn.getContentLengthLong();
            if(len>PATCH_LIMIT)throw new IOException("Correctif anormalement volumineux");
            int total=0;
            try(InputStream in=new BufferedInputStream(conn.getInputStream());
                OutputStream out=new BufferedOutputStream(new FileOutputStream(target))){
                byte[] bytes=new byte[65536];int n;
                while((n=in.read(bytes))!=-1){
                    total+=n;
                    if(total>PATCH_LIMIT)throw new IOException("Correctif trop volumineux");
                    out.write(bytes,0,n);
                }
            }
        }finally{conn.disconnect();}
        if(!patchSha.equals(hash(target)))throw new IOException("Signature de fichier SHA-256 incorrecte");
        return target;
    }
    private File destination()throws IOException {
        File folder=getExternalFilesDir("updates");
        if(folder==null)folder=new File(getFilesDir(),"updates");
        if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("Stockage indisponible");
        if(folder.getUsableSpace()<APK_SIZE+20*1024*1024L)
            throw new IOException("Espace disque insuffisant : au moins 230 Mio nécessaires");
        return new File(folder,"install.apk");
    }
    private void runUpdate(){
        if(running)return;
        if(prepared!=null&&prepared.isFile()){
            try{
                if(NEXT_SHA.equals(hash(prepared))){install();return;}
            }catch(Exception ignored){}
        }
        running=true;
        action.setEnabled(false);
        new Thread(()->{
            File patch=new File(getCacheDir(),"gptweb-0.4.11-to-0.4.12.gptdelta");
            File result=null;
            try{
                File original=source();
                result=destination();
                state("Téléchargement du correctif 1,96 Mio sur GitHub…");
                download(patch);
                state("Reconstruction locale de GPTWEB 0.4.12 (201 Mio), sans téléchargement supplémentaire…");
                try(InputStream stream=new FileInputStream(patch))
                {PatchEngine.apply(original,stream,result);}
                if(!NEXT_SHA.equals(hash(result)))
                    throw new IOException("L'APK reconstruit ne correspond pas au hash attendu");
                PackageInfo pkg=getPackageManager().getPackageArchiveInfo(result.getAbsolutePath(),0);
                if(pkg==null||!APP.equals(pkg.packageName)||!NEXT_VERSION.equals(pkg.versionName))
                    throw new IOException("Paquet Android non conforme");
                prepared=result;
                running=false;
                state("Correctif appliqué et vérifié. Ouverture de l'installation Android…");
                runOnUiThread(this::install);
            }catch(Exception e){
                if(result!=null && result.exists() && (prepared==null||!result.equals(prepared)))result.delete();
                running=false;
                state("Échec : "+e.getMessage());
            }finally{
                if(patch.exists())patch.delete();
                runOnUiThread(()->action.setEnabled(true));
            }
        },"gptweb-delta-reconstructor").start();
    }
    private void install(){
        if(prepared==null||!prepared.isFile())return;
        if(Build.VERSION.SDK_INT>=26&&!getPackageManager().canRequestPackageInstalls()){
            state("Autorise l'installation depuis « GPTWEB Correctif » puis reviens ici et appuie sur le bouton.");
            try{
                Intent i=new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                i.setData(Uri.parse("package:"+getPackageName()));
                startActivity(i);
            }catch(Exception e){state("Autorisation Android requise dans les paramètres de l'application.");}
            return;
        }
        try{
            Uri uri=Uri.parse("content://fr.sam.gptweb.updater.apks/install.apk");
            Intent i=new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri,"application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
            state("Confirme la mise à jour GPTWEB dans la fenêtre Android.");
        }catch(Exception e){state("Installation Android impossible : "+e.getMessage());}
    }
}
