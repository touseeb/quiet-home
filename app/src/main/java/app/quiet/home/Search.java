package app.quiet.home;

import java.text.Normalizer;
import java.util.Locale;

/** How well an app's name fits what was typed. */
final class Search {
    /** Small letters without accents, so "emile" finds "Émile". */
    static String plain(String s){
        return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT).trim();
    }
    /** 0 when the name starts with it, 1 when a later word does, 2 when it is somewhere inside, -1 when it is not there. Both plain. */
    static int rank(String name,String typed){
        int at=name.indexOf(typed);
        for(int i=at;i>0;i=name.indexOf(typed,i+1))if(!Character.isLetterOrDigit(name.charAt(i-1)))return 1;
        return at<1?at:2;
    }
}
