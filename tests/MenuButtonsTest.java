package fr.sam.gptweb;
public final class MenuButtonsTest {
    private static int checked=0;
    private static void verify(boolean ok,String name){checked++;if(!ok)throw new AssertionError(name);}
    public static void main(String[] args){
        AppIni old=AppIni.parse("BoutonDots=/Carte SD/Apps/GPTWEB/Ressources/Dots.png\nBoutonModele=6H\nBoutonPrompts=/Carte SD/Apps/GPTWEB/Ressources/Ppts.png\nBoutonRaccourci=/Carte SD/Apps/GPTWEB/Ressources/Fleche-raccourci.png");
        verify(MenuButtons.slot(old,0).enabled==false,"Bt0 off");
        verify(MenuButtons.slot(old,1).enabled,"Bt1 Dots");
        verify("Dots".equals(MenuButtons.slot(old,1).action),"action dots");
        verify("Modele".equals(MenuButtons.slot(old,2).action),"action modele");
        verify("Prompts".equals(MenuButtons.slot(old,3).action),"action prompts");
        verify("Raccourci".equals(MenuButtons.slot(old,4).action),"action shortcut");
        verify(MenuButtons.slot(old,1).width==40,"width dots");
        verify(MenuButtons.slot(old,2).width==40,"width model");
        verify(MenuButtons.slot(old,3).width==58,"width prompts");
        verify(MenuButtons.slot(old,4).width==42,"width shortcut");
        AppIni buttons=AppIni.parse("[Bt0]\nActif=Oui\nIcon=Image\nImage=/Carte SD/Apps/GPTWEB/Ressources/test.png\nTexte=outil\nAction=Dots\n[Bt1]\nActif=Non\nAction=Modele\n[Bt2]\nActif=Oui\nIcon=Image\nAction=/Carte SD/Apps/GPTWEB/Ressources/MonScript.py");
        verify(MenuButtons.slot(buttons,0).enabled,"Bt0 activated");
        verify(!MenuButtons.slot(buttons,1).enabled,"Bt1 disabled");
        verify(MenuButtons.slot(buttons,2).image,"Bt2 image");
        verify("Modele".equals(MenuButtons.slot(buttons,1).action),"Bt1 swapped");
        verify(MenuButtons.pythonAction(MenuButtons.slot(buttons,2).action),"Python path");
        verify(!MenuButtons.pythonAction("/Carte SD/Apps/GPTWEB/secret.py"),"python outside");
        verify(!MenuButtons.pythonAction("/Carte SD/Apps/GPTWEB/Ressources/../../secret.py"),"path escape");
        verify(!MenuButtons.pythonAction("C:/tmp/tool.py"),"windows path");
        verify("Bt0".equals(MenuButtons.slot(AppIni.parse(""),0).text),"fallback");
        AppIni migrated=AppIni.parse("[Bt4]\nActif=Non\n; ===== MODELE ET CONTROLE =====\nModel=6.2");
        verify("6.2".equals(migrated.get("Model")),"scope reset on existing group");
        verify(!MenuButtons.slot(migrated,4).enabled,"Bt4 scoped");
        System.out.println("MenuButtons PASS="+checked);
    }
}
