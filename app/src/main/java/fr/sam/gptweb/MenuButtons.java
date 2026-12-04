package fr.sam.gptweb;

import java.util.Locale;

/** Cinq cases paramétrables, dimensions d'origine conservées, Accueil et Paramètres fixes. */
final class MenuButtons {
    static final int COUNT=5;
    private static final int[] WIDTHS={40,40,40,58,42};
    private static final String[] ACTIONS={"","Dots","Modele","Prompts","Raccourci"};
    private static final String[] LABELS={"Bt0","Dots","6H","Prompts","Raccourci"};
    private static final String[] IMAGES={"",
        "/Carte SD/Apps/GPTWEB/Ressources/Dots.png","",
        "/Carte SD/Apps/GPTWEB/Ressources/Ppts.png",
        "/Carte SD/Apps/GPTWEB/Ressources/Fleche-raccourci.png"};
    private static final String[] LEGACY={"","BoutonDots","BoutonModele",
        "BoutonPrompts","BoutonRaccourci"};
    private MenuButtons(){}

    static final class Slot {
        final int index,width;
        final boolean enabled,image;
        final String text,imagePath,action;
        Slot(int index,boolean enabled,boolean image,String text,String imagePath,String action){
            this.index=index;
            this.width=WIDTHS[index];
            this.enabled=enabled;
            this.image=image;
            this.text=text;
            this.imagePath=imagePath;
            this.action=action;
        }
    }

    static Slot slot(AppIni ini,int index){
        if(index<0||index>=COUNT)throw new IllegalArgumentException("Invalid button");
        String section="Bt"+index;
        String old=LEGACY[index];
        boolean legacyEnabled=index!=0&&!ini.buttonHidden(old);
        boolean legacyImage=index!=0&&ini.buttonIsImage(old);
        String legacyText=index==2?ini.buttonLabel():
            (index==0?LABELS[0]:legacyImage?LABELS[index]:ini.buttonValue(old));
        String legacyIcon=legacyImage?ini.buttonValue(old):IMAGES[index];
        boolean enabled=parseBoolean(ini.sectionValue(section,"Actif",legacyEnabled?"Oui":"Non"),
            legacyEnabled);
        String mode=ini.sectionValue(section,"Icon",legacyImage?"Image":"Texte");
        boolean image="image".equalsIgnoreCase(mode.trim());
        String title=ini.sectionValue(section,"Texte",legacyText);
        String icon=ini.sectionValue(section,"Image",legacyIcon);
        String action=ini.sectionValue(section,"Action",ACTIONS[index]);
        return new Slot(index,enabled,image,title,icon,action.trim());
    }
    private static boolean parseBoolean(String s,boolean fallback){
        String value=s.trim().toLowerCase(Locale.ROOT);
        if("oui".equals(value)||"true".equals(value)||"1".equals(value))return true;
        if("non".equals(value)||"false".equals(value)||"0".equals(value))return false;
        return fallback;
    }
    /** Les chemins d'action Python sont exclusivement dans Ressources. */
    static boolean pythonAction(String value){
        if(value==null)return false;
        String a=value.trim().replace('\\','/');
        if(!a.endsWith(".py")||a.contains("..")||a.contains("//"))return false;
        return a.startsWith("/Carte SD/Apps/GPTWEB/Ressources/") &&
            a.substring("/Carte SD/Apps/GPTWEB/Ressources/".length()).matches("[\\p{L}\\p{N}_ ./-]+\\.py");
    }
}
