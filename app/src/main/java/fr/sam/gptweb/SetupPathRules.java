package fr.sam.gptweb;

/** Validation de la racine SAF. Ne manipule aucun fichier. */
final class SetupPathRules {
    private SetupPathRules(){}
    static int folderType(String treeId){
        if(treeId==null)return 0;
        int split=treeId.indexOf(':');
        if(split<1 || split!=treeId.lastIndexOf(':'))return 0;
        String volume=treeId.substring(0,split);
        String relative=treeId.substring(split+1);
        if(!volume.matches("[A-Za-z0-9_-]{1,48}"))return 0;
        if(relative.equalsIgnoreCase("Apps"))return 1;
        if(relative.equalsIgnoreCase("Apps/GPTWEB"))return 2;
        return 0;
    }
    static String volume(String treeId){
        return folderType(treeId)==0?"":treeId.substring(0,treeId.indexOf(':'));
    }
}
