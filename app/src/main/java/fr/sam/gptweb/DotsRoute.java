package fr.sam.gptweb;

import java.net.URI;
import java.util.Locale;

/** Règle de portée du mode bureau Dots, indépendante de toute préférence Android. */
final class DotsRoute {
    private DotsRoute(){}
    static boolean contains(String target){
        if(target==null || target.length()>8192)return false;
        try{
            URI uri=URI.create(target);
            if(!"https".equalsIgnoreCase(uri.getScheme()))return false;
            if(!"chatgpt.com".equalsIgnoreCase(uri.getHost()))return false;
            String path=uri.getRawPath();
            return path!=null && (path.equals("/dots") || path.startsWith("/dots/"));
        }catch(IllegalArgumentException ex){return false;}
    }
    static int zoomPercent(){return 300;}
}
