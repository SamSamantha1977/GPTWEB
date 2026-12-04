package fr.sam.gptweb;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Configuration texte INI UTF-8 : commentaires ';' ou '#', sections facultatives.
 * Les inconnues, commentaires et lignes existantes sont conservés.
 * Le premier exemplaire d'une clef prime : un doublon ne doit pas agir furtivement.
 */
public final class AppIni {
    public static final class Option {
        public final String key;
        public final String defaultValue;
        public final String possibleValues;
        Option(String key, String defaultValue, String possibleValues) {
            this.key=key;this.defaultValue=defaultValue;this.possibleValues=possibleValues;
        }
    }
    private static final LinkedHashMap<String,Option> SCHEMA=new LinkedHashMap<>();
    private static void option(String name,String value,String choices){
        SCHEMA.put(name.toLowerCase(Locale.ROOT),new Option(name,value,choices));
    }
    static {
        option("Model","6","6 ; 6.2 ; 5.6 ; 5.5 ; autre version exactement affichée dans le menu ChatGPT");
        option("Effort","Élevé","Instantané ; Moyen ; Élevé ; Très élevé (si proposé par l'interface)");
        option("NomApplication","GPTWEB","texte du titre interne (le nom du lanceur Android est GPTWEB)");
        option("ControleAutomatique","Oui","Oui ; Non (vérification et sélection du modèle)");
        option("BloquerEnvoiNonConforme","Oui","Oui ; Non (empêcher l'envoi si modèle/effort incorrect)");
        option("ReouvrirDerniereConversation","Non","Oui ; Non");
        option("ModeBureau","Non","Oui ; Non (agent Firefox de bureau)");
        option("TailleTexte","130","entier de 100 à 250, en pourcentage");
        option("BoutonRetour","←","Non ; texte ; chemin PNG dans Apps/GPTWEB/Ressources (Oui = aspect historique)");
        option("BoutonAccueil","Accueil","Non ; texte ; chemin PNG dans Apps/GPTWEB/Ressources (Oui = aspect historique)");
        option("BoutonDots","/Carte SD/Apps/GPTWEB/Ressources/Dots.png","Non ; texte ; chemin PNG dans Apps/GPTWEB/Ressources (Oui = Dots)");
        option("BoutonModele","6H","Non ; texte ; chemin PNG dans Apps/GPTWEB/Ressources (Oui = aspect historique)");
        option("BoutonPrompts","/Carte SD/Apps/GPTWEB/Ressources/Ppts.png","Non ; texte ; chemin PNG dans Apps/GPTWEB/Ressources (Oui = aspect historique)");
        option("BoutonRaccourci","/Carte SD/Apps/GPTWEB/Ressources/Fleche-raccourci.png","Non ; texte ; chemin PNG dans Apps/GPTWEB/Ressources (Oui = aspect historique)");
        option("BoutonParametres","⚙","Non ; texte ; chemin PNG dans Apps/GPTWEB/Ressources (Oui = aspect historique)");
        option("AfficherStatut","Oui","Oui ; Non");
        option("AfficherTitreConversation","Oui","Oui ; Non (ligne de titre au-dessus des boutons)");
        option("AfficherHorodatageMessages","Oui","Oui ; Non (messages utilisateur et assistant, fuseau du smartphone, 24h)");
        option("DossierPrompts","/Carte SD/Apps/GPTWEB/RaccBtPpt","chemin du répertoire des prompts texte (dans Apps/GPTWEB)");
        option("DossierRessources","/Carte SD/Apps/GPTWEB/Ressources","chemin du répertoire des icônes PNG (dans Apps/GPTWEB)");
        option("TexteRetour","←","texte court du bouton retour");
        option("TexteAccueil","Accueil","texte court du bouton accueil");
        option("TexteParametres","⚙","texte court du bouton paramètres");
        option("TexteBoutonModele","","texte court ; vide = dérivé de Model et Effort (ex. 6H)");
        option("IconeBoutonModele","","fichier PNG dans Ressources/ (ex. modele.png) ; vide = bouton texte");
        option("LargeurRetour","40","entier de 30 à 110 (dp)");
        option("LargeurAccueil","68","entier de 30 à 110 (dp)");
        option("LargeurDots","40","entier de 30 à 110 (dp)");
        option("LargeurModele","40","entier de 30 à 110 (dp)");
        option("LargeurPrompts","58","entier de 30 à 110 (dp)");
        option("LargeurRaccourci","42","entier de 30 à 110 (dp)");
        option("LargeurParametres","40","entier de 30 à 110 (dp)");
        option("CouleurFond","#17232B","couleur hexadécimale #RRGGBB de la fenêtre");
        option("CouleurBoutons","#2A313C","couleur hexadécimale #RRGGBB des boutons icônes");
        option("CouleurTexte","#FFFFFF","couleur hexadécimale #RRGGBB du texte");
        option("AfficherCollageImages","Oui","Oui ; Non (options de collage dans paramètres)");
        option("AfficherCaptureDiagnostic","Oui","Oui ; Non (option de capture sur appui long Ppts)");
        option("AfficherFermetureFenetre","Oui","Oui ; Non (commande dans paramètres)");
        option("LiensAfficherURL","Oui","Oui ; Non (montrer l’URL complète au lieu du libellé dans les réponses)");
        option("LiensMenuOuvrirCopier","Oui","Oui ; Non (appui : menu Ouvrir ou Copier)");
    }

    private static String section(String key){
        switch(key.toLowerCase(Locale.ROOT)){
            case "model":case "effort":case "controleautomatique":
            case "bloquerenvoinonconforme":return "MODELE ET CONTROLE";
            case "boutonretour":case "boutonaccueil":case "boutondots":case "boutonmodele":
            case "boutonprompts":case "boutonraccourci":case "boutonparametres":
                return "BOUTONS (Non / texte / image PNG)";
            case "dossierprompts":case "dossierressources":return "EMPLACEMENTS SUR CARTE SD";
            case "largeurretour":case "largeuraccueil":case "largeurdots":case "largeurmodele":
            case "largeurprompts":case "largeurraccourci":case "largeurparametres":
                return "TAILLE DES BOUTONS";
            case "couleurfond":case "couleurboutons":case "couleurtexte":
                return "COULEURS";
            case "texteretour":case "texteaccueil":case "texteparametres":
            case "texteboutonmodele":case "iconeboutonmodele":
                return "COMPATIBILITE ANCIENS LIBELLES";
            case "affichertitreconversation":case "afficherhorodatagemessages":
                return "CONVERSATIONS ET HORODATAGES";
            case "liensafficherurl":case "liensmenuouvrircopier":return "LIENS HTTP(S)";
            default:return "AFFICHAGE ET FONCTIONS";
        }
    }
    private static String divider(String section){
        return "; ===== "+section+" =====";
    }
    /**
     * Valeur de bouton : "Non", texte, ou chemin PNG. "Oui" est l'ancien
     * format et conserve le rendu historique plutôt que d'afficher "Oui".
     */
    public String buttonValue(String key){
        String value=get(key).trim();
        if(value.equalsIgnoreCase("non"))return "Non";
        if(value.isEmpty()||value.equalsIgnoreCase("oui")){
            switch(key.toLowerCase(Locale.ROOT)){
                case "boutonretour":return get("TexteRetour");
                case "boutonaccueil":return get("TexteAccueil");
                case "boutondots":return "Dots";
                case "boutonmodele":
                    String icon=get("IconeBoutonModele").trim();
                    return icon.isEmpty()?buttonLabel():icon;
                case "boutonprompts":return getDefault("BoutonPrompts");
                case "boutonraccourci":return getDefault("BoutonRaccourci");
                case "boutonparametres":return get("TexteParametres");
                default:return value;
            }
        }
        return value;
    }
    public boolean buttonHidden(String key){return "Non".equalsIgnoreCase(buttonValue(key));}
    public boolean buttonIsImage(String key){
        String v=buttonValue(key);
        return !buttonHidden(key)&&v.toLowerCase(Locale.ROOT).endsWith(".png");
    }
    private static String getDefault(String key){
        Option o=SCHEMA.get(key.toLowerCase(Locale.ROOT));
        return o==null?"":o.defaultValue;
    }

    private final String raw;
    private final LinkedHashMap<String,String> parsed;
    private AppIni(String raw,LinkedHashMap<String,String> values){this.raw=raw;this.parsed=values;}
    public static AppIni parse(String source){
        String content=source==null?"":source;
        LinkedHashMap<String,String> values=new LinkedHashMap<>();
        boolean first=true;
        String scoped="";
        for(String line:content.split("\\r?\\n",-1)){
            if(first && line.startsWith("\ufeff"))line=line.substring(1);
            first=false;
            String cleaned=line.trim();
            if(cleaned.startsWith("; =====") || cleaned.startsWith("# =====")){
                scoped=""; // Les groupes INI préexistants ne sont pas dans [Bt0..Bt4].
                continue;
            }
            if(cleaned.startsWith("[") && cleaned.endsWith("]")){
                String candidate=cleaned.substring(1,cleaned.length()-1).trim().toLowerCase(Locale.ROOT);
                scoped=candidate.matches("bt[0-4]")?candidate:"";
                continue;
            }
            if(cleaned.isEmpty() || cleaned.startsWith(";") || cleaned.startsWith("#")
               || cleaned.equals("(...)"))continue;
            int equal=line.indexOf('=');
            if(equal<=0)continue;
            String key=line.substring(0,equal).trim();
            if(!key.matches("[A-Za-z][A-Za-z0-9_]*"))continue;
            String value=line.substring(equal+1).trim();
            // Inline comment begins only after whitespace; a literal semicolon in a value is preserved.
            value=value.replaceFirst("\\s+[;#].*$","").trim();
            if(value.length()>=2 && ((value.startsWith("\"")&&value.endsWith("\"")) ||
                (value.startsWith("'")&&value.endsWith("'"))))value=value.substring(1,value.length()-1);
            values.putIfAbsent(scoped.isEmpty()?key.toLowerCase(Locale.ROOT):
                scoped+"."+key.toLowerCase(Locale.ROOT),value);
        }
        return new AppIni(content,values);
    }
    public static Map<String,Option> schema(){return Collections.unmodifiableMap(SCHEMA);}
    public String get(String key){
        if(key==null)return "";
        String norm=key.toLowerCase(Locale.ROOT);
        String result=parsed.get(norm);
        if(result!=null)return result;
        Option fallback=SCHEMA.get(norm);
        return fallback==null?"":fallback.defaultValue;
    }
    public boolean explicit(String key){return parsed.containsKey(key.toLowerCase(Locale.ROOT));}
    /** Ne recherche pas une valeur d'une section dans une autre section INI. */
    public String sectionValue(String section,String key,String fallback){
        if(section==null || key==null || !section.matches("(?i)Bt[0-4]"))
            return fallback;
        String value=parsed.get(section.toLowerCase(Locale.ROOT)+"."+key.toLowerCase(Locale.ROOT));
        return value==null?fallback:value;
    }
    public boolean sectionHas(String section,String key){
        return section!=null && key!=null && explicit(section+"."+key);
    }
    public boolean getBoolean(String key,boolean fallback){
        String v=normalize(get(key));
        if(v.equals("oui") || v.equals("true") || v.equals("1") || v.equals("on") || v.equals("yes"))return true;
        if(v.equals("non") || v.equals("false") || v.equals("0") || v.equals("off") || v.equals("no"))return false;
        return fallback;
    }
    public int getInt(String key,int fallback,int min,int max){
        int n=fallback;
        try{n=Integer.parseInt(get(key).trim());}catch(Exception ignored){}
        return Math.max(min,Math.min(max,n));
    }
    public String model(){
        String value=get("Model").trim();
        if(value.toLowerCase(Locale.ROOT).startsWith("gpt-"))value=value.substring(4);
        return value.matches("[0-9]+(\\.[0-9]+)?")?value:"6";
    }
    private static String normalize(String s){
        String normalized=Normalizer.normalize(s.trim(),Normalizer.Form.NFD)
            .replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);
        return normalized.replace('_',' ').replace('-',' ').replaceAll("\\s+"," ").trim();
    }
    public String effortCode(){
        String v=normalize(get("Effort"));
        if(v.equals("instant")||v.equals("instantane")||v.equals("instantaneous")
            ||v.equals("low")||v.equals("faible"))return "instant";
        if(v.equals("moyen")||v.equals("medium")||v.equals("standard"))return "medium";
        if(v.equals("tres eleve")||v.equals("extra high")||v.equals("extra eleve")
            ||v.equals("maximal"))return "extra-high";
        return "high";
    }
    public String buttonLabel(){
        String text=get("TexteBoutonModele").trim();
        if(!text.isEmpty())return text.substring(0,Math.min(14,text.length()));
        String effort=effortCode();
        return model()+("high".equals(effort)?"H":"extra-high".equals(effort)?"X":
            "medium".equals(effort)?"M":"I");
    }
    public String withMissingDocumentation(){
        StringBuilder added=new StringBuilder();
        LinkedHashMap<String,List<Option>> groups=new LinkedHashMap<>();
        for(Option option:SCHEMA.values()){
            if(explicit(option.key))continue;
            String group=section(option.key);
            groups.computeIfAbsent(group,k->new ArrayList<>()).add(option);
        }
        boolean missing=!groups.isEmpty();
        for(Map.Entry<String,List<Option>> group:groups.entrySet()){
            added.append("\n").append(divider(group.getKey())).append("\n");
            for(Option option:group.getValue()){
                added.append("; Valeurs : ").append(option.possibleValues).append('\n');
                added.append(option.key).append('=').append(option.defaultValue).append('\n');
            }
        }
        // L'utilisatrice a réservé (...) aux paramètres encore absents.
        java.util.regex.Matcher marker=java.util.regex.Pattern
            .compile("(?m)^\\h*\\(\\.\\.\\.\\)\\h*$").matcher(raw);
        String output;
        if(marker.find()) output=raw.substring(0,marker.start())+added+raw.substring(marker.end());
        else{
            if(!missing)output=raw;
            else{
                String separator=raw.isEmpty()||raw.endsWith("\n")?"":"\n";
                output=raw+separator+added;
            }
        }
        // Créer des sections visibles même lorsque les clés existaient déjà
        // avant migration. N'altère ni l'ordre ni les commentaires utilisateur.
        String[] lines=output.split("\\r?\\n",-1);
        StringBuilder result=new StringBuilder();
        String previous="";
        for(int lineIndex=0;lineIndex<lines.length;lineIndex++){
            String line=lines[lineIndex];
            String trim=line.trim();
            if(trim.startsWith("; ===== ") && trim.endsWith(" =====")){
                previous=trim.substring(8,trim.length()-6);
                result.append(line);
                if(lineIndex+1<lines.length)result.append('\n');
                continue;
            }
            int eq=line.indexOf('=');
            if(eq>0){
                String key=line.substring(0,eq).trim().toLowerCase(Locale.ROOT);
                if(SCHEMA.containsKey(key)){
                    String group=section(key);
                    if(!group.equals(previous)){
                        result.append("\n").append(divider(group)).append("\n");
                        previous=group;
                    }
                }
            }
            result.append(line);
            if(lineIndex+1<lines.length)result.append('\n');
        }
        return result.toString();
    }

    public static String setLine(String source,String key,String value){
        if(key==null || !key.matches("[A-Za-z][A-Za-z0-9_]*"))throw new IllegalArgumentException("Invalid key");
        if(value==null || value.contains("\n") || value.contains("\r"))throw new IllegalArgumentException("Invalid value");
        String[] lines=(source==null?"":source).split("\\r?\\n",-1);
        for(int i=0;i<lines.length;i++){
            int eq=lines[i].indexOf('=');
            if(eq<0)continue;
            if(lines[i].substring(0,eq).trim().equalsIgnoreCase(key)){
                String existingValue=lines[i].substring(eq+1);
                java.util.regex.Matcher comment=java.util.regex.Pattern
                    .compile("(\\s+[;#].*)$").matcher(existingValue);
                String suffix=comment.find()?comment.group(1):"";
                lines[i]=lines[i].substring(0,eq+1)+value+suffix;
                return String.join("\n",lines);
            }
        }
        String base=source==null?"":source;
        return base+(base.isEmpty()||base.endsWith("\n")?"":"\n")+key+"="+value+"\n";
    }
}
