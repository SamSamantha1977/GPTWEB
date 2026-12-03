package fr.sam.gptweb;
import java.util.Objects;

/* Tests sans Android : parsing, options, commentaires, preservation de l'original. */
public final class AppIniTest {
    private static int checked=0;
    private static void same(Object expected,Object actual,String why){
        checked++;
        if(!Objects.equals(expected,actual))
            throw new AssertionError(why+" expected="+expected+" actual="+actual);
    }
    private static void good(boolean ok,String why){
        checked++;
        if(!ok)throw new AssertionError(why);
    }
    public static void main(String[] args) {
        String source="\ufeff; Valeurs deja ecrites\r\nModel=6\r\nEffort=Élevé\r\n; personnalise\r\nNomInconnu=xyz\r\n(...)\r\n";
        AppIni cfg=AppIni.parse(source);
        same("6",cfg.get("Model"),"Model=6 lu");
        same("high",cfg.effortCode(),"accent français");
        same("GPTWEB",cfg.get("NomApplication"),"nom par defaut");
        good(!cfg.getBoolean("BloquerEnvoiNonConforme",false) || cfg.getBoolean("BloquerEnvoiNonConforme",false),"booleen parse sans crash");
        String merged=cfg.withMissingDocumentation();
        good(merged.contains("; Valeurs deja ecrites"),"commentaire ancien conserve");
        good(merged.contains("NomInconnu=xyz"),"cle inconnue conservee");
        good(!merged.contains("(...)"),"repère (...) remplacé par les options documentées");
        good(merged.contains("Model=6"),"Modele conserve");
        good(merged.contains("Effort=Élevé"),"effort conserve");
        good(merged.contains("BoutonModele="),"champ barre documente");
        good(merged.contains("; Valeurs :"),"options commentees");
        good(!AppIni.parse(merged).withMissingDocumentation().contains("(...)"),"complétion idempotente");
        good(!merged.substring(0,merged.indexOf("NomInconnu=xyz")).contains("BoutonModele="),"insertion après le marqueur");
        same("6",AppIni.parse(merged).get("Model"),"round-trip");
        same("6.2",AppIni.parse("Model=6.2 ; commentaire\n").get("Model"),"commentaire de fin de ligne");
        same("extra-high",AppIni.parse("Effort=Très élevé\n").effortCode(),"extra high");
        same("medium",AppIni.parse("Effort=Moyen\n").effortCode(),"medium");
        same("instant",AppIni.parse("Effort=Instantané\n").effortCode(),"instant");
        same("high",AppIni.parse("Effort=High\n").effortCode(),"anglais");
        same("6",AppIni.parse("Model=6\nModel=6.2\n").get("Model"),"premiere cle stable et non ecrasee");
        AppIni.setLine(merged,"TailleTexte","150");
        String modified=AppIni.setLine(merged,"TailleTexte","150");
        same("150",AppIni.parse(modified).get("TailleTexte"),"modification");
        good(modified.contains("NomInconnu=xyz"),"modification conserve les inconnues");
        good(modified.contains("Effort=Élevé"),"modification conserve le modele");
        same("Oui",AppIni.parse("ControleAutomatique=Oui").get("ControleAutomatique"),"clé lue brute");
        good(AppIni.parse("ControleAutomatique=Oui").getBoolean("ControleAutomatique",false),"Oui vrai");
        good(!AppIni.parse("ControleAutomatique=Non").getBoolean("ControleAutomatique",true),"Non faux");
        same(100,AppIni.parse("TailleTexte=1").getInt("TailleTexte",130,100,250),"borne basse");
        same(250,AppIni.parse("TailleTexte=999").getInt("TailleTexte",130,100,250),"borne haute");
        good(!AppIni.parse("BoutonModele=0").getBoolean("BoutonModele",true),"icone cachee");
        String withInline=AppIni.setLine("ControleAutomatique=Oui ; commentaire d'origine\n","ControleAutomatique","Non");
        good(withInline.contains("; commentaire d'origine"),"conserve commentaire en fin de ligne");
        good(!AppIni.parse(withInline).getBoolean("ControleAutomatique",true),"applique la nouvelle valeur");
        good(AppIni.parse("").getBoolean("LiensAfficherURL",false),
            "liens HTTP(S) visibles par défaut");
        good(AppIni.parse("").getBoolean("LiensMenuOuvrirCopier",false),
            "ouvrir copier activé par défaut");
        good(merged.contains("LiensAfficherURL=Oui"),
            "INI complété avec visibilité des liens");
        good(merged.contains("LiensMenuOuvrirCopier=Oui"),
            "INI complété avec menu ouvrir copier");
        same("Accueil",AppIni.parse("BoutonAccueil=Accueil\n").buttonValue("BoutonAccueil"),
            "bouton textuel explicite");
        same("Non",AppIni.parse("BoutonAccueil=Non").buttonValue("BoutonAccueil"),
            "bouton masqué");
        good(AppIni.parse("BoutonRaccourci=/Carte SD/Apps/GPTWEB/Ressources/Fleche-raccourci.png")
            .buttonIsImage("BoutonRaccourci"),"bouton image depuis carte SD");
        same("Accueil",AppIni.parse("BoutonAccueil=Oui").buttonValue("BoutonAccueil"),
            "format Oui historique conservé");
        good(AppIni.parse("BoutonPrompts=Oui").buttonIsImage("BoutonPrompts"),
            "prompts Oui historique utilise icone");
        good(AppIni.parse("").getBoolean("AfficherHorodatageMessages",false),
            "horodatage activé par défaut");
        good(AppIni.parse("").getBoolean("AfficherTitreConversation",false),
            "titre conversation activé par défaut");
        same("/Carte SD/Apps/GPTWEB/RaccBtPpt",AppIni.parse("").get("DossierPrompts"),
            "emplacement des prompts explicite");
        String once=AppIni.parse(source).withMissingDocumentation();
        String twice=AppIni.parse(once).withMissingDocumentation();
        if(!once.equals(twice)){
            int pos=0;while(pos<once.length() && pos<twice.length() &&
                once.charAt(pos)==twice.charAt(pos))pos++;
            System.out.println("DIFF_POS="+pos+" LEN="+once.length()+"/"+twice.length());
            System.out.println("A="+once.substring(Math.max(0,pos-60),Math.min(once.length(),pos+180)));
            System.out.println("B="+twice.substring(Math.max(0,pos-60),Math.min(twice.length(),pos+180)));
            throw new AssertionError("migration INI non idempotente");
        }

        // Bouton Dots: URL geree nativement, visibilite, chemin de PNG et largeur configurable.
        same("/Carte SD/Apps/GPTWEB/Ressources/Dots.png",
            AppIni.parse("").buttonValue("BoutonDots"),"Dots : image par defaut");
        good(AppIni.parse("").buttonIsImage("BoutonDots"),"Dots : image detectee");
        same("Dots",AppIni.parse("BoutonDots=Dots").buttonValue("BoutonDots"),
            "Dots : libelle texte");
        same("Dots",AppIni.parse("BoutonDots=Oui").buttonValue("BoutonDots"),
            "Dots : Oui conserve un libelle intelligible");
        same("Non",AppIni.parse("BoutonDots=Non").buttonValue("BoutonDots"),
            "Dots : valeur Non");
        good(AppIni.parse("BoutonDots=Non").buttonHidden("BoutonDots"),
            "Dots : masquer");
        good(!AppIni.parse("BoutonDots=Non").buttonIsImage("BoutonDots"),
            "Dots : non image si masque");
        same(30,AppIni.parse("LargeurDots=12").getInt("LargeurDots",40,30,110),
            "Dots : largeur minimum");
        same(110,AppIni.parse("LargeurDots=888").getInt("LargeurDots",40,30,110),
            "Dots : largeur maximum");
        same(40,AppIni.parse("").getInt("LargeurDots",40,30,110),
            "Dots : largeur par defaut");
        good(merged.contains("BoutonDots=/Carte SD/Apps/GPTWEB/Ressources/Dots.png"),
            "Dots : INI documente sans perte des anciennes valeurs");
        good(merged.contains("LargeurDots=40"),"Dots : largeur documentee");
        String customised=AppIni.setLine(merged,"BoutonDots","Dots");
        good(AppIni.parse(customised).get("BoutonDots").equals("Dots"),
            "Dots : modification dans INI sans perte des valeurs precedentes");

        good(once.contains("===== BOUTONS"),"section séparée pour les boutons");
        good(once.contains("===== EMPLACEMENTS"),"section séparée pour les chemins");
        good(once.contains("===== CONVERSATIONS"),"section séparée horodatages");
        System.out.println("APP_INI_PASS="+checked);
    }
}
