package fr.sam.gptweb;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.widget.EditText;
import android.widget.Toast;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

final class ConversationShortcuts {
    static final String ACTION_OPEN = "fr.sam.gptweb.action.OPEN_CONVERSATION";
    static final String EXTRA_TITLE = "fr.sam.gptweb.extra.SHORTCUT_TITLE";
    private ConversationShortcuts() {}

    static String canonicalUrl(String source) {
        if (source == null || source.isEmpty()) return null;
        Uri uri;
        try { uri = Uri.parse(source); } catch (Exception exception) { return null; }
        if (!"https".equals(uri.getScheme()) || !"chatgpt.com".equalsIgnoreCase(uri.getHost())) return null;
        String path = uri.getPath();
        if (path == null) return null;
        if (path.endsWith("/") && path.length() > 1) path = path.substring(0, path.length()-1);
        boolean normal = path.matches("/c/[a-zA-Z0-9_-]+");
        boolean custom = path.matches("/g/[a-zA-Z0-9_-]+/c/[a-zA-Z0-9_-]+");
        if (!normal && !custom) return null;
        return "https://chatgpt.com" + path;
    }

    static String cleanTitle(String input) {
        String title = input == null ? "" : input.trim();
        title = title.replaceAll("(?i)\\s*[-–—]\\s*ChatGPT\\s*$", "").trim();
        if (title.isEmpty() || "ChatGPT".equalsIgnoreCase(title)) title = "Conversation ChatGPT";
        if (title.length() > 70) title = title.substring(0, 70).trim();
        return title;
    }

    private static String stableId(String url) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(url.getBytes(StandardCharsets.UTF_8));
            StringBuilder id = new StringBuilder("conversation_");
            for (int i=0;i<16;i++) id.append(String.format(Locale.ROOT,"%02x", digest[i] & 255));
            return id.toString();
        } catch (Exception ignored) {
            return "conversation_" + Integer.toHexString(url.hashCode());
        }
    }

    static void offerPin(Activity activity, String currentUrl, String currentTitle) {
        final String url = canonicalUrl(currentUrl);
        if (url == null) {
            Toast.makeText(activity,"Ouvre d'abord une conversation ChatGPT pour créer son raccourci.",Toast.LENGTH_LONG).show();
            return;
        }
        ShortcutManager manager = activity.getSystemService(ShortcutManager.class);
        if (manager == null || !manager.isRequestPinShortcutSupported()) {
            Toast.makeText(activity,"Le lanceur Android ne permet pas l'ajout de raccourcis.",Toast.LENGTH_LONG).show();
            return;
        }
        EditText name = new EditText(activity);
        name.setSingleLine(true);
        name.setSelectAllOnFocus(true);
        name.setText(cleanTitle(currentTitle));
        int pad = Math.round(18 * activity.getResources().getDisplayMetrics().density);
        name.setPadding(pad,pad,pad,pad);
        new AlertDialog.Builder(activity)
            .setTitle("Raccourci de cette conversation")
            .setMessage("Nom du raccourci sur l'écran d'accueil :")
            .setView(name)
            .setNegativeButton("Annuler",null)
            .setPositiveButton("Ajouter", (dialog,which)->{
                String label=cleanTitle(name.getText().toString());
                Intent launch = new Intent(activity, ShortcutRouterActivity.class);
                launch.setAction(ACTION_OPEN);
                launch.setData(Uri.parse(url));
                launch.putExtra(EXTRA_TITLE,label);
                ShortcutInfo shortcut = new ShortcutInfo.Builder(activity,stableId(url))
                    .setShortLabel(label)
                    .setLongLabel(label)
                    .setIcon(Icon.createWithResource(activity,R.drawable.fleche_raccourci))
                    .setIntent(launch)
                    .build();
                try {
                    if(!manager.requestPinShortcut(shortcut,null)){
                        Toast.makeText(activity,"Raccourci refusé par le lanceur Android.",Toast.LENGTH_LONG).show();
                    }
                } catch(Exception exception) {
                    Toast.makeText(activity,"Création du raccourci impossible.",Toast.LENGTH_LONG).show();
                }
            }).show();
    }

    static void setTaskTitle(Activity activity,String title) {
        try {
            activity.setTaskDescription(
                new ActivityManager.TaskDescription("GPT6Web - " + cleanTitle(title)));
        } catch(Exception ignored) {}
    }
}
