package fr.sam.gptweb;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class PromptLibrary {
    static final int REQUEST_FOLDER = 31;
    private static final String FOLDER_KEY = "promptFolderUri";
    private static final String CURRENT_SD_FOLDER = ":Apps/GPTWEB/RaccBtPpt";
    private static final String PREVIOUS_SD_FOLDER = ":GPTWEB/RaccBtPpt";
    private static final int MAX_FILE_BYTES = 524288;
    private final Activity activity;
    private final SharedPreferences preferences;
    private final Inserter inserter;
    private final ConfigStorage configStorage;
    private PopupWindow popup;

    interface Inserter {
        void insert(String title, String draft);
    }

    private static final class Entry {
        final String title;
        final String documentId;
        Entry(String title, String documentId) {
            this.title = title;
            this.documentId = documentId;
        }
    }

    PromptLibrary(Activity activity, SharedPreferences preferences, Inserter inserter,
                  ConfigStorage configStorage) {
        this.activity=activity;
        this.preferences=preferences;
        this.inserter=inserter;
        this.configStorage=configStorage;
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private void toast(String message) {
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
    }

    void open(View anchor) {
        // With the already-authorized Apps/GPTWEB tree, DossierPrompts from
        // Config.ini takes precedence. No separate folder grant is required.
        if(configStorage!=null && configStorage.available()){
            Uri prompts=configStorage.promptFolder();
            Uri tree=configStorage.tree();
            if(prompts==null || tree==null){
                toast("DossierPrompts introuvable dans Apps/GPTWEB : vérifie Config.ini");
                return;
            }
            try{
                List<Entry> files=listEntries(tree,prompts);
                if(files.isEmpty()){
                    toast("Aucun fichier .txt dans le dossier DossierPrompts");
                    return;
                }
                showPopup(anchor,tree,files);
            }catch(Exception exception){
                toast("Impossible de lire DossierPrompts : "+exception.getClass().getSimpleName());
            }
            return;
        }
        String saved = preferences.getString(FOLDER_KEY, "");
        if (saved.isEmpty()) {
            new AlertDialog.Builder(activity)
                .setTitle("Dossier des prompts")
                .setMessage("Choisir le dossier Carte SD / Apps / GPTWEB / RaccBtPpt. GPT6Web ne demande qu'un accès en lecture.")
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Choisir", (dialog, id) -> chooseFolder())
                .show();
            return;
        }

        final Uri tree = Uri.parse(saved);
        String treeId;
        try { treeId = DocumentsContract.getTreeDocumentId(tree); }
        catch (Exception exception) { treeId = ""; }
        if (treeId.endsWith(PREVIOUS_SD_FOLDER)) {
            new AlertDialog.Builder(activity)
                .setTitle("Dossier des prompts déplacé")
                .setMessage("Le dossier se trouve désormais sur Carte SD / Apps / GPTWEB / RaccBtPpt. Autoriser son nouvel emplacement.")
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Choisir", (dialog, id) -> chooseFolder())
                .show();
            return;
        }
        final List<Entry> entries;
        try {
            entries = listEntries(tree,tree);
        } catch (Exception exception) {
            new AlertDialog.Builder(activity)
                .setTitle("Dossier inaccessible")
                .setMessage("L'autorisation du dossier n'est plus disponible. Choisir à nouveau Carte SD / Apps / GPTWEB / RaccBtPpt.")
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Choisir", (dialog, id) -> chooseFolder())
                .show();
            return;
        }

        if (entries.isEmpty()) {
            new AlertDialog.Builder(activity)
                .setTitle("Aucun fichier .txt")
                .setMessage("Ce dossier ne contient aucun fichier .txt accessible.")
                .setNegativeButton("Fermer", null)
                .setPositiveButton("Changer le dossier", (dialog, id) -> chooseFolder())
                .show();
            return;
        }
        showPopup(anchor, tree, entries);
    }

    private List<Entry> listEntries(Uri tree, Uri folder) {
        String directoryId=folder.equals(tree)?DocumentsContract.getTreeDocumentId(tree):
            DocumentsContract.getDocumentId(folder);
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree,directoryId);
        String[] columns = new String[] {
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        };
        List<Entry> files = new ArrayList<>();
        try (Cursor cursor = activity.getContentResolver().query(children, columns, null, null, null)) {
            if (cursor == null) throw new IllegalStateException("Provider indisponible");
            int idIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID);
            int nameIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
            int mimeIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE);
            while (cursor.moveToNext()) {
                String id = cursor.getString(idIndex);
                String name = cursor.getString(nameIndex);
                String mime = cursor.getString(mimeIndex);
                if (id == null || name == null) continue;
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) continue;
                if (!name.toLowerCase(Locale.ROOT).endsWith(".txt")) continue;
                String display = name.substring(0, name.length() - 4);
                if (!display.isEmpty()) files.add(new Entry(display, id));
            }
        }
        files.sort(Comparator.comparing(e -> e.title.toLowerCase(Locale.ROOT)));
        return files;
    }

    private void showPopup(View anchor, Uri tree, List<Entry> files) {
        List<String> names = new ArrayList<>();
        for (Entry file : files) names.add(file.title);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                activity, android.R.layout.simple_list_item_1, names) {
            @Override public View getView(int position, View recycled, android.view.ViewGroup parent) {
                TextView text = (TextView)super.getView(position, recycled, parent);
                text.setTextColor(Color.WHITE);
                text.setTextSize(15);
                text.setGravity(Gravity.CENTER_VERTICAL);
                text.setSingleLine(true);
                text.setEllipsize(android.text.TextUtils.TruncateAt.END);
                text.setHeight(dp(49));
                text.setPadding(dp(13), 0, dp(13), 0);
                return text;
            }
        };

        ListView list = new ListView(activity);
        list.setAdapter(adapter);
        list.setBackgroundColor(Color.rgb(35, 44, 54));
        list.setDivider(new ColorDrawable(Color.rgb(65, 77, 89)));
        list.setDividerHeight(dp(1));
        list.setVerticalScrollBarEnabled(true);
        list.setFastScrollEnabled(files.size() > 25);

        popup = new PopupWindow(list,
                Math.min(dp(265), activity.getResources().getDisplayMetrics().widthPixels - dp(16)),
                dp(3 * 50),
                true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.rgb(35, 44, 54)));
        popup.setOutsideTouchable(true);
        popup.setElevation(dp(9));
        popup.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
        list.setOnItemClickListener((parent, view, position, id) -> {
            Entry file = files.get(position);
            popup.dismiss();
            loadPrompt(tree, file);
        });
        popup.showAsDropDown(anchor, 0, dp(2), Gravity.END);
    }

    private void loadPrompt(Uri tree, Entry file) {
        new Thread(() -> {
            try {
                Uri uri = DocumentsContract.buildDocumentUriUsingTree(tree, file.documentId);
                byte[] bytes;
                try (InputStream input = activity.getContentResolver().openInputStream(uri)) {
                    if (input == null) throw new IllegalStateException("Fichier inaccessible");
                    ByteArrayOutputStream output = new ByteArrayOutputStream();
                    byte[] buffer = new byte[8192];
                    int size;
                    while ((size = input.read(buffer)) != -1) {
                        if (output.size() + size > MAX_FILE_BYTES)
                            throw new IllegalArgumentException("Fichier de plus de 512 Kio");
                        output.write(buffer, 0, size);
                    }
                    bytes = output.toByteArray();
                }
                String text = decode(bytes);
                activity.runOnUiThread(() -> {
                    if (text.isEmpty()) {
                        toast("Le fichier " + file.title + ".txt est vide");
                    } else {
                        inserter.insert(file.title, text);
                    }
                });
            } catch (Exception exception) {
                activity.runOnUiThread(() ->
                    toast("Impossible de lire " + file.title + ".txt : " + exception.getMessage()));
            }
        }, "prompt-sd-reader").start();
    }

    private static String decode(byte[] bytes) throws CharacterCodingException {
        if (bytes.length >= 3 && (bytes[0] & 255) == 239
            && (bytes[1] & 255) == 187 && (bytes[2] & 255) == 191) {
            return new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
        }
        if (bytes.length >= 2 && (bytes[0] & 255) == 255 && (bytes[1] & 255) == 254) {
            return new String(bytes, 2, bytes.length - 2, StandardCharsets.UTF_16LE);
        }
        if (bytes.length >= 2 && (bytes[0] & 255) == 254 && (bytes[1] & 255) == 255) {
            return new String(bytes, 2, bytes.length - 2, StandardCharsets.UTF_16BE);
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException ignored) {
            return Charset.forName("windows-1252").decode(ByteBuffer.wrap(bytes)).toString();
        }
    }

    void chooseFolder() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
            | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        // Guider le sélecteur vers le dossier déjà existant sur la carte SD externe.
        try {
            Uri initial = DocumentsContract.buildDocumentUri(
                "com.android.externalstorage.documents",
                "3839-3738:Apps/GPTWEB/RaccBtPpt");
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, initial);
        } catch (Exception ignored) {}
        try {
            activity.startActivityForResult(intent, REQUEST_FOLDER);
        } catch (Exception exception) {
            toast("Sélecteur de dossier indisponible");
        }
    }

    void onFolderSelected(int result, Intent data) {
        if (result != Activity.RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        String selected;
        try { selected = DocumentsContract.getTreeDocumentId(uri); }
        catch(Exception exception) { selected = ""; }
        if (!selected.endsWith(CURRENT_SD_FOLDER)) {
            toast("Choisis exactement Carte SD / Apps / GPTWEB / RaccBtPpt");
            return;
        }
        try {
            activity.getContentResolver().takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            preferences.edit().putString(FOLDER_KEY, uri.toString()).apply();
            toast("Dossier Apps/GPTWEB/RaccBtPpt enregistré. Ouvre le menu Ppts.");
        } catch (Exception exception) {
            toast("Autorisation de lecture non conservée : " + exception.getMessage());
        }
    }
}
