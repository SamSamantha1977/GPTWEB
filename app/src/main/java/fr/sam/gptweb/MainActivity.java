package fr.sam.gptweb;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.text.TextUtils;
import android.os.ParcelFileDescriptor;
import java.util.LinkedHashSet;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.JSONObject;
import org.mozilla.geckoview.*;
import java.io.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.regex.*;
import java.text.SimpleDateFormat;
import java.util.Date;

public final class MainActivity extends Activity {
    private static final String HOME="https://chatgpt.com/", DOTS="https://chatgpt.com/dots", EXT_ID="guard@gpt6web.local";
    private static final int PICK_FILE=11, SAVE_FILE=12;
    private static GeckoRuntime runtime;
    private GeckoSession session;
    private GeckoSession.PromptDelegate sharedPromptDelegate;
    private boolean dotsActive=false;
    private boolean dotsReachedRoute=false;
    private String dotsReturnUrl=HOME;
    // Instantané des réglages de la session standard, jamais modifiés durablement par Dots.
    private float dotsSavedFontSizeFactor=Float.NaN;
    private boolean dotsSavedAutomaticFont;
    private int dotsSavedUserAgentMode;
    private int dotsSavedViewportMode;
    private boolean dotsSnapshotValid=false;
    private static final String DOTS_SNAPSHOT_FILE="dots_display_backup";
    private GeckoView web;
    private TextView status;
    private TextView conversationTitleView;
    private SharedPreferences prefs;
    private boolean canGoBack=false;
    private int retry=0;
    private String previousStatus="", currentUrl=HOME;
    private String currentTitle="Conversation ChatGPT", launchUrl=HOME;
    private boolean shortcutWindow=false;
    private long lastStatus=0;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private GeckoSession.PromptDelegate.FilePrompt filePrompt;
    private GeckoResult<GeckoSession.PromptDelegate.PromptResponse> fileResult;
    private WebResponse download;
    private PromptLibrary promptLibrary;
    private ConfigStorage configStorage;
    private AppIni appIni;
    private LinearLayout rootLayout, topBar;
    private Button homeButton, settingsButton;
    private final Button[] configurableButtons=new Button[MenuButtons.COUNT];
    private MediaPermissions mediaPermissions;
    private ClipboardImages clipboardImages;
    private WebExtension.Port draftPort;
    private WebExtension.Port linkPort;
    private WebExtension.Port conversationPort;
    private String previousLinkPrompt="";
    private long previousLinkPromptAt=0;
    private int draftRequest=0;
    private String pendingDraftName="";
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state); prefs=getSharedPreferences("preferences",MODE_PRIVATE);
        configStorage=new ConfigStorage(this,prefs,this::log);
        configStorage.reload();
        // Lors d'une mise à jour, documenter les options INI nouvellement introduites.
        if(configStorage.available())configStorage.ensureDocumented();
        appIni=effectiveConfig();
        syncPreferencesFromIni();
        String bound=ConversationShortcuts.canonicalUrl(getIntent().getDataString());
        shortcutWindow=Intent.ACTION_VIEW.equals(getIntent().getAction()) && bound!=null;
        launchUrl=shortcutWindow?bound:(prefs.getBoolean("resume",false)?prefs.getString("lastPage",HOME):HOME);
        if(shortcutWindow) {
            currentTitle=ConversationShortcuts.cleanTitle(getIntent().getStringExtra(ConversationShortcuts.EXTRA_TITLE));
            ConversationShortcuts.setTaskTitle(this,currentTitle);
        }
        promptLibrary=new PromptLibrary(this,prefs,this::insertPromptDraft,configStorage);
        mediaPermissions=new MediaPermissions(this,this::log);
        clipboardImages=new ClipboardImages(this,()->draftPort,this::log);
        if(runtime==null){
            String cacheConfig=GeckoStoragePolicy.prepare(getApplicationContext());
            GeckoRuntimeSettings.Builder builder=new GeckoRuntimeSettings.Builder()
                .automaticFontSizeAdjustment(false).fontSizeFactor(prefs.getInt("zoom",130)/100f);
            if(cacheConfig!=null)builder.configFilePath(cacheConfig);
            runtime=GeckoRuntime.create(getApplicationContext(),builder.build());
            log("CACHE: configuration disque="+(cacheConfig==null?"ECHEC":"DESACTIVEE"),cacheConfig==null?2:1);
        }
        rootLayout=new LinearLayout(this);rootLayout.setOrientation(LinearLayout.VERTICAL);
        LinearLayout root=rootLayout;
        conversationTitleView=new TextView(this);
        conversationTitleView.setText(currentTitle);
        conversationTitleView.setSingleLine(true);
        conversationTitleView.setEllipsize(TextUtils.TruncateAt.END);
        conversationTitleView.setTextSize(15);
        conversationTitleView.setGravity(Gravity.CENTER_VERTICAL);
        conversationTitleView.setPadding(dp(12),dp(5),dp(12),dp(4));
        root.addView(conversationTitleView,new LinearLayout.LayoutParams(-1,dp(35)));
        topBar=new LinearLayout(this);topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(4),dp(2),dp(4),dp(2));
        LinearLayout bar=topBar;
        homeButton=barButton("Accueil","Ouvrir ChatGPT",68,v->confirmHome());
        bar.addView(homeButton);
        // Tout l'espace libre est placé entre Accueil et Bt0 (avant Bt1 si Bt0 est masqué).
        status=new TextView(this);
        status.setVisibility(View.INVISIBLE);
        status.setGravity(Gravity.CENTER);
        bar.addView(status,new LinearLayout.LayoutParams(0,dp(49),1));
        for(int i=0;i<MenuButtons.COUNT;i++){
            int width=MenuButtons.slot(appIni,i).width;
            Button item=barButton("Bt"+i,"Bouton configurable Bt"+i,width,
                v->runConfiguredButton(Integer.parseInt(((String)v.getTag())),v));
            item.setTag(String.valueOf(i));
            configurableButtons[i]=item;
            bar.addView(item);
        }
        settingsButton=barButton("⚙","Paramètres",40,v->settings());
        bar.addView(settingsButton);
        root.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        web=new GeckoView(this);root.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        applyUiConfig();
        session=new GeckoSession();
        session.getSettings().setUserAgentMode(prefs.getBoolean("desktop",false)?GeckoSessionSettings.USER_AGENT_MODE_DESKTOP:GeckoSessionSettings.USER_AGENT_MODE_MOBILE);
        session.setContentDelegate(new GeckoSession.ContentDelegate(){
            @Override public void onTitleChange(GeckoSession session,String title){
                if(title!=null && !title.trim().isEmpty()){
                    String cleaned=ConversationShortcuts.cleanTitle(title);
                    if(!"ChatGPT".equalsIgnoreCase(cleaned) &&
                       !"Conversation ChatGPT".equalsIgnoreCase(cleaned))
                        runOnUiThread(()->setConversationTitle(cleaned));
                }
            }
            @Override public void onExternalResponse(GeckoSession s,WebResponse response){saveResponse(response);}
            @Override public void onContextMenu(GeckoSession s,int x,int y,GeckoSession.ContentDelegate.ContextElement element){
                if(element!=null && validatedWebLink(element.linkUri)!=null)
                    showLinkContextMenu(element.linkUri);
            }
            @Override public void onCrash(GeckoSession s){setStatus("Moteur arrêté",0xffff9090);log("Moteur Gecko arrêté",3);}
        });
        session.setNavigationDelegate(new GeckoSession.NavigationDelegate(){
            @Override public void onCanGoBack(GeckoSession s,boolean b){canGoBack=b;}
            @Override public GeckoResult<AllowOrDeny> onLoadRequest(
                GeckoSession s,GeckoSession.NavigationDelegate.LoadRequest request){
                if(request==null || !request.hasUserGesture || request.isRedirect) return null;
                String url=validatedWebLink(request.uri);
                if(url==null || isChatGPTHost(url))return null;
                offerExternalLink(url);
                return GeckoResult.fromValue(AllowOrDeny.DENY);
            }
            @Override public GeckoResult<GeckoSession> onNewSession(GeckoSession s,String url){
                if(validatedWebLink(url)!=null)offerExternalLink(url);
                return GeckoResult.fromValue(null);
            }
            @Override public void onLocationChange(GeckoSession s,String url,List<GeckoSession.PermissionDelegate.ContentPermission> perms,Boolean gesture){
                String previousRoute=Uri.parse(currentUrl).getPath();
                String nextUrl=url==null?HOME:url;
                if(dotsActive && DotsRoute.contains(nextUrl))dotsReachedRoute=true;
                // Un ancien callback HOME arrivé pendant l'ouverture ne doit pas annuler Dots.
                boolean leavingDots=dotsActive && dotsReachedRoute &&
                    !DotsRoute.contains(nextUrl) && !dotsAuthNavigation(nextUrl);
                if(leavingDots)leaveDots(false); // déjà navigué : ne pas écraser la nouvelle page.
                boolean changed=!java.util.Objects.equals(previousRoute,Uri.parse(nextUrl).getPath());
                currentUrl=nextUrl;
                if(DOTS.equals(currentUrl))log("DOTS: route chargee dans GeckoView",1);
                if(changed){
                    setConversationTitle(currentUrl.contains("/c/")?
                        "Conversation ChatGPT":"Nouvelle conversation");
                }
                if(!dotsActive){lastStatus=0;setStatus("Non vérifié",0xffefcf86);}
                Uri u=Uri.parse(currentUrl);String p=u.getPath();
                if("https".equals(u.getScheme())&&"chatgpt.com".equals(u.getHost())&&p!=null&&(p.startsWith("/c/")||p.startsWith("/g/")))
                    prefs.edit().putString("lastPage",HOME.substring(0,HOME.length()-1)+p).apply();
            }
        });
        session.setProgressDelegate(new GeckoSession.ProgressDelegate(){
            @Override public void onPageStart(GeckoSession s,String url){
                if(DOTS.equals(url))log("DOTS: chargement demarre",1);
            }
            @Override public void onPageStop(GeckoSession s,boolean success){
                if(DOTS.equals(currentUrl))
                    log("DOTS: chargement termine, success="+success,success?1:2);
            }
        });
        session.setPermissionDelegate(mediaPermissions);
        sharedPromptDelegate=new GeckoSession.PromptDelegate(){
            @Override public GeckoResult<PromptResponse> onFilePrompt(GeckoSession s,FilePrompt p){
                log("IMPORT: Gecko FilePrompt reçu, type="+p.type,1);
                GeckoResult<PromptResponse> clipResult=new GeckoResult<>();
                if(clipboardImages.completeNativeFilePrompt(p,clipResult))return clipResult;
                return pickFile(p);
            }
        };
        session.setPromptDelegate(sharedPromptDelegate);
        // Récupération tardive : ne pas laisser applyUiConfig écraser la sauvegarde.
        recoverDotsAfterCrash();
        session.open(runtime);web.setSession(session);
        runtime.getWebExtensionController().ensureBuiltIn("resource://android/assets/guard/",EXT_ID).accept(ext->{
            if(ext==null){setStatus("Extension absente",0xffff9090);return;}
            session.getWebExtensionController().setMessageDelegate(ext,new WebExtension.MessageDelegate(){
                @Override public void onConnect(WebExtension.Port port){
                    if(port.sender.session!=session){
                        port.disconnect();
                        return;
                    }
                    if("gptweb.conversation".equals(port.name)){
                        conversationPort=port;
                        port.setDelegate(new WebExtension.PortDelegate(){
                            @Override public void onPortMessage(Object msg,WebExtension.Port active){
                                if(!(msg instanceof JSONObject))return;
                                JSONObject input=(JSONObject)msg;
                                if(!"conversation_state".equals(input.optString("type")))return;
                                String title=input.optString("title","");
                                String route=input.optString("route","");
                                if(title.isEmpty() || title.length()>160)return;
                                if(("Conversation ChatGPT".equals(title) ||
                                    "Nouvelle conversation".equals(title)) &&
                                   !"Conversation ChatGPT".equals(currentTitle) &&
                                   !"Nouvelle conversation".equals(currentTitle))return;
                                Uri uri=Uri.parse(currentUrl);
                                if(!route.equals(uri.getPath()) && !"/".equals(route))return;
                                runOnUiThread(()->setConversationTitle(title));
                            }
                            @Override public void onDisconnect(WebExtension.Port inactive){
                                if(conversationPort==inactive)conversationPort=null;
                            }
                        });
                        pushConversationSettings();
                        return;
                    }
                    if("gptweb.links".equals(port.name)){
                        linkPort=port;
                        port.setDelegate(new WebExtension.PortDelegate(){
                            @Override public void onPortMessage(Object msg,WebExtension.Port active){
                                if(!(msg instanceof JSONObject))return;
                                JSONObject input=(JSONObject)msg;
                                if("external_link".equals(input.optString("type")))
                                    offerExternalLink(input.optString("url",""));
                            }
                            @Override public void onDisconnect(WebExtension.Port inactive){
                                if(linkPort==inactive)linkPort=null;
                            }
                        });
                        pushLinkSettings();
                        return;
                    }
                    if(!"gpt6guard".equals(port.name)){
                        port.disconnect();
                        return;
                    }
                    draftPort=port;
                    log("Port natif GeckoView connecte",1);
                    port.setDelegate(new WebExtension.PortDelegate(){
                        @Override public void onPortMessage(Object msg,WebExtension.Port active){
                            if(!(msg instanceof JSONObject))return;
                            JSONObject input=(JSONObject)msg;
                            if("image_native_picker_result".equals(input.optString("type"))){
                                clipboardImages.onNativePickerResult(input);
                                return;
                            }
                            if("image_result".equals(input.optString("type"))){
                                clipboardImages.onResult(input);
                                return;
                            }
                            if("draft_result".equals(input.optString("type"))){
                                if(input.optInt("id",-1)==draftRequest){
                                    boolean inserted=input.optBoolean("ok",false);
                                    if(inserted){
                                        Toast.makeText(MainActivity.this,"Prompt "+pendingDraftName+" ajouté au brouillon",Toast.LENGTH_SHORT).show();
                                    }else{
                                        Toast.makeText(MainActivity.this,"Insertion impossible : "+input.optString("code","erreur"),Toast.LENGTH_LONG).show();
                                    }
                                    log("Insertion de brouillon : "+input.optString("code"),inserted?1:2);
                                }
                                return;
                            }
                            if(!"status".equals(input.optString("type")))return;
                            lastStatus=System.currentTimeMillis();
                            updateStatus(input);
                            JSONObject reply=new JSONObject();
                            try{
                                reply.put("type","config");
                                reply.put("id",input.optInt("id",-1));
                                reply.put("enabled",prefs.getBoolean("enabled",true));
                                reply.put("block",prefs.getBoolean("block",true));
                                reply.put("retry",retry);
                                reply.put("model",appIni.model());
                                reply.put("effort",appIni.effortCode());
                            }catch(Exception ignored){}
                            active.postMessage(reply);
                        }
                        @Override public void onDisconnect(WebExtension.Port inactive){
                            if(draftPort==inactive)draftPort=null;
                            log("Port natif GeckoView deconnecte",2);
                        }
                    });
                }
                @Override public GeckoResult<Object> onMessage(String name,Object message,WebExtension.MessageSender sender){
                    if(!"gpt6guard".equals(name)||sender.session!=session||!(message instanceof JSONObject))return null;
                    JSONObject input=(JSONObject)message;
                    if(!"status".equals(input.optString("type")))return null;
                    lastStatus=System.currentTimeMillis(); updateStatus(input);
                    JSONObject reply=new JSONObject();try{
                        reply.put("enabled",prefs.getBoolean("enabled",true));
                        reply.put("block",prefs.getBoolean("block",true));
                        reply.put("retry",retry);
                        reply.put("model",appIni.model());
                        reply.put("effort",appIni.effortCode());
                    }catch(Exception ignored){}
                    return GeckoResult.fromValue(reply);
                }
            },"gpt6guard");
            log("Extension locale installée",1);
            session.loadUri(launchUrl);
        },e->{setStatus("Extension KO",0xffff9090);log("Extension non installée",3);session.loadUri(HOME);});
        handler.postDelayed(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;if(lastStatus>0&&System.currentTimeMillis()-lastStatus>6500)setStatus("Non vérifié",0xffefcf86);handler.postDelayed(this,2000);}},2000);
        if(!configStorage.treeSelected() &&
           !prefs.getBoolean("publicSetupExplained",false)){
            handler.postDelayed(()->{
                if(isFinishing()||isDestroyed())return;
                prefs.edit().putBoolean("publicSetupExplained",true).apply();
                new AlertDialog.Builder(this)
                    .setTitle("Créer la configuration GPTWEB")
                    .setMessage("Pour utiliser la carte SD, ouvre son dossier Apps dans le sélecteur. Crée Apps avec le sélecteur s'il manque, puis appuie sur Utiliser ce dossier et Autoriser. GPTWEB créera les sous-dossiers, Config.ini et GPTWEB.MD. Si aucune SD n'est présente, choisis le dossier Apps du stockage interne.")
                    .setNegativeButton("Plus tard",null)
                    .setPositiveButton("Choisir Apps",(dialog,choice)->configStorage.selectFolder())
                    .show();
            },1200);
        }
    }
    private void insertPromptDraft(String name,String text){
        WebExtension.Port port=draftPort;
        if(port==null){
            Toast.makeText(this,"ChatGPT n'est pas prêt : ouvre une conversation et réessaie",Toast.LENGTH_LONG).show();
            return;
        }
        try{
            JSONObject message=new JSONObject();
            int request=++draftRequest;
            pendingDraftName=name;
            message.put("type","insert_draft");
            message.put("id",request);
            message.put("text",text);
            port.postMessage(message);
        }catch(Exception exception){
            Toast.makeText(this,"Impossible de préparer le brouillon",Toast.LENGTH_LONG).show();
            log("Demande de brouillon refusée",2);
        }
    }

    private static String validatedWebLink(String value){
        if(value==null || value.length()>8192 || !value.matches("(?i)^https?://.+"))
            return null;
        try{
            Uri u=Uri.parse(value);
            String scheme=u.getScheme();
            if(scheme==null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https")))
                return null;
            if(u.getHost()==null || u.getHost().trim().isEmpty())return null;
            return value;
        }catch(Exception e){return null;}
    }
    private static boolean isChatGPTHost(String value){
        try{
            String host=Uri.parse(value).getHost();
            return host!=null && (host.equalsIgnoreCase("chatgpt.com") ||
                host.equalsIgnoreCase("www.chatgpt.com"));
        }catch(Exception ignored){return false;}
    }
    /** Un clic ordinaire ouvre directement le navigateur Android par défaut. */
    private void offerExternalLink(String value){
        String url=validatedWebLink(value);
        if(url==null)return;
        runOnUiThread(()->{
            // Évite le double lancement si le script et GeckoView signalent le même clic.
            long now=System.currentTimeMillis();
            if(url.equals(previousLinkPrompt) && now-previousLinkPromptAt<1200)return;
            previousLinkPrompt=url;previousLinkPromptAt=now;
            openBrowser(url);
        });
    }
    /** Le menu Ouvrir/Copier n'est accessible que par appui long. */
    private void showLinkContextMenu(String value){
        String url=validatedWebLink(value);
        if(url==null)return;
        runOnUiThread(()->new AlertDialog.Builder(this)
            .setTitle("Lien HTTP(S)")
            .setMessage(url)
            .setItems(new String[]{"Ouvrir","Copier le lien","Annuler"},(d,index)->{
                if(index==0)openBrowser(url);
                else if(index==1){
                    ClipboardManager clipboard=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
                    if(clipboard!=null){
                        clipboard.setPrimaryClip(ClipData.newPlainText("URL",url));
                        Toast.makeText(this,"Lien copié",Toast.LENGTH_SHORT).show();
                    }
                }
            }).show());
    }
    private void openBrowser(String url){
        String valid=validatedWebLink(url);
        if(valid==null)return;
        try{
            Intent external=new Intent(Intent.ACTION_VIEW,Uri.parse(valid));
            external.addCategory(Intent.CATEGORY_BROWSABLE);
            external.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_NEW_DOCUMENT);
            // Résoudre le navigateur choisi par défaut sans rediriger le lien vers GPTWEB.
            Intent browserProbe=new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.example.org/"));
            browserProbe.addCategory(Intent.CATEGORY_BROWSABLE);
            ResolveInfo selected=getPackageManager().resolveActivity(
                browserProbe,PackageManager.MATCH_DEFAULT_ONLY);
            if(selected!=null && selected.activityInfo!=null){
                String pkg=selected.activityInfo.packageName;
                if(pkg!=null && !pkg.equals(getPackageName())
                    && !pkg.equals("android")
                    && !pkg.startsWith("com.android.internal.app"))
                    external.setPackage(pkg);
            }
            startActivity(external);
            log("LIEN: ouverture envoyée au navigateur externe",1);
        }catch(Exception e){
            log("LIEN: navigateur externe indisponible "+e.getClass().getSimpleName(),3);
            Toast.makeText(this,"Impossible d’ouvrir le navigateur",Toast.LENGTH_LONG).show();
        }
    }
    private void pushLinkSettings(){
        WebExtension.Port current=linkPort;
        if(current==null || appIni==null)return;
        try{
            JSONObject settings=new JSONObject();
            settings.put("type","link_config");
            settings.put("display",appIni.getBoolean("LiensAfficherURL",true));
            settings.put("menu",appIni.getBoolean("LiensMenuOuvrirCopier",true));
            current.postMessage(settings);
        }catch(Exception ignored){}
    }

    private boolean showPromptMenu(View anchor){
        boolean diagnostic=appIni.getBoolean("AfficherCaptureDiagnostic",true);
        String[] options=diagnostic?
            new String[]{"Coller une image du presse-papiers","Choisir une image",
                "Prompts textes","Capturer l’affichage pour diagnostic"}:
            new String[]{"Coller une image du presse-papiers","Choisir une image",
                "Prompts textes"};
        new AlertDialog.Builder(this).setTitle("Images et prompts")
            .setItems(options,(dialog,index)->{
                if(index==0)clipboardImages.pasteFromClipboard();
                else if(index==1)clipboardImages.pickImage();
                else if(index==2)promptLibrary.open(anchor);
                else if(diagnostic)captureDiagnostic();
            }).show();
        return true;
    }
    private void setConversationTitle(String title){
        if(title==null || title.trim().isEmpty())return;
        currentTitle=title.trim();
        if(conversationTitleView!=null && !dotsActive)conversationTitleView.setText(currentTitle);
        if(shortcutWindow)ConversationShortcuts.setTaskTitle(this,currentTitle);
    }
    private void pushConversationSettings(){
        WebExtension.Port port=conversationPort;
        if(port==null||appIni==null)return;
        try{
            JSONObject settings=new JSONObject();
            settings.put("type","conversation_config");
            settings.put("showTitle",appIni.getBoolean("AfficherTitreConversation",true));
            settings.put("showTimestamps",appIni.getBoolean("AfficherHorodatageMessages",true));
            port.postMessage(settings);
        }catch(Exception ignored){}
    }

    private AppIni effectiveConfig(){
        if(configStorage!=null && configStorage.available())return configStorage.config();
        String fallback="Model="+prefs.getString("model","6")+
            "\nEffort="+prefs.getString("effort","Élevé")+
            "\nControleAutomatique="+(prefs.getBoolean("enabled",true)?"Oui":"Non")+
            "\nBloquerEnvoiNonConforme="+(prefs.getBoolean("block",true)?"Oui":"Non")+
            "\nReouvrirDerniereConversation="+(prefs.getBoolean("resume",false)?"Oui":"Non")+
            "\nModeBureau="+(prefs.getBoolean("desktop",false)?"Oui":"Non")+
            "\nTailleTexte="+prefs.getInt("zoom",130)+"\n";
        return AppIni.parse(fallback);
    }
    private void syncPreferencesFromIni(){
        if(appIni==null)return;
        prefs.edit()
            .putBoolean("enabled",appIni.getBoolean("ControleAutomatique",true))
            .putBoolean("block",appIni.getBoolean("BloquerEnvoiNonConforme",true))
            .putBoolean("resume",appIni.getBoolean("ReouvrirDerniereConversation",false))
            .putBoolean("desktop",appIni.getBoolean("ModeBureau",false))
            .putInt("zoom",appIni.getInt("TailleTexte",130,100,250))
            .putString("model",appIni.model())
            .putString("effort",appIni.get("Effort"))
            .apply();
    }
    private int color(String setting,int fallback){
        try{
            String value=appIni.get(setting);
            return value.matches("#[0-9A-Fa-f]{6}")?Color.parseColor(value):fallback;
        }catch(Exception ignored){return fallback;}
    }
    private void width(View view,String option,int normal){
        if(view==null)return;
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)view.getLayoutParams();
        if(lp==null)return;
        lp.width=dp(appIni.getInt(option,normal,30,110));
        view.setLayoutParams(lp);
    }
    private void renderPlainButton(Button button,String key,String fallback,int normalWidth){
        if(button==null)return;
        button.setVisibility(appIni.buttonHidden(key)?View.GONE:View.VISIBLE);
        width(button,"Largeur"+key.substring(6),normalWidth);
        String value=appIni.buttonValue(key);
        Bitmap bitmap=appIni.buttonIsImage(key)?configStorage.resourceIcon(value):null;
        android.graphics.drawable.Drawable drawable=bitmap==null?
            null:new BitmapDrawable(getResources(),bitmap);
        // Icone du Dots.png de la carte SD integree en secours lorsque SAF n'est pas lie.
        if(drawable==null && "BoutonDots".equals(key) && appIni.buttonIsImage(key) &&
           value.equalsIgnoreCase("/Carte SD/Apps/GPTWEB/Ressources/Dots.png"))
            drawable=getDrawable(R.drawable.dots);
        button.setCompoundDrawables(null,null,null,null);
        if(drawable!=null){
            drawable.setBounds(0,0,dp(27),dp(27));
            button.setText("");
            button.setCompoundDrawables(drawable,null,null,null);
        }else{
            button.setText(appIni.buttonIsImage(key)?fallback:value);
        }
        button.setGravity(Gravity.CENTER);
    }
    private void renderIconButton(String key,FrameLayout area,ImageButton image,
                                  Button textButton,int fallbackIcon,int normalWidth,
                                  String fallbackText){
        if(area==null)return;
        area.setVisibility(appIni.buttonHidden(key)?View.GONE:View.VISIBLE);
        width(area,"Largeur"+key.substring(6),normalWidth);
        String value=appIni.buttonValue(key);
        boolean wantedImage=appIni.buttonIsImage(key);
        Bitmap bitmap=wantedImage?configStorage.resourceIcon(value):null;
        if(wantedImage){
            if(bitmap!=null)image.setImageBitmap(bitmap);
            else image.setImageResource(fallbackIcon);
            image.setVisibility(View.VISIBLE);
            textButton.setVisibility(View.GONE);
            image.setBackgroundColor(color("CouleurBoutons",0xff2a313c));
        }else{
            textButton.setText(value.isEmpty()?fallbackText:value);
            textButton.setVisibility(View.VISIBLE);
            image.setVisibility(View.GONE);
        }
    }
    private void applyUiConfig(){
        if(appIni==null)return;
        syncPreferencesFromIni();
        pushLinkSettings();
        pushConversationSettings();
        if(rootLayout==null || topBar==null)return;
        int bg=color("CouleurFond",0xff17232b);
        rootLayout.setBackgroundColor(bg);
        topBar.setBackgroundColor(bg);
        if(conversationTitleView!=null){
            conversationTitleView.setBackgroundColor(bg);
            conversationTitleView.setTextColor(color("CouleurTexte",Color.WHITE));
            conversationTitleView.setVisibility(
                appIni.getBoolean("AfficherTitreConversation",true)?View.VISIBLE:View.GONE);
            conversationTitleView.setText(dotsActive?"Dots - bureau 300 %":currentTitle);
        }
        renderPlainButton(homeButton,"BoutonAccueil","Accueil",68);
        homeButton.setVisibility(View.VISIBLE);
        for(int i=0;i<MenuButtons.COUNT;i++)renderConfigSlot(i);
        if(status!=null)status.setVisibility(View.INVISIBLE);
        renderPlainButton(settingsButton,"BoutonParametres","⚙",40);
        settingsButton.setText("⚙");
        settingsButton.setCompoundDrawables(null,null,null,null);
        settingsButton.setVisibility(View.VISIBLE);
        width(settingsButton,"LargeurParametres",40);
        if(runtime!=null)runtime.getSettings().setFontSizeFactor(
            appIni.getInt("TailleTexte",130,100,250)/100f);
        if(session!=null)session.getSettings().setUserAgentMode(
            appIni.getBoolean("ModeBureau",false)?
                GeckoSessionSettings.USER_AGENT_MODE_DESKTOP:GeckoSessionSettings.USER_AGENT_MODE_MOBILE);
    }
    /** Préserve les tailles du menu actuel. Seuls l'apparence et l'action changent. */
    private void renderConfigSlot(int index){
        Button b=configurableButtons[index];
        if(b==null || appIni==null)return;
        MenuButtons.Slot spec=MenuButtons.slot(appIni,index);
        b.setVisibility(spec.enabled?View.VISIBLE:View.GONE);
        b.setContentDescription("Bt"+index+": "+spec.action);
        b.setText(spec.text==null?"":spec.text);
        b.setGravity(Gravity.CENTER);
        b.setIncludeFontPadding(false);
        b.setPadding(0,0,0,0);
        b.setCompoundDrawables(null,null,null,null);
        // Fond permanent supprimé ; surface tactile entière avec effet d'appui limité.
        android.graphics.drawable.GradientDrawable mask=new android.graphics.drawable.GradientDrawable();
        mask.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        mask.setCornerRadius(dp(7));
        mask.setColor(Color.WHITE);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x40ffffff),
            new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT),mask));
        if(!spec.enabled)return;
        android.graphics.drawable.Drawable drawable=null;
        if(spec.image){
            Bitmap bmp=configStorage.resourceIcon(spec.imagePath);
            if(bmp!=null)drawable=new BitmapDrawable(getResources(),bmp);
            else if("Dots".equalsIgnoreCase(spec.action))
                drawable=getDrawable(R.drawable.dots);
            else if("Prompts".equalsIgnoreCase(spec.action))
                drawable=getDrawable(R.drawable.ppts);
            else if("Raccourci".equalsIgnoreCase(spec.action))
                drawable=getDrawable(R.drawable.fleche_raccourci);
        }
        if(drawable!=null){
            // ImageSpan occupe la zone centrale du texte : plus de décalage à gauche.
            drawable.setBounds(0,0,dp(27),dp(27));
            android.text.SpannableString centered=new android.text.SpannableString("\uFFFC");
            centered.setSpan(new android.text.style.ImageSpan(drawable,
                android.text.style.DynamicDrawableSpan.ALIGN_CENTER),
                0,1,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setText(centered);
        }
        b.setOnLongClickListener("Prompts".equalsIgnoreCase(spec.action)?
            v->{leaveDots();return showPromptMenu(v);}:null);
    }
    private void runConfiguredButton(int index,View source){
        if(appIni==null)return;
        MenuButtons.Slot spec=MenuButtons.slot(appIni,index);
        if(!spec.enabled)return;
        String action=spec.action.trim();
        switch(action.toLowerCase(Locale.ROOT)){
            case "dots": confirmDots();return;
            case "modele":requestModelSelection();return;
            case "prompts":leaveDots();promptLibrary.open(source);return;
            case "raccourci":
                leaveDots();
                ConversationShortcuts.offerPin(this,currentUrl,currentTitle);
                return;
            case "accueil":confirmHome();return;
            case "retour":
                if(dotsActive){leaveDots();return;}
                if(canGoBack)session.goBack();
                return;
            case "parametres":settings();return;
            default:
                if(MenuButtons.pythonAction(action)){
                    Toast.makeText(this,
                        "Script Python reconnu, mais interpréteur Python 3 non installé dans GPTWEB.",
                        Toast.LENGTH_LONG).show();
                    log("Bt"+index+": moteur Python absent pour script configuré",2);
                    return;
                }
                Toast.makeText(this,"Action Bt"+index+" inconnue : "+action,
                    Toast.LENGTH_LONG).show();
        }
    }

    private void requestModelSelection(){
        leaveDots();
        retry++;
        setStatus("Sélection demandée",0xffefcf86);
    }
    @Override protected void onResume(){
        super.onResume();
        if(configStorage!=null && configStorage.reload()){
            appIni=effectiveConfig();
            applyUiConfig();
            retry++;
            log("INI: paramètres rechargés sur retour à l'application",1);
        }
    }

    private Button barButton(String value,String description,int width,View.OnClickListener click){
        Button b=button(value,description,click);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setTextSize(12);
        b.setPadding(dp(2),0,dp(2),0);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(width),dp(46)));
        return b;
    }

    private Button button(String text,String label,View.OnClickListener action){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setContentDescription(label);b.setTextSize(14);b.setMinHeight(dp(48));b.setMinimumWidth(dp(46));b.setMinWidth(dp(46));b.setPadding(dp(7),0,dp(7),0);b.setOnClickListener(action);return b;}
    private void setStatus(String text,int color){
        if(status==null)return;
        status.setText(text);
        status.setTextColor(color);
        // Aucun message permanent modèle/effort ; les alertes bloquantes restent visibles.
        boolean warning=(color==0xffff9090 || color==0xffff7070);
        boolean wanted=appIni==null || appIni.getBoolean("AfficherStatut",true);
        status.setVisibility(warning && wanted?View.VISIBLE:View.INVISIBLE);
    }
    private void updateStatus(JSONObject j){
        if(dotsActive)return;
        String s=j.optString("state"),r=j.optString("result");
        boolean ok=j.optBoolean("model")&&appIni.effortCode().equals(j.optString("effort"));
        if(!prefs.getBoolean("enabled",true)||"disabled".equals(s)){setStatus("Contrôle désactivé",0xffeeeeee);}
        else if("working".equals(s)){setStatus("Sélection…",0xffefcf86);}
        else if("menu".equals(s)){setStatus("Menu ouvert",0xffefcf86);}
        else if(ok&&"ok".equals(s)&&j.optBoolean("ready")){setStatus("GPT-"+appIni.model()+" "+appIni.get("Effort")+" ✓",0xff85dfb4);}
        else if("envoi_bloque".equals(r)){setStatus("Envoi bloqué\nRéessayer : 6H",0xffff9090);}
        else if("unknown".equals(s)){setStatus("Non vérifié",0xffefcf86);}
        else{setStatus("Non conforme\nRéessayer : 6H",0xffff9090);}
        String key=s+":"+r+":"+ok;if(!key.equals(previousStatus)){previousStatus=key;log("Sélection visible : "+s+" / "+r+" / conforme="+ok,ok?1:2);}
    }
    private void confirmHome(){
        leaveDots();
        new AlertDialog.Builder(this)
            .setMessage("Revenir à l'accueil ? Un brouillon non envoyé pourrait être perdu.")
            .setNegativeButton("Annuler",null)
            .setPositiveButton("Accueil",(d,w)->{retry++;session.loadUri(HOME);}).show();
    }
    /** Sauvegarde privée préalable : aucun changement de Config.ini ou de carte SD. */
    private boolean snapshotBeforeDots(){
        if(session==null || runtime==null)return false;
        try{
            org.mozilla.geckoview.GeckoRuntimeSettings r=runtime.getSettings();
            dotsSavedFontSizeFactor=r.getFontSizeFactor();
            dotsSavedAutomaticFont=r.getAutomaticFontSizeAdjustment();
            dotsSavedUserAgentMode=session.getSettings().getUserAgentMode();
            dotsSavedViewportMode=session.getSettings().getViewportMode();
            dotsReturnUrl=DotsRoute.contains(currentUrl)?HOME:currentUrl;
            if(dotsReturnUrl==null || dotsReturnUrl.isEmpty())dotsReturnUrl=HOME;
            boolean persisted=getSharedPreferences(DOTS_SNAPSHOT_FILE,MODE_PRIVATE).edit()
                .putBoolean("pending",true)
                .putInt("fontBits",Float.floatToIntBits(dotsSavedFontSizeFactor))
                .putBoolean("autoFont",dotsSavedAutomaticFont)
                .putInt("agent",dotsSavedUserAgentMode)
                .putInt("viewport",dotsSavedViewportMode)
                .putString("previousUrl",dotsReturnUrl)
                .commit();
            dotsSnapshotValid=persisted;
            if(!persisted)log("DOTS: sauvegarde privée impossible",3);
            return persisted;
        }catch(Exception e){
            log("DOTS: sauvegarde interrompue "+e.getClass().getSimpleName(),3);
            return false;
        }
    }
    /** Restauration même après arrêt brutal, avant chargement de la page normale. */
    private void recoverDotsAfterCrash(){
        SharedPreferences saved=getSharedPreferences(DOTS_SNAPSHOT_FILE,MODE_PRIVATE);
        if(!saved.getBoolean("pending",false)||runtime==null)return;
        try{
            org.mozilla.geckoview.GeckoRuntimeSettings r=runtime.getSettings();
            r.setAutomaticFontSizeAdjustment(saved.getBoolean("autoFont",false));
            r.setFontSizeFactor(Float.intBitsToFloat(
                saved.getInt("fontBits",Float.floatToIntBits(1.0f))));
            if(session!=null){
                session.getSettings().setUserAgentMode(saved.getInt("agent",
                    GeckoSessionSettings.USER_AGENT_MODE_MOBILE));
                session.getSettings().setViewportMode(saved.getInt("viewport",
                    GeckoSessionSettings.VIEWPORT_MODE_MOBILE));
            }
            log("DOTS: récupération de tous les réglages après fermeture précédente",1);
        }catch(Exception e){
            log("DOTS: échec récupération du zoom "+e.getClass().getSimpleName(),3);
            return;
        }
        saved.edit().clear().commit();
    }
    /** Ne remet jamais à 100 % : restaure exactement le facteur précédent. */
    private boolean restoreAfterDots(){
        if(!dotsSnapshotValid)return true;
        try{
            org.mozilla.geckoview.GeckoRuntimeSettings r=runtime.getSettings();
            r.setAutomaticFontSizeAdjustment(dotsSavedAutomaticFont);
            r.setFontSizeFactor(dotsSavedFontSizeFactor);
            session.getSettings().setUserAgentMode(dotsSavedUserAgentMode);
            session.getSettings().setViewportMode(dotsSavedViewportMode);
            if(!getSharedPreferences(DOTS_SNAPSHOT_FILE,MODE_PRIVATE)
                    .edit().clear().commit())
                log("DOTS: état privé non effacé, récupération au prochain démarrage",2);
            log("DOTS: taille, agent et viewport initiaux restaurés",1);
            return true;
        }catch(Exception e){
            // L'instantané privé subsiste si la restauration échoue.
            log("DOTS: RESTAURATION INCOMPLETE "+e.getClass().getSimpleName(),3);
            return false;
        }finally{
            dotsSnapshotValid=false;
        }
    }
    private static boolean dotsAuthNavigation(String url){
        try{
            Uri u=Uri.parse(url);
            if(!"https".equalsIgnoreCase(u.getScheme()))return false;
            String h=u.getHost();
            if("auth.openai.com".equalsIgnoreCase(h)||
               "accounts.google.com".equalsIgnoreCase(h))return true;
            String p=u.getPath();
            return "chatgpt.com".equalsIgnoreCase(h) && p!=null &&
                (p.startsWith("/auth/")||p.startsWith("/login")||
                 p.startsWith("/api/auth/"));
        }catch(Exception e){return false;}
    }
    private void confirmDots(){
        if(dotsActive)return;
        if(session==null || runtime==null || web==null || web.getSession()!=session){
            log("DOTS: navigateur principal inaccessible",3);
            return;
        }
        if(!snapshotBeforeDots()){
            Toast.makeText(this,"Impossible de sauvegarder l'affichage avant Dots",
                Toast.LENGTH_LONG).show();
            return;
        }
        dotsActive=true;
        dotsReachedRoute=false;
        try{
            // Même session et mêmes cookies : ne JAMAIS créer de navigateur supplémentaire.
            session.getSettings().setUserAgentMode(
                GeckoSessionSettings.USER_AGENT_MODE_DESKTOP);
            session.getSettings().setViewportMode(
                GeckoSessionSettings.VIEWPORT_MODE_DESKTOP);
            session.loadUri(DOTS);
            if(conversationTitleView!=null)conversationTitleView.setText("Dots - bureau 300 %");
            log("DOTS: route chargée dans la session existante ; paramètres sauvegardés",1);
        }catch(Exception e){
            log("DOTS: échec ouverture "+e.getClass().getSimpleName(),3);
            leaveDots();
        }
    }
    private void leaveDots(){leaveDots(true);}
    /** Sortie à la demande : revenir à la page d'avant. Navigation externe : garder la nouvelle page. */
    private void leaveDots(boolean returnToPrevious){
        if(!dotsActive && !dotsSnapshotValid)return;
        String returnUrl=dotsReturnUrl;
        dotsActive=false;
        dotsReachedRoute=false;
        boolean restored=restoreAfterDots();
        if(conversationTitleView!=null)conversationTitleView.setText(currentTitle);
        lastStatus=0;
        setStatus("Non vérifié",0xffefcf86);
        if(restored && returnToPrevious && session!=null && returnUrl!=null &&
            !returnUrl.isEmpty()){
            try{session.loadUri(returnUrl);}
            catch(Exception e){log("DOTS: retour URL impossible "+e.getClass().getSimpleName(),3);}
        }
        log("DOTS: navigateur existant et configuration initiale rétablis",1);
    }
    /** Sortie également lors de la mise en arrière-plan de GPTWEB. */
    @Override protected void onStop(){
        if(dotsActive)leaveDots();
        super.onStop();
    }
    private void showUpdates(){
        String installed="inconnue";
        try{installed=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
        catch(Exception ignored){}
        String version=installed;
        new AlertDialog.Builder(this)
            .setTitle("Mises à jour GPTWEB")
            .setMessage("Version installée : "+version+"\\n\\nLes versions complètes et les correctifs incrémentiels sont publiés sur GitHub. Les correctifs déjà publiés peuvent nécessiter l'utilitaire GPTWEB Correctif.\\n\\nAucune modification de Config.ini ni des autres fichiers personnels.")
            .setNegativeButton("Fermer",null)
            .setPositiveButton("Versions GitHub",(d,w)->
                openBrowser("https://github.com/SamSamantha1977/GPTWEB/releases"))
            .show();
    }
    private void settings(){
        leaveDots();
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(20),dp(10),dp(20),dp(10));
        ScrollView scroll=new ScrollView(this);
        scroll.addView(l);
        TextView iniInfo=new TextView(this);
        iniInfo.setText(configStorage.available()?
            "Configuration active : Apps/GPTWEB/Config.ini":
            "Configuration non reliée : choisis Apps sur la carte SD.");
        iniInfo.setTextSize(13);
        l.addView(iniInfo);
        // Les mises à jour sont accessibles uniquement dans Paramètres, jamais dans la barre.
        l.addView(button("Mises à jour",
            "Voir la version installée et les correctifs sur GitHub",
            v->showUpdates()));

        l.addView(button("Créer ou relier Apps/GPTWEB (Config.ini)",
            "Choisir Carte SD / Apps, ou le dossier GPTWEB existant",
            v->configStorage.selectFolder()));
        l.addView(button("Recharger Config.ini",
            "Relire les paramètres modifiés depuis la carte SD",
            v->{
                configStorage.reload();
                appIni=effectiveConfig();
                applyUiConfig();
                retry++;
                Toast.makeText(this,configStorage.available()?
                    "Configuration INI rechargée":"Config.ini non accessible",
                    Toast.LENGTH_LONG).show();
            }));

        Switch enable=new Switch(this);
        enable.setText("Sélection automatique GPT-"+appIni.model()+" "+appIni.get("Effort"));
        enable.setChecked(appIni.getBoolean("ControleAutomatique",true));l.addView(enable);
        Switch block=new Switch(this);
        block.setText("Bloquer les envois reconnus si non conforme");
        block.setChecked(appIni.getBoolean("BloquerEnvoiNonConforme",true));l.addView(block);
        Switch resume=new Switch(this);
        resume.setText("Rouvrir la dernière conversation");
        resume.setChecked(appIni.getBoolean("ReouvrirDerniereConversation",false));l.addView(resume);
        Switch desktop=new Switch(this);
        desktop.setText("Mode site de bureau (agent Firefox)");
        desktop.setChecked(appIni.getBoolean("ModeBureau",false));l.addView(desktop);
        TextView label=new TextView(this);
        label.setTextSize(17);l.addView(label);
        SeekBar zoom=new SeekBar(this);
        zoom.setMax(15);
        zoom.setProgress((appIni.getInt("TailleTexte",130,100,250)-100)/10);
        label.setText("Taille du texte : "+(100+zoom.getProgress()*10)+" %");
        l.addView(zoom);
        zoom.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int n,boolean u){
                label.setText("Taille du texte : "+(100+n*10)+" %");
            }
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });
        l.addView(button("Choisir dossier de prompts",
            "Sélectionner Carte SD / Apps / GPTWEB / RaccBtPpt",
            v->promptLibrary.chooseFolder()));
        l.addView(button("Autorisations Android",
            "Ouvrir les informations et autorisations de GPTWEB",v->{
            try{
                startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:"+getPackageName())));
            }catch(Exception exception){
                Toast.makeText(this,"Informations de l'application indisponibles",Toast.LENGTH_LONG).show();
            }
        }));
        if(appIni.getBoolean("AfficherCollageImages",true)){
            l.addView(button("Coller image du presse-papiers",
                "Ajouter une image au brouillon sans envoyer",
                v->clipboardImages.pasteFromClipboard()));
            l.addView(button("Choisir une image",
                "Ajouter une image depuis le stockage Android",
                v->clipboardImages.pickImage()));
        }
        if(appIni.getBoolean("AfficherFermetureFenetre",true)){
            l.addView(button("Fermer cette fenêtre",
                "Fermer cette fenêtre et libérer sa session",v->
                new AlertDialog.Builder(this)
                    .setMessage("Fermer cette fenêtre GPTWEB ? Un brouillon non envoyé pourrait être perdu. Les autres fenêtres resteront ouvertes.")
                    .setNegativeButton("Annuler",null)
                    .setPositiveButton("Fermer",(dialog,choice)->finishAndRemoveTask()).show()));
        }
        TextView note=new TextView(this);
        note.setText("Le modèle, l'effort, les boutons, les libellés, les couleurs et les autres options sont documentés dans Config.ini. Une modification de l'affichage peut nécessiter un rechargement. Le contrôle ne certifie pas le moteur serveur.");
        l.addView(note);
        new AlertDialog.Builder(this).setTitle("Paramètres "+appIni.get("NomApplication"))
            .setView(scroll).setNegativeButton("Annuler",null).setPositiveButton("Appliquer",(d,w)->{
                int z=100+zoom.getProgress()*10;
                boolean change=z!=prefs.getInt("zoom",130) ||
                    desktop.isChecked()!=prefs.getBoolean("desktop",false);
                Map<String,String> updates=new LinkedHashMap<>();
                updates.put("ControleAutomatique",enable.isChecked()?"Oui":"Non");
                updates.put("BloquerEnvoiNonConforme",block.isChecked()?"Oui":"Non");
                updates.put("ReouvrirDerniereConversation",resume.isChecked()?"Oui":"Non");
                updates.put("ModeBureau",desktop.isChecked()?"Oui":"Non");
                updates.put("TailleTexte",String.valueOf(z));
                if(configStorage.available()){
                    if(!configStorage.update(updates))return;
                    appIni=effectiveConfig();
                    applyUiConfig();
                }else{
                    prefs.edit().putBoolean("enabled",enable.isChecked())
                        .putBoolean("block",block.isChecked())
                        .putBoolean("resume",resume.isChecked())
                        .putBoolean("desktop",desktop.isChecked())
                        .putInt("zoom",z).apply();
                    appIni=effectiveConfig();
                    applyUiConfig();
                    Toast.makeText(this,"Réglages locaux conservés. Sélectionne Apps/GPTWEB pour utiliser Config.ini.",Toast.LENGTH_LONG).show();
                }
                retry++;
                if(change){
                    new AlertDialog.Builder(this)
                        .setMessage("Recharger maintenant pour appliquer l'affichage ? Le brouillon peut être perdu.")
                        .setNegativeButton("Plus tard",null)
                        .setPositiveButton("Recharger",(a,b)->session.reload())
                        .show();
                }
            }).show();
    }

    /** File input HTML : transmet la sélection Android directement à GeckoView.
     * Ne remplace pas l'import par un événement JavaScript synthétique.
     */
    private GeckoResult<GeckoSession.PromptDelegate.PromptResponse> pickFile(GeckoSession.PromptDelegate.FilePrompt p){
        GeckoResult<GeckoSession.PromptDelegate.PromptResponse> result=new GeckoResult<>();
        if(filePrompt!=null){
            log("IMPORT: demande concurrente refusee",2);
            result.complete(p.dismiss());
            return result;
        }
        filePrompt=p;fileResult=result;
        boolean folder=p.type==GeckoSession.PromptDelegate.FilePrompt.Type.FOLDER;
        Intent intent=new Intent(folder?Intent.ACTION_OPEN_DOCUMENT_TREE:Intent.ACTION_OPEN_DOCUMENT);
        if(!folder){
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            List<String> accepted=new ArrayList<>();
            if(p.mimeTypes!=null){
                for(String mime:p.mimeTypes){
                    if(mime!=null && mime.matches("[a-zA-Z0-9!#$&^_.+-]+/[a-zA-Z0-9!#$&^_.+*\\-]+"))
                        accepted.add(mime);
                }
            }
            // Les photos utilisent le fournisseur Galerie/Photos Android.
            // Les documents utilisent le selecteur SAF.
            boolean onlyImages=!accepted.isEmpty();
            for(String acceptedMime:accepted){
                if(!acceptedMime.toLowerCase(Locale.ROOT).startsWith("image/")){
                    onlyImages=false;break;
                }
            }
            if(onlyImages)intent.setAction(Intent.ACTION_GET_CONTENT);
            if(accepted.size()==1)intent.setType(accepted.get(0));
            else{
                intent.setType("*/*");
                if(!accepted.isEmpty())
                    intent.putExtra(Intent.EXTRA_MIME_TYPES,accepted.toArray(new String[0]));
            }
            if(p.type==GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE)
                intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        log("IMPORT: demande du site recue, type="+p.type+
            ", types_acceptes="+(p.mimeTypes==null?0:p.mimeTypes.length),1);
        try{
            startActivityForResult(intent,PICK_FILE);
            log("IMPORT: selecteur Android ouvert",1);
        }catch(Exception exception){
            log("IMPORT: echec ouverture selecteur "+exception.getClass().getSimpleName(),3);
            // Repli GET_CONTENT quand le fournisseur SAF n'est pas disponible.
            if(!folder){
                try{
                    Intent fallback=new Intent(Intent.ACTION_GET_CONTENT)
                        .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    if(p.type==GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE)
                        fallback.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
                    startActivityForResult(fallback,PICK_FILE);
                    log("IMPORT: selecteur de secours ouvert",1);
                    return result;
                }catch(Exception retry){
                    log("IMPORT: selecteur secours indisponible "+retry.getClass().getSimpleName(),3);
                }
            }
            filePrompt=null;fileResult=null;
            result.complete(p.dismiss());
            Toast.makeText(this,"Sélecteur de fichiers Android indisponible",Toast.LENGTH_LONG).show();
        }
        return result;
    }

    /** Capture volontaire et locale : utile si le site empêche tout ajout de capture. */
    private void captureDiagnostic(){
        new AlertDialog.Builder(this)
            .setTitle("Capturer le contenu de GPT6Web ?")
            .setMessage("La capture peut contenir ta conversation. Elle sera enregistrée uniquement dans les fichiers privés de GPT6Web, sans aucun envoi.")
            .setNegativeButton("Annuler",null)
            .setPositiveButton("Enregistrer",(d,w)->{
                if(web==null){return;}
                web.capturePixels().accept(bitmap->{
                    if(bitmap==null){
                        Toast.makeText(this,"Capture impossible",Toast.LENGTH_LONG).show();
                        log("CAPTURE: bitmap absent",2);
                        return;
                    }
                    File target=new File(getFilesDir(),"diagnostic-affichage.png");
                    try(FileOutputStream out=new FileOutputStream(target)){
                        if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))
                            throw new IOException("compression failed");
                        log("CAPTURE: enregistrée localement (aucun upload)",1);
                        Toast.makeText(this,"Capture privée enregistrée dans GPT6Web",Toast.LENGTH_LONG).show();
                    }catch(Exception ex){
                        log("CAPTURE: échec "+ex.getClass().getSimpleName(),3);
                        Toast.makeText(this,"Impossible d'enregistrer la capture",Toast.LENGTH_LONG).show();
                    }
                },error->{
                    log("CAPTURE: moteur indisponible",3);
                    Toast.makeText(this,"Capture indisponible : affichage non actif",Toast.LENGTH_LONG).show();
                });
            }).show();
    }
    private void saveResponse(WebResponse response){
        if(response.body==null)return;
        if(download!=null){close(response.body);Toast.makeText(this,"Un téléchargement est déjà en cours",Toast.LENGTH_SHORT).show();return;}
        String name="FichierChatGPT";String disposition=response.headers.get("content-disposition");
        if(disposition!=null){Matcher m=Pattern.compile("filename=\"?([^\";]+)",Pattern.CASE_INSENSITIVE).matcher(disposition);if(m.find())name=m.group(1).trim();}
        else{String p=Uri.parse(response.uri).getLastPathSegment();if(p!=null&&!p.isEmpty())name=p;}
        name=name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]","_");if(name.length()>120)name=name.substring(0,120);if(name.isEmpty()||name.equals(".")||name.equals(".."))name="FichierChatGPT";
        download=response;
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,name);
        try{startActivityForResult(i,SAVE_FILE);}catch(Exception e){close(response.body);download=null;}
    }
    @Override protected void onActivityResult(int request,int code,Intent data){super.onActivityResult(request,code,data);
        if(request==PromptLibrary.REQUEST_FOLDER){promptLibrary.onFolderSelected(code,data);return;}
        if(request==ConfigStorage.REQUEST_TREE){
            if(configStorage.onFolderSelected(code,data)){
                appIni=effectiveConfig();
                applyUiConfig();
                retry++;
                Toast.makeText(this,"Dossier GPTWEB prêt : Config.ini, GPTWEB.MD et ressources",Toast.LENGTH_LONG).show();
            }
            return;
        }
        if(request==ClipboardImages.REQUEST_IMAGE){clipboardImages.onPicked(code,data);return;}
        if(request==PICK_FILE&&filePrompt!=null){
            final GeckoSession.PromptDelegate.FilePrompt p=filePrompt;
            final GeckoResult<GeckoSession.PromptDelegate.PromptResponse> response=fileResult;
            final LinkedHashSet<Uri> selected=new LinkedHashSet<>();
            if(code==RESULT_OK&&data!=null){
                if(data.getClipData()!=null){
                    for(int n=0;n<data.getClipData().getItemCount()&&n<20;n++){
                        Uri u=data.getClipData().getItemAt(n).getUri();
                        if(u!=null)selected.add(u);
                    }
                }
                if(data.getData()!=null)selected.add(data.getData());
            }
            if(selected.isEmpty()){
                filePrompt=null;fileResult=null;
                response.complete(p.dismiss());
                log("IMPORT: selection annulee ou vide",2);
                return;
            }
            new Thread(()->{
                List<Uri> staged=new ArrayList<>();
                for(Uri source:selected){
                    try{
                        if(p.type==GeckoSession.PromptDelegate.FilePrompt.Type.FOLDER)
                            staged.add(source);
                        else staged.add(AttachmentFiles.stage(getApplicationContext(),source));
                    }catch(Exception exception){
                        log("IMPORT: copie privee impossible "+exception.getClass().getSimpleName(),2);
                    }
                }
                runOnUiThread(()->{
                    if(filePrompt!=p || isFinishing() || isDestroyed())return;
                    filePrompt=null;fileResult=null;
                    try{
                        if(staged.isEmpty() || staged.size()!=selected.size()){
                            response.complete(p.dismiss());
                            Toast.makeText(this,"Import incomplet : aucun fichier transmis",Toast.LENGTH_LONG).show();
                            return;
                        }
                        response.complete(p.confirm(getApplicationContext(),staged.toArray(new Uri[0])));
                        log("IMPORT: "+staged.size()+" fichier(s) prepare(s) pour Gecko",1);
                        Toast.makeText(this,"Fichier propose a ChatGPT. Verifie sa miniature avant l'envoi.",Toast.LENGTH_LONG).show();
                    }catch(Exception exception){
                        log("IMPORT: echec confirmation "+exception.getClass().getSimpleName(),3);
                        try{response.complete(p.dismiss());}catch(Exception ignored){}
                        Toast.makeText(this,"Le fichier ne peut pas etre transmis a ChatGPT",Toast.LENGTH_LONG).show();
                    }
                });
            },"attachment-reader").start();
        }
        if(request==SAVE_FILE&&download!=null){WebResponse r=download;download=null;
            if(code!=RESULT_OK||data==null||data.getData()==null){close(r.body);return;}Uri target=data.getData();
            new Thread(()->{try(InputStream in=r.body;OutputStream out=getContentResolver().openOutputStream(target)){if(out==null)throw new IOException();byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);runOnUiThread(()->Toast.makeText(this,"Fichier enregistré",Toast.LENGTH_SHORT).show());}catch(Exception ex){log("Téléchargement incomplet",3);runOnUiThread(()->Toast.makeText(this,"Échec : fichier éventuellement incomplet",Toast.LENGTH_LONG).show());}},"download").start();}
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(mediaPermissions!=null)mediaPermissions.onPermissionResult(code,results);
    }
    private void close(InputStream in){if(in!=null)try{in.close();}catch(IOException ignored){}}
    private synchronized void log(String message,int type){
        try{File f=new File(getFilesDir(),"GPT6Web.log");if(f.length()>262144) {File old=new File(getFilesDir(),"GPT6Web.previous.log");if(old.exists())old.delete();f.renameTo(old);}
            Date d=new Date();String time=new SimpleDateFormat("HH:mm:ss.SSS",Locale.US).format(d),date=new SimpleDateFormat("MM-dd-yyyy",Locale.US).format(d);
            try(FileWriter w=new FileWriter(f,true)){w.write("<![LOG["+message.replace("]LOG]!>","")+"]LOG]!><time=\""+time+"\" date=\""+date+"\" component=\"GPT6Web\" context=\"\" type=\""+type+"\" thread=\"0\" file=\"\">\n");}}
        catch(IOException ignored){}
    }
    @Override public void onBackPressed(){
        if(dotsActive){leaveDots();return;}
        if(canGoBack)session.goBack();
        else if(shortcutWindow)finishAndRemoveTask();
        else super.onBackPressed();
    }
    @Override protected void onDestroy(){
        leaveDots(false);
        handler.removeCallbacksAndMessages(null);
        if(download!=null)close(download.body);
        try{if(web!=null)web.releaseSession();}catch(Exception ignored){}
        if(session!=null)session.close();
        if(mediaPermissions!=null)mediaPermissions.onDestroy();
        if(clipboardImages!=null)clipboardImages.onDestroy();
        log("Fenêtre fermée ; session Gecko libérée",1);
        super.onDestroy();
    }
}
