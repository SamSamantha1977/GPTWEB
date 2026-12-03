package fr.sam.gptweb;
public final class SetupPathRulesTest {
  private static void assertEqual(int want,int got,String key) {
    if(want!=got)throw new AssertionError(key+": "+got+" != "+want);
  }
  public static void main(String[] args) {
    assertEqual(1,SetupPathRules.folderType("3839-3738:Apps"),"SD Apps");
    assertEqual(2,SetupPathRules.folderType("3839-3738:Apps/GPTWEB"),"SD GPTWEB");
    assertEqual(1,SetupPathRules.folderType("primary:Apps"),"Internal Apps fallback");
    assertEqual(2,SetupPathRules.folderType("abcd-1234:apps/gptweb"),"Case insensitive");
    for(String invalid:new String[]{null,"","primary:","primary:Apps/X","primary:Apps/GPTWEB/Extra",
        "primary:Apps/../GPTWEB","primary:Download","primary:Apps\\GPTWEB",
        "primary:Apps/GPTWEB:extra","?bad:Apps"}){
      assertEqual(0,SetupPathRules.folderType(invalid),"Reject "+invalid);
    }
    if(!"3839-3738".equals(SetupPathRules.volume("3839-3738:Apps")))throw new AssertionError();
    System.out.println("SetupPathRules PASS=15");
  }
}
