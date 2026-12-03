package fr.sam.gptweb;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.widget.Toast;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoSession;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Locale;

/**
 * Permissions entre le système Android et un site GeckoView.
 * L'activation des autorisations système appartient toujours à l'utilisatrice.
 * Pas de capture micro, camera ou localisation en dehors d'une demande du site.
 */
final class MediaPermissions implements GeckoSession.PermissionDelegate {
    static final int REQUEST_CODE=52;
    private final Activity activity;
    private final Logger logger;
    private Callback androidCallback;
    private MediaCallback mediaAfterAndroid;
    private MediaSource[] audioAfterAndroid;
    private MediaSource[] videoAfterAndroid;
    private GeckoResult<Integer> locationAfterAndroid;
    private String originAfterAndroid;
    private boolean androidRequestRunning;
    private boolean manualRequest;
    private String[] requestedPermissions=new String[0];

    interface Logger {
        void log(String message,int type);
    }

    MediaPermissions(Activity activity,Logger logger){
        this.activity=activity;
        this.logger=logger;
    }

    private boolean trustedOrigin(String source){
        try {
            Uri uri=Uri.parse(source);
            String host=uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme()) && host!=null &&
                ("chatgpt.com".equalsIgnoreCase(host) ||
                 host.toLowerCase(Locale.ROOT).endsWith(".chatgpt.com"));
        }catch(Exception ignored){return false;}
    }

    private boolean granted(String permission){
        return activity.checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED;
    }

    private boolean locationGranted(){
        return granted(Manifest.permission.ACCESS_COARSE_LOCATION) ||
               granted(Manifest.permission.ACCESS_FINE_LOCATION);
    }

    private boolean allGranted(String[] requested){
        for(String permission:requested){
            if(isLocation(permission)){
                if(!locationGranted())return false;
            }else if(!granted(permission))return false;
        }
        return true;
    }

    private boolean isLocation(String permission){
        return Manifest.permission.ACCESS_COARSE_LOCATION.equals(permission) ||
               Manifest.permission.ACCESS_FINE_LOCATION.equals(permission);
    }

    private boolean allowedByApp(String permission){
        return Manifest.permission.RECORD_AUDIO.equals(permission) ||
               Manifest.permission.CAMERA.equals(permission) ||
               isLocation(permission);
    }

    private String[] missingPermissions(String[] wanted){
        LinkedHashSet<String> missing=new LinkedHashSet<>();
        for(String permission:wanted){
            if(isLocation(permission)){
                if(!locationGranted()){
                    missing.add(Manifest.permission.ACCESS_COARSE_LOCATION);
                    missing.add(Manifest.permission.ACCESS_FINE_LOCATION);
                }
            }else if(!granted(permission)){
                missing.add(permission);
            }
        }
        return missing.toArray(new String[0]);
    }

    /** Point de compatibilite pour l'ancien bouton microphone des versions precedentes. */
    void requestFromSettings(){
        if(granted(Manifest.permission.RECORD_AUDIO)){
            Toast.makeText(activity,"Microphone deja autorise dans Android",Toast.LENGTH_LONG).show();
            return;
        }
        if(androidRequestRunning){
            Toast.makeText(activity,"Demande deja en cours",Toast.LENGTH_LONG).show();
            return;
        }
        manualRequest=true;
        startAndroidRequest(new String[]{Manifest.permission.RECORD_AUDIO});
    }

    private void startAndroidRequest(String[] wanted){
        requestedPermissions=wanted;
        String[] missing=missingPermissions(wanted);
        if(missing.length==0)return;
        androidRequestRunning=true;
        activity.requestPermissions(missing,REQUEST_CODE);
    }

    @Override public void onAndroidPermissionsRequest(
        GeckoSession session,String[] permissions,Callback callback) {
        if(permissions==null || permissions.length==0){callback.grant();return;}
        for(String permission:permissions){
            if(!allowedByApp(permission)){
                logger.log("Permission GeckoView Android non prise en charge refusee",2);
                callback.reject();return;
            }
        }
        if(allGranted(permissions)){callback.grant();return;}
        if(androidRequestRunning){callback.reject();return;}
        androidCallback=callback;
        logger.log("Demande de permission Android depuis ChatGPT",1);
        startAndroidRequest(permissions);
    }

    @Override public void onMediaPermissionRequest(
        GeckoSession session,String origin,MediaSource[] video,
        MediaSource[] audio,MediaCallback callback) {
        boolean wantsVideo=video!=null && video.length>0;
        boolean wantsAudio=audio!=null && audio.length>0;
        if(!trustedOrigin(origin) || (!wantsVideo && !wantsAudio) ||
            (video!=null && video.length==0) || (audio!=null && audio.length==0)){
            callback.reject();return;
        }
        ArrayList<String> required=new ArrayList<>();
        if(wantsVideo)required.add(Manifest.permission.CAMERA);
        if(wantsAudio)required.add(Manifest.permission.RECORD_AUDIO);
        String[] requested=required.toArray(new String[0]);
        if(!allGranted(requested)){
            if(androidRequestRunning || mediaAfterAndroid!=null){
                logger.log("Demande media deja en cours",2);
                callback.reject();return;
            }
            mediaAfterAndroid=callback;
            videoAfterAndroid=video;
            audioAfterAndroid=audio;
            originAfterAndroid=origin;
            logger.log("Autorisation camera ou microphone Android requise",1);
            startAndroidRequest(requested);
            return;
        }
        askSiteMedia(origin,video,audio,callback);
    }

    private void askSiteMedia(String origin,MediaSource[] video,
                              MediaSource[] audio,MediaCallback callback){
        boolean camera=video!=null && video.length>0;
        boolean microphone=audio!=null && audio.length>0;
        if(!trustedOrigin(origin) ||
           (camera && !granted(Manifest.permission.CAMERA)) ||
           (microphone && !granted(Manifest.permission.RECORD_AUDIO))){
            callback.reject();return;
        }
        // L'autorisation Android du micro suffit pour ChatGPT : ne pas redemander
        // un consentement à chaque activation du micro dans une nouvelle fenêtre.
        // La révocation dans Android est vérifiée à chaque demande, donc immédiate.
        if(microphone && !camera){
            callback.grant(null,audio[0]);
            logger.log("Microphone ChatGPT : autorisation Android reutilisee",1);
            return;
        }
        String title=camera && microphone
            ?"Autoriser camera et microphone ?"
            :camera?"Autoriser l'appareil photo ?":"Autoriser le microphone ?";
        String description=camera && microphone
            ?"ChatGPT souhaite utiliser la camera et le microphone."
            :camera?"ChatGPT souhaite utiliser l'appareil photo."
                   :"ChatGPT souhaite utiliser le microphone.";
        final boolean[] resolved={false};
        AlertDialog dialog=new AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(description)
            .setNegativeButton("Refuser",(d,which)->{
                if(!resolved[0]){resolved[0]=true;callback.reject();}
                logger.log("Permission de site media refusee",2);
            })
            .setPositiveButton("Autoriser",(d,which)->{
                if(!resolved[0]){
                    resolved[0]=true;
                    callback.grant(camera?video[0]:null,microphone?audio[0]:null);
                    logger.log("Permission de site media accordee",1);
                }
            }).create();
        dialog.setOnDismissListener(d->{
            if(!resolved[0]){resolved[0]=true;callback.reject();}
        });
        dialog.show();
    }

    @Override public GeckoResult<Integer> onContentPermissionRequest(
        GeckoSession session,ContentPermission permission){
        if(permission.permission!=PERMISSION_GEOLOCATION)return null;
        final GeckoResult<Integer> answer=new GeckoResult<>();
        if(!trustedOrigin(permission.uri)){
            answer.complete(ContentPermission.VALUE_DENY);
            return answer;
        }
        if(locationGranted()){
            askSiteLocation(answer);
            return answer;
        }
        if(androidRequestRunning){
            answer.complete(ContentPermission.VALUE_DENY);
            return answer;
        }
        locationAfterAndroid=answer;
        logger.log("Demande de localisation Android depuis ChatGPT",1);
        startAndroidRequest(new String[]{
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION
        });
        return answer;
    }

    private void askSiteLocation(GeckoResult<Integer> result){
        if(!locationGranted()){
            result.complete(ContentPermission.VALUE_DENY);
            return;
        }
        final boolean[] resolved={false};
        AlertDialog dialog=new AlertDialog.Builder(activity)
            .setTitle("Autoriser la position ?")
            .setMessage("ChatGPT demande la position fournie par Android. Autoriser pour ce site ?")
            .setNegativeButton("Refuser",(d,w)->{
                if(!resolved[0]){resolved[0]=true;result.complete(ContentPermission.VALUE_DENY);}
            })
            .setPositiveButton("Autoriser",(d,w)->{
                if(!resolved[0]){resolved[0]=true;result.complete(ContentPermission.VALUE_ALLOW);}
            }).create();
        dialog.setOnDismissListener(d->{
            if(!resolved[0]){resolved[0]=true;result.complete(ContentPermission.VALUE_DENY);}
        });
        dialog.show();
    }

    boolean onPermissionResult(int requestCode,int[] results){
        if(requestCode!=REQUEST_CODE)return false;
        androidRequestRunning=false;
        boolean allowed=allGranted(requestedPermissions);
        requestedPermissions=new String[0];
        if(manualRequest){
            Toast.makeText(activity,allowed?"Microphone autorise":"Microphone non autorise",
                Toast.LENGTH_LONG).show();
            manualRequest=false;
        }
        Callback appCallback=androidCallback;
        androidCallback=null;
        if(appCallback!=null){
            if(allowed)appCallback.grant();
            else appCallback.reject();
        }
        MediaCallback mediaCallback=mediaAfterAndroid;
        MediaSource[] videos=videoAfterAndroid;
        MediaSource[] audios=audioAfterAndroid;
        String mediaOrigin=originAfterAndroid;
        mediaAfterAndroid=null;
        videoAfterAndroid=null;
        audioAfterAndroid=null;
        originAfterAndroid=null;
        if(mediaCallback!=null){
            if(allowed)askSiteMedia(mediaOrigin,videos,audios,mediaCallback);
            else mediaCallback.reject();
        }
        GeckoResult<Integer> pendingLocation=locationAfterAndroid;
        locationAfterAndroid=null;
        if(pendingLocation!=null){
            if(locationGranted())askSiteLocation(pendingLocation);
            else pendingLocation.complete(ContentPermission.VALUE_DENY);
        }
        logger.log(allowed?"Permission Android accordee":"Permission Android refusee",allowed?1:2);
        return true;
    }

    void onDestroy(){
        if(androidCallback!=null){androidCallback.reject();androidCallback=null;}
        if(mediaAfterAndroid!=null){mediaAfterAndroid.reject();mediaAfterAndroid=null;}
        if(locationAfterAndroid!=null){
            locationAfterAndroid.complete(ContentPermission.VALUE_DENY);
            locationAfterAndroid=null;
        }
    }
}
