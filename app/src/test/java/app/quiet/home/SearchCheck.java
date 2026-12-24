package app.quiet.home;

/** Run from app/src: javac -d /tmp/check main/java/app/quiet/home/Search.java test/java/app/quiet/home/SearchCheck.java && java -ea -cp /tmp/check app.quiet.home.SearchCheck */
final class SearchCheck {
    private static int rank(String name,String typed){return Search.rank(Search.plain(name),Search.plain(typed));}
    public static void main(String[] a){
        assert rank("Calendar","ca")==0;
        assert rank("Google Calendar","cal")==1;
        assert rank("Scan","ca")==2;
        assert rank("Scan Camera","ca")==1:"a later word counts even after a match inside a word";
        assert rank("eBay","ba")==2:"one letter in is inside, not a new word";
        assert rank("Camera","x")==-1;
        assert rank("Émile Zola","emile")==0&&rank("Uber · Clone","CLONE")==1;
        System.out.println("search ok");
    }
}
