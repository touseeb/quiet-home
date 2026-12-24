package app.quiet.home;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.LauncherApps.ShortcutQuery;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import android.text.TextUtils;
import java.text.Collator;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The app list. It is read once, shared by every screen and kept current, so coming back Home has nothing to load. */
final class Apps {
    /** An app, or a page or chat that an app asked to add to the home screen. */
    static final class Entry {
        final ComponentName component;
        final UserHandle user;
        final String name,shortcut,key;
        String detail="";
        /** The title as search compares it, worked out once instead of at every letter you type. */
        String plain;
        /** profile is empty for the phone's own apps, so choices made before second profiles were listed still fit. */
        Entry(ComponentName c,UserHandle u,CharSequence label,String shortcut,String profile){
            component=c;user=u;this.shortcut=shortcut;
            name=TextUtils.isEmpty(label)?c.getPackageName():label.toString();
            key=(shortcut==null?c.flattenToString():"shortcut:"+c.getPackageName()+"/"+shortcut)+profile;
        }
        String title(){return detail.isEmpty()?name:name+" · "+detail;}
    }
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static final Set<Runnable> watchers=new LinkedHashSet<>();
    private static Context context;
    private static List<Entry> all;
    private static List<Object> basis;
    private static final Runnable read=()->worker.execute(()->{
        List<Entry> fresh=load();
        main.post(()->{all=fresh;for(Runnable r:new ArrayList<>(watchers))r.run();});
    });

    static void watch(Runnable r){watchers.add(r);}
    static void unwatch(Runnable r){watchers.remove(r);}
    /** Reads the list again in the background. Updates come in bursts; one reading covers them. */
    static void reload(){if(context!=null){main.removeCallbacks(read);main.postDelayed(read,250);}}

    static List<Entry> all(Context c){
        LauncherApps phone=c.getSystemService(LauncherApps.class);
        if(context==null){
            context=c.getApplicationContext();
            context.getSystemService(LauncherApps.class).registerCallback(new LauncherApps.Callback(){
                @Override public void onPackageAdded(String p,UserHandle u){reload();}
                @Override public void onPackageRemoved(String p,UserHandle u){reload();}
                @Override public void onPackageChanged(String p,UserHandle u){reload();}
                @Override public void onPackagesAvailable(String[] p,UserHandle u,boolean replacing){reload();}
                @Override public void onPackagesUnavailable(String[] p,UserHandle u,boolean replacing){reload();}
                // Chat apps change theirs with every message; only the ones in the list matter.
                @Override public void onShortcutsChanged(String p,List<ShortcutInfo> list,UserHandle u){
                    for(ShortcutInfo s:list)if(s.isPinned()){reload();return;}
                }
            },main);
        }
        // What the list depends on besides the apps, and what Android sends no message about.
        List<Object> now=Arrays.asList(c.getResources().getConfiguration().getLocales(),phone.getProfiles(),phone.hasShortcutHostPermission());
        if(!now.equals(basis)){basis=now;all=load();}
        return all;
    }
    private static List<Entry> load(){
        LauncherApps phone=context.getSystemService(LauncherApps.class);
        PackageManager packages=context.getPackageManager();
        List<Entry> found=new ArrayList<>();
        // Work apps and second copies (Dual Messenger) live in a profile of their own.
        for(UserHandle u:phone.getProfiles()){
            boolean own=u.equals(Process.myUserHandle());
            String profile=own?"":"#"+context.getSystemService(UserManager.class).getSerialNumberForUser(u);
            // "Work" or "Clone" in the phone's language, or just 2 where Android has no word for the profile.
            String where=own?"":packages.getUserBadgedLabel("|",u).toString().replaceAll("^\\P{L}+|\\P{L}+$","");
            if(!own&&where.isEmpty())where="2";
            List<Entry> here=new ArrayList<>();Map<String,Integer> same=new HashMap<>();
            for(LauncherActivityInfo a:phone.getActivityList(null,u)){
                Entry e=new Entry(a.getComponentName(),u,a.getLabel(),null,profile);
                here.add(e);same.merge(e.name.toLowerCase(Locale.ROOT),1,Integer::sum);
            }
            for(Entry e:here){
                String p=e.component.getPackageName(),maker=same.get(e.name.toLowerCase(Locale.ROOT))==1?""
                    :p.startsWith("com.google.")?"Google":p.startsWith("com.samsung.")||p.startsWith("com.sec.")?"Samsung":p;
                e.detail=maker+(maker.isEmpty()||where.isEmpty()?"":" · ")+where;
            }
            for(ShortcutInfo s:query(new ShortcutQuery().setQueryFlags(ShortcutQuery.FLAG_MATCH_PINNED),u)){
                Entry e=new Entry(new ComponentName(s.getPackage(),""),u,s.getShortLabel(),s.getId(),profile);
                try{e.detail=phone.getApplicationInfo(s.getPackage(),0,u).loadLabel(packages).toString();}catch(PackageManager.NameNotFoundException ignored){}
                here.add(e);
            }
            found.addAll(here);
        }
        Collator order=Collator.getInstance();found.sort((a,b)->order.compare(a.title(),b.title()));
        for(Entry e:found)e.plain=Search.plain(e.title());
        return found;
    }
    /** Android answers only the phone's home app, and not for a locked profile; then there is nothing to show. */
    private static List<ShortcutInfo> query(ShortcutQuery q,UserHandle u){
        List<ShortcutInfo> list=null;
        try{list=context.getSystemService(LauncherApps.class).getShortcuts(q,u);}catch(SecurityException|IllegalStateException ignored){}
        return list==null?new ArrayList<>():new ArrayList<>(list);
    }
    /** What an app offers on a long press, such as "New message": its fixed ones first, four at most. */
    static List<ShortcutInfo> offers(Entry e){
        List<ShortcutInfo> list=query(new ShortcutQuery().setPackage(e.component.getPackageName()).setActivity(e.component)
            .setQueryFlags(ShortcutQuery.FLAG_MATCH_DYNAMIC|ShortcutQuery.FLAG_MATCH_MANIFEST),e.user);
        list.sort(Comparator.comparing((ShortcutInfo s)->!s.isDeclaredInManifest()).thenComparingInt(ShortcutInfo::getRank));
        return list.subList(0,Math.min(4,list.size()));
    }
    /** Takes an added page or chat out of the list. Android wants the ones that stay. */
    static void remove(Entry e){
        String p=e.component.getPackageName();List<String> stay=new ArrayList<>();
        for(ShortcutInfo s:query(new ShortcutQuery().setPackage(p).setQueryFlags(ShortcutQuery.FLAG_MATCH_PINNED),e.user))
            if(!s.getId().equals(e.shortcut))stay.add(s.getId());
        context.getSystemService(LauncherApps.class).pinShortcuts(p,stay,e.user);reload();
    }
}
