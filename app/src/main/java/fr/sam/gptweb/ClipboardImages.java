package fr.sam.gptweb;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoSession;
import android.util.Base64;
import android.widget.Toast;
import org.json.JSONObject;
import org.mozilla.geckoview.WebExtension;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Locale;
import java.util.function.Supplier;

/** Image du presse-papiers ou du selecteur Android vers le brouillon, sans envoi du message. */
final class ClipboardImages {
    static final int REQUEST_IMAGE=62;
    private static final int MAX_BYTES=10*1024*1024;
    private static final int PART_LENGTH=120000;
    private final Activity activity;
    private final Supplier<WebExtension.Port> port;
    private final Logger logger;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private int sequence=0;
    private boolean sending=false;
    private Uri pendingNativeUri;
    private String pendingNativeMime;
    private int pendingNativeRequest=0;
    private static final long FILE_PROMPT_WAIT_MS=2800;


    interface Logger {
        void log(String message,int type);
    }

    ClipboardImages(Activity activity,Supplier<WebExtension.Port> port,Logger logger){
        this.activity=activity;
        this.port=port;
        this.logger=logger;
    }

    private void info(String message){
        Toast.makeText(activity,message,Toast.LENGTH_LONG).show();
    }

    void pasteFromClipboard(){
        if(port.get()==null){
            info("La connexion à la page ChatGPT n'est pas encore prête");
            logger.log("CLIP: port de la page absent",2);
            return;
        }
        try{
            ClipboardManager manager=(ClipboardManager)activity.getSystemService(Context.CLIPBOARD_SERVICE);
            if(manager==null || !manager.hasPrimaryClip()){
                logger.log("CLIP: presse-papiers vide",2);
                info("Presse-papiers vide");return;
            }
            ClipData clip=manager.getPrimaryClip();
            if(clip==null || clip.getItemCount()==0){info("Presse-papiers vide");return;}
            for(int i=0;i<clip.getItemCount();i++){
                ClipData.Item item=clip.getItemAt(i);
                Uri uri=item.getUri();
                if(uri==null && item.getIntent()!=null)uri=item.getIntent().getData();
                if(uri==null && item.getText()!=null){
                    String raw=item.getText().toString().trim();
                    if(raw.startsWith("content://"))uri=Uri.parse(raw);
                }
                if(uri==null)continue;
                String mime=null;
                try{mime=activity.getContentResolver().getType(uri);}catch(Exception ignored){}
                if(isImage(mime) || mime==null || "application/octet-stream".equals(mime)){
                    logger.log("CLIP: URI d'image identifié, MIME="+(mime==null?"inconnu":mime),1);
                    if(!tryNativePrompt(uri,mime))sendImage(uri,mime);
                    return;
                }
            }
            logger.log("CLIP: aucun URI image dans presse-papiers",2);
            info("Aucun fichier image accessible dans le presse-papiers Android");
        }catch(Exception exception){
            logger.log("CLIP: lecture refusée "+exception.getClass().getSimpleName(),2);
            info("Image non accessible depuis le presse-papiers Android");
        }
    }

    private boolean tryNativePrompt(Uri uri,String mime){
        WebExtension.Port active=port.get();
        if(active==null || pendingNativeUri!=null)return false;
        int request=++pendingNativeRequest;
        pendingNativeUri=uri;
        pendingNativeMime=mime;
        try{
            JSONObject packet=new JSONObject();
            packet.put("type","image_native_picker");
            packet.put("id",request);
            active.postMessage(packet);
            logger.log("CLIP: demande de vrai sélecteur Gecko envoyée",1);
            ui.postDelayed(()->{
                if(pendingNativeUri!=null && pendingNativeRequest==request){
                    logger.log("CLIP: sélecteur Gecko non déclenché, repli",2);
                    fallbackNative(request);
                }
            },FILE_PROMPT_WAIT_MS);
            return true;
        }catch(Exception exception){
            pendingNativeUri=null;
            pendingNativeMime=null;
            logger.log("CLIP: demande native refusée "+exception.getClass().getSimpleName(),2);
            return false;
        }
    }

    void onNativePickerResult(JSONObject result){
        if(pendingNativeUri==null || result.optInt("id",-1)!=pendingNativeRequest)return;
        if(!result.optBoolean("ok",false)){
            logger.log("CLIP: champ natif indisponible : "+result.optString("code","erreur"),2);
            fallbackNative(pendingNativeRequest);
        }
    }

    private void fallbackNative(int request){
        if(pendingNativeUri==null || request!=pendingNativeRequest)return;
        Uri uri=pendingNativeUri;
        String mime=pendingNativeMime;
        pendingNativeUri=null;
        pendingNativeMime=null;
        logger.log("CLIP: tentative d'insertion JavaScript en dernier recours",2);
        sendImage(uri,mime);
    }

    /** Renvoie le véritable FilePrompt Gecko au fichier déjà présent dans le presse-papiers. */
    boolean completeNativeFilePrompt(GeckoSession.PromptDelegate.FilePrompt prompt,
        GeckoResult<GeckoSession.PromptDelegate.PromptResponse> response){
        Uri uri=pendingNativeUri;
        if(uri==null || prompt.type==GeckoSession.PromptDelegate.FilePrompt.Type.FOLDER)return false;
        final String mime=pendingNativeMime;
        pendingNativeUri=null;
        pendingNativeMime=null;
        new Thread(()->{
            try{
                Uri local=AttachmentFiles.stage(activity.getApplicationContext(),uri);
                ui.post(()->{
                    if(activity.isFinishing() || activity.isDestroyed())return;
                    try{
                        response.complete(prompt.confirm(activity.getApplicationContext(),local));
                        logger.log("CLIP: FilePrompt confirme avec fichier prive lisible",1);
                        info("Image proposee a ChatGPT. Verifie sa miniature avant l'envoi.");
                    }catch(Exception error){
                        try{response.complete(prompt.dismiss());}catch(Exception ignored){}
                        logger.log("CLIP: echec confirmation native",2);
                        sendImage(uri,mime);
                    }
                });
            }catch(Exception error){
                ui.post(()->{
                    if(activity.isFinishing() || activity.isDestroyed())return;
                    try{response.complete(prompt.dismiss());}catch(Exception ignored){}
                    logger.log("CLIP: copie privee impossible, repli JavaScript",2);
                    sendImage(uri,mime);
                });
            }
        },"clipboard-native-reader").start();
        return true;
    }

    void pickImage(){
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {activity.startActivityForResult(intent,REQUEST_IMAGE);}
        catch(Exception exception){info("Selection d'image indisponible");}
    }

    void onPicked(int code,Intent data){
        if(code!=Activity.RESULT_OK || data==null || data.getData()==null)return;
        Uri uri=data.getData();
        String mime=activity.getContentResolver().getType(uri);
        if(!tryNativePrompt(uri,mime))sendImage(uri,mime);
    }

    private boolean isImage(String mime){
        return "image/png".equals(mime)||"image/jpeg".equals(mime)||
               "image/webp".equals(mime)||"image/gif".equals(mime);
    }

    private static String detectedMime(byte[] bytes,String originalMime){
        if(bytes.length>8 && (bytes[0]&255)==0x89 && bytes[1]==0x50
            && bytes[2]==0x4e && bytes[3]==0x47)return "image/png";
        if(bytes.length>3 && (bytes[0]&255)==0xff && (bytes[1]&255)==0xd8)return "image/jpeg";
        if(bytes.length>12 && bytes[0]==0x52 && bytes[1]==0x49
            && bytes[2]==0x46 && bytes[3]==0x46 && bytes[8]==0x57
            && bytes[9]==0x45 && bytes[10]==0x42 && bytes[11]==0x50)return "image/webp";
        if(bytes.length>6 && bytes[0]==0x47 && bytes[1]==0x49 && bytes[2]==0x46)return "image/gif";
        return originalMime;
    }

    private void sendImage(Uri uri,String mime){
        if(sending){info("Une image est deja en cours d'insertion");return;}
        if(port.get()==null){info("Liaison ChatGPT indisponible");return;}
        sending=true;
        final int request=++sequence;
        new Thread(()->{
            try{
                byte[] bytes;
                try(InputStream input=activity.getContentResolver().openInputStream(uri)){
                    if(input==null)throw new IllegalStateException("flux absent");
                    ByteArrayOutputStream output=new ByteArrayOutputStream();
                    byte[] buffer=new byte[32768];
                    int length;
                    while((length=input.read(buffer))!=-1){
                        if(output.size()+length>MAX_BYTES)throw new IllegalStateException("image trop volumineuse");
                        output.write(buffer,0,length);
                    }
                    bytes=output.toByteArray();
                }
                String detected=detectedMime(bytes,mime);
                if(bytes.length==0 || !isImage(detected))throw new IllegalStateException("format d'image non pris en charge");
                String encoded=Base64.encodeToString(bytes,Base64.NO_WRAP);
                int parts=(encoded.length()+PART_LENGTH-1)/PART_LENGTH;
                ui.post(()->sendPart(request,detected,encoded,parts,-1));
            }catch(Exception exception){
                ui.post(()->{
                    sending=false;
                    logger.log("Image : lecture ou format non pris en charge",2);
                    info("Insertion image impossible : "+exception.getMessage());
                });
            }
        },"clipboard-image-reader").start();
    }

    private void sendPart(int request,String mime,String encoded,int parts,int index){
        if(activity.isFinishing() || activity.isDestroyed() || request!=sequence){sending=false;return;}
        WebExtension.Port active=port.get();
        if(active==null){sending=false;info("La page ChatGPT s'est deconnectee");return;}
        try{
            JSONObject packet=new JSONObject();
            packet.put("id",request);
            if(index==-1){
                packet.put("type","image_begin");
                packet.put("mime",mime);
                packet.put("parts",parts);
            }else if(index<parts){
                packet.put("type","image_part");
                int begin=index*PART_LENGTH;
                packet.put("data",encoded.substring(begin,Math.min(encoded.length(),begin+PART_LENGTH)));
            }else{
                packet.put("type","image_end");
                sending=false;
                logger.log("Image du presse-papiers transmise au moteur de brouillon",1);
            }
            active.postMessage(packet);
            if(index<parts)ui.postDelayed(()->sendPart(request,mime,encoded,parts,index+1),8);
        }catch(Exception exception){
            sending=false;
            logger.log("Image : interruption du transfert vers GeckoView",2);
            info("Erreur de transfert image vers GPT6Web");
        }
    }

    void onResult(JSONObject result){
        if(result.optBoolean("ok",false)){
            info("Tentative d'ajout d'image effectuée. Vérifie que sa miniature apparaît.");
            logger.log("Image : insertion declenchee ("+result.optString("code")+")",1);
        }else{
            info("Collage non accepte : "+result.optString("code")+". Utilise le bouton joindre un fichier si necessaire.");
            logger.log("Image : insertion refusee ("+result.optString("code")+")",2);
        }
    }

    void onDestroy(){
        sequence++;
        pendingNativeRequest++;
        pendingNativeUri=null;
        pendingNativeMime=null;
        sending=false;
        ui.removeCallbacksAndMessages(null);
    }
}
