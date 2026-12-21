package app.quiet.home;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class NotificationCenterActivity extends QuietActivity {
    private LinearLayout content;
    private boolean preview=false;
    @Override public void onCreate(android.os.Bundle state){super.onCreate(state);render();}
    @Override protected void onResume(){super.onResume();render();}
    private void render(){
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        content=page();scroll.addView(content);setContentView(scroll);
        TextView back=label("←  Quiet Home",16,SUB);back.setOnClickListener(v->finish());content.addView(back,-1,dp(48));
        String date=LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, d MMM",Locale.getDefault()));
        content.addView(label(date,23,TEXT),-1,dp(48));rule(content);
        LinearLayout controls=column();content.addView(controls,-1,-2);
        control(controls,"Internet","System settings",Settings.ACTION_WIRELESS_SETTINGS);
        control(controls,"Bluetooth","System settings",Settings.ACTION_BLUETOOTH_SETTINGS);
        TextView quick=label("Quick settings",18,TEXT);content.addView(quick,-1,dp(42));
        content.addView(label("Swipe down from the top for Flashlight and Do Not Disturb.",14,SUB),-1,dp(45));rule(content);
        content.addView(label("Notifications",23,TEXT),-1,dp(58));
        if(preview){
            content.addView(label("Example preview · not live notifications",14,SUB),-1,dp(38));
            sample("Calendar","Meeting at 3:00 PM","Today");
            sample("Messages · Google","New message","Content hidden");
            sample("Gmail","New email","Content hidden");
        }else{
            NotificationManager manager=getSystemService(NotificationManager.class);
            StatusBarNotification[] active=manager==null?new StatusBarNotification[0]:manager.getActiveNotifications();
            if(active.length==0)content.addView(label("No Quiet Home notifications",16,SUB),-1,dp(56));
            for(StatusBarNotification s:active){
                Notification n=s.getNotification();
                String title=n.extras.getCharSequence(Notification.EXTRA_TITLE,"Quiet Home").toString();
                String text=n.extras.getCharSequence(Notification.EXTRA_TEXT,"").toString();
                sample("Quiet Home",title,text);
            }
        }
        TextView toggle=label(preview?"Show live notifications":"Preview example layout",16,TEXT);
        toggle.setOnClickListener(v->{preview=!preview;render();});content.addView(toggle,-1,dp(50));
        TextView settings=label("Quiet Home notification settings  →",16,SUB);
        settings.setOnClickListener(v->{
            Intent i=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());launchSettings(i);
        });content.addView(settings,-1,dp(50));
        content.addView(label("Other apps’ notifications remain in Android’s notification shade.",14,SUB),-1,dp(48));
    }
    private void control(LinearLayout parent,String title,String detail,String action){
        TextView t=label(title+"  →",18,TEXT);t.setOnClickListener(v->launchSettings(new Intent(action)));
        parent.addView(t,-1,dp(40));parent.addView(label(detail,13,SUB),-1,dp(23));rule(parent);
    }
    private void sample(String app,String title,String detail){
        LinearLayout block=column();block.setPadding(0,dp(10),0,dp(10));
        block.addView(label(app,14,SUB),-1,dp(24));
        block.addView(label(title,19,TEXT),-1,-2);
        if(!detail.isEmpty())block.addView(label(detail,14,SUB),-1,-2);
        content.addView(block,-1,-2);rule(content);
    }
    private void launchSettings(Intent i){
        try{startActivity(i);}catch(RuntimeException e){android.widget.Toast.makeText(this,"Settings unavailable",0).show();}
    }
}
