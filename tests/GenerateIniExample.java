package fr.sam.gptweb;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
public final class GenerateIniExample{
    public static void main(String[] args) throws Exception{
        if(args.length!=1)throw new IllegalArgumentException("output path required");
        StringBuilder text=new StringBuilder();
        text.append("; GPTWEB : exemple complet, pas une copie de la carte SD.\n");
        text.append("; Le signe ; ou # en début de ligne introduit un commentaire INI.\n");
        text.append("; Modifie les valeurs après =. Les valeurs d'origine du smartphone sont préservées à l'import.\n\n");
        text.append(AppIni.parse("").withMissingDocumentation());
        Files.createDirectories(Path.of(args[0]).getParent());
        Files.writeString(Path.of(args[0]),text.toString(),StandardCharsets.UTF_8);
        System.out.println("OPTIONS="+AppIni.schema().size());
        System.out.println("EXAMPLE="+args[0]);
    }
}
