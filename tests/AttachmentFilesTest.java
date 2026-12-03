package fr.sam.gptweb;
import java.io.*;
import java.nio.file.*;
import java.util.*;
public class AttachmentFilesTest {
  public static void main(String[] args) throws Exception {
    File root=Files.createTempDirectory("gptweb-attachment-test").toFile();
    byte[] data=new byte[180000];new Random(5).nextBytes(data);
    File a=AttachmentFiles.copy(new ByteArrayInputStream(data),root,"photo test.png");
    File b=AttachmentFiles.copy(new ByteArrayInputStream(data),root,"photo test.png");
    if(!a.getName().equals("photo test.png")||a.equals(b)||!Arrays.equals(data,Files.readAllBytes(a.toPath())))throw new AssertionError("nom, collision ou contenu");
    File c=AttachmentFiles.copy(new ByteArrayInputStream(new byte[0]),root,"../test.txt");
    if(!c.getCanonicalPath().startsWith(root.getCanonicalPath()+File.separator)||c.length()!=0)throw new AssertionError("chemin ou fichier vide");
    if(!AttachmentFiles.safeName("..").equals("Attachment"))throw new AssertionError("nom invalide");
    int count=root.list().length;
    try{AttachmentFiles.copy(new InputStream(){public int read() throws IOException{throw new IOException("test");}},root,"incomplete.png");throw new AssertionError("erreur masquee");}catch(IOException expected){}
    if(root.list().length!=count)throw new AssertionError("fichier partiel conserve");
    Files.walk(root.toPath()).sorted(Comparator.reverseOrder()).forEach(p->{try{Files.delete(p);}catch(IOException e){throw new UncheckedIOException(e);}});
    System.out.println("5 controles AttachmentFiles OK");
  }
}
