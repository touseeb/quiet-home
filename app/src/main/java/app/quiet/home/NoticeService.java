package app.quiet.home;

import android.app.ActivityOptions;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.*;

/** Gives the panel the current notifications. It keeps no copy, and Quiet Home has no internet permission to send any. */
public class NoticeService extends NotificationListenerService {
    /** Null while the switch is off in Android's notification access settings. */
    static NoticeService on;
    private static final Set<Runnable> watchers=new LinkedHashSet<>();
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static final Runnable tell=()->{for(Runnable r:new ArrayList<>(watchers))r.run();};
    private final Set<String> ringing=new HashSet<>();

    static void watch(Runnable r){watchers.add(r);}
    static void unwatch(Runnable r){watchers.remove(r);}
    // Notifications often arrive in bursts; one redraw covers them.
    private static void changed(){main.removeCallbacks(tell);main.postDelayed(tell,150);}

    @Override public void onListenerConnected(){on=this;changed();}
    @Override public void onListenerDisconnected(){on=null;changed();}
    @Override public void onDestroy(){on=null;changed();super.onDestroy();}
    @Override public void onNotificationPosted(StatusBarNotification n){
        // A new call or alarm brings its own screen or pop-up, which the panel would cover.
        if(n.getNotification().fullScreenIntent!=null&&ringing.add(n.getKey())&&PanelService.on!=null)PanelService.on.pull.shut();
        changed();
    }
    @Override public void onNotificationRemoved(StatusBarNotification n){ringing.remove(n.getKey());changed();}
    @Override public void onInterruptionFilterChanged(int filter){changed();}

    /** What is worth showing, newest first. */
    static List<StatusBarNotification> list(){
        List<StatusBarNotification> all=new ArrayList<>();
        StatusBarNotification[] active=null;
        // Android refuses while the access is being switched off.
        try{if(on!=null)active=on.getActiveNotifications();}catch(RuntimeException ignored){}
        if(active==null)return all;
        Set<String> groups=new HashSet<>();
        for(StatusBarNotification n:active)if(!summary(n))groups.add(n.getGroupKey());
        for(StatusBarNotification n:active){
            // A group's summary only repeats the messages listed under it.
            if(summary(n)&&groups.contains(n.getGroupKey()))continue;
            if(!title(n).isEmpty()||!text(n).isEmpty())all.add(n);
        }
        all.sort((a,b)->Long.compare(b.getPostTime(),a.getPostTime()));
        return all;
    }
    private static boolean summary(StatusBarNotification n){return (n.getNotification().flags&Notification.FLAG_GROUP_SUMMARY)!=0;}
    static String title(StatusBarNotification n){return extra(n,Notification.EXTRA_TITLE);}
    static String text(StatusBarNotification n){return extra(n,Notification.EXTRA_TEXT);}
    private static String extra(StatusBarNotification n,String key){
        CharSequence s=n.getNotification().extras.getCharSequence(key);return s==null?"":s.toString().trim();
    }
    /** From an important app, or a call or alarm from any app. */
    static boolean important(SharedPreferences prefs,StatusBarNotification n){
        String c=n.getNotification().category;
        return Notification.CATEGORY_CALL.equals(c)||Notification.CATEGORY_ALARM.equals(c)||"missed_call".equals(c)
            ||has(prefs.getStringSet("important",Collections.emptySet()),n.getPackageName());
    }
    static boolean has(Set<String> apps,String pkg){
        for(String app:apps){ComponentName c=ComponentName.unflattenFromString(app);if(c!=null&&c.getPackageName().equals(pkg))return true;}
        return false;
    }
    /** Does what a tap on the notification would do; false when it is gone or leads nowhere. */
    static boolean open(Context c,String key){
        for(StatusBarNotification n:list())if(n.getKey().equals(key)){
            PendingIntent p=n.getNotification().contentIntent;
            if(p==null)return false;
            Bundle options=Build.VERSION.SDK_INT<34?null:ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle();
            try{p.send(c,0,null,null,null,null,options);}catch(PendingIntent.CanceledException e){return false;}
            if((n.getNotification().flags&Notification.FLAG_AUTO_CANCEL)!=0)on.cancelNotification(key);
            return true;
        }
        return false;
    }
}
