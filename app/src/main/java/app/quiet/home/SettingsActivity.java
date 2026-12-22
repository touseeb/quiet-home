package app.quiet.home;

import android.app.*;
import android.app.role.RoleManager;
import android.os.Build;
import android.app.usage.*;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.*;
import android.os.Bundle;
import android.os.Process;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.time.*;
import java.util.*;

public class SettingsActivity extends QuietActivity {
    private String screen="main";
    private LinearLayout content;
    private final String[] kinds={"Camera","Phone","Messages","Calendar"};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        boolean first=!prefs.getBoolean("setupSeen",false);
        if(first)prefs.edit().putBoolean("setupSeen",true).apply();
        // Android rebuilds this screen when the background changes; stay on the same page.
        String page=b!=null?b.getString("screen",""):first?"setup":getIntent().getStringExtra("screen");
        if("setup".equals(page))setup();else if("wallpaper".equals(page))wallpaper();else main();
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("screen",screen);}
    private void setup(){
        start("setup");heading("Set up",true);
        TextView intro=label("Each line opens the right page of your phone. You turn it on there, and off again whenever you like.",15,SUB);
        intro.setPadding(0,0,0,dp(12));content.addView(intro,-1,-2);rule(content);
        String name=getApplicationInfo().loadLabel(getPackageManager()).toString();
        step("Home app",homeHeld()?"On":"Off","The home button opens Quiet Home.",this::requestHome);
        step("Notifications",NoticeService.on!=null?"On":"Off","Lists your notifications in the panel, including private texts and login codes. Quiet Home has no internet access, so they stay on this phone.",()->{
            Intent all=new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            if(Build.VERSION.SDK_INT<30){page(all);return;}
            try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,new ComponentName(this,NoticeService.class).flattenToString()));}
            catch(RuntimeException e){page(all);}
        });
        step("Swipe down everywhere",PanelService.on!=null?"On":"Off","Opens Quiet Home’s panel from the top edge in every app. Choose "
            +(Look.SAMSUNG?"Installed apps":"Downloaded apps")+", then "+name+". Your phone shows a strong warning for any switch of this kind; this one cannot read your screen.",
            ()->page(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        step("Plain background",BackupStore.wallpaperChanged(this)?"On":"Off","Behind the app switcher and on the lock screen.",this::wallpaper);
        boolean dark=(getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        step("Dark mode",dark?"On":"Off","Makes other apps dark.",()->page(new Intent(Settings.ACTION_DISPLAY_SETTINGS)));
        boolean grey=Settings.Secure.getInt(getContentResolver(),"accessibility_display_daltonizer_enabled",0)==1
            &&Settings.Secure.getInt(getContentResolver(),"accessibility_display_daltonizer",-1)==0;
        step("Grey screen",grey?"On":"","Takes the colour out of every app. Look for "+(Look.SAMSUNG?"Vision enhancements, ":"")+"Color correction, then Grayscale.",
            ()->page(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        step("Screen time",usageAllowed()?"On":"Off","Optional. Shows how long you used each app today.",this::openUsageSettings);
        step("A switch is blocked?","","Android may block these for apps installed from a file. Open App info, tap the three dots, then Allow restricted settings.",
            ()->page(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.fromParts("package",getPackageName(),null))));
    }
    private void step(String title,String state,String detail,Runnable action){
        LinearLayout r=column();r.setPadding(0,dp(14),0,dp(14));
        LinearLayout top=look.line();top.addView(label(title,20,TEXT),new LinearLayout.LayoutParams(0,-2,1));
        top.addView(label(state,16,state.equals("On")?TEXT:SUB));r.addView(top,-1,-2);
        TextView d=label(detail,14,SUB);d.setPadding(0,dp(2),0,0);r.addView(d,-1,-2);
        r.setOnClickListener(v->action.run());content.addView(r,-1,-2);rule(content);
    }
    private void page(Intent i){
        try{startActivity(i);}catch(RuntimeException e){Toast.makeText(this,"This page is not available on your phone",Toast.LENGTH_SHORT).show();}
    }
    private boolean homeHeld(){
        android.content.pm.ResolveInfo r=getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
        return r!=null&&r.activityInfo.packageName.equals(getPackageName());
    }
    private void requestHome(){
        BackupStore.rememberHome(this);
        try{
            RoleManager roles=Build.VERSION.SDK_INT>=29?getSystemService(RoleManager.class):null;
            // Android only asks once while another app holds the role; afterwards its own list is the place to change it.
            if(roles!=null&&roles.isRoleAvailable(RoleManager.ROLE_HOME)&&!roles.isRoleHeld(RoleManager.ROLE_HOME))
                startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME),42);
            else startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        }catch(RuntimeException e){Toast.makeText(this,"Home selection is unavailable",Toast.LENGTH_SHORT).show();}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==81&&result==RESULT_OK&&data!=null&&data.getData()!=null){
            boolean saved=WallpaperBackup.save(this,data.getData());
            if(saved)applyBackground();else Toast.makeText(this,"That picture could not be saved. Nothing was changed.",Toast.LENGTH_LONG).show();
        }
    }
    private void openUsageSettings(){
        try{startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));}
        catch(Exception e){Toast.makeText(this,"Usage settings unavailable",Toast.LENGTH_SHORT).show();}
    }
    @Override protected void onResume(){super.onResume();if(screen.equals("usage"))usage();if(screen.equals("setup"))setup();}
    private void start(String name){
        screen=name;ScrollView sc=new ScrollView(this);sc.setFillViewport(true);
        content=page();sc.addView(content);setContentView(sc);
    }
    private void heading(String title,boolean back){
        if(back){TextView b=label("←  Quiet Home",16,SUB);b.setOnClickListener(v->main());content.addView(b,-1,dp(48));}
        TextView h=label(title,32,TEXT);h.setTypeface(Typeface.create(prefs.getBoolean("mediumWeight",false)?"sans-serif-medium":"sans-serif-light",0));
        content.addView(h,-1,dp(62));
    }
    private void item(String title,String detail,Runnable action){
        LinearLayout r=column();r.setGravity(Gravity.CENTER_VERTICAL);r.setPadding(0,dp(8),0,dp(8));
        r.addView(label(title,20,TEXT),-1,dp(30));
        if(!detail.isEmpty())r.addView(label(detail,14,SUB),-1,dp(25));
        r.setOnClickListener(v->action.run());content.addView(r,-1,dp(72));rule(content);
    }
    private void main(){
        start("main");heading("Quiet Home",false);
        content.addView(label("Screen time · Today",15,SUB),-1,dp(32));
        String summary="Not enabled";
        if(usageAllowed()){
            long total=0;for(long value:usageTimes().values())total+=value;
            summary=duration(total);
        }
        TextView total=label(summary,30,TEXT);
        total.setOnClickListener(v->usage());content.addView(total,-1,dp(48));
        TextView details=label("View app usage  →",16,SUB);
        details.setOnClickListener(v->usage());content.addView(details,-1,dp(42));rule(content);
        item("Set up","Home app, panel, background, dark and grey",()->setup());
        item("Appearance","Colors, typography, spacing and motion",()->startActivity(new Intent(this,AppearanceActivity.class)));
        item("Backup & restore","Restore settings or choose your previous home app",()->startActivity(new Intent(this,RecoveryActivity.class)));
        item("Important apps","Choose apps that open immediately",()->importantDialog());
        item("App opening","Choose which apps ask before opening",()->pauseSettings());
        item("Overview","Show or hide year dots and shortcuts",()->overviewSettings());
        item("Shortcuts","Choose the four overview apps",()->shortcuts());
        item("Countdown","Choose or remove a date",()->date());
        item("Plain background","App switcher and lock screen",()->wallpaper());
        content.addView(label("Changes require confirmation.",14,SUB),-1,dp(48));
    }
    private void confirm(String title,Runnable r){
        new AlertDialog.Builder(this).setTitle(title).setMessage("Save this change?")
            .setNegativeButton("Cancel",null).setPositiveButton("Confirm",(d,w)->r.run()).show();
    }
    private void pauseSettings(){
        boolean selected=prefs.getBoolean("selectedPausesOnly",false);
        new AlertDialog.Builder(this).setTitle("Ask before opening")
            .setSingleChoiceItems(new String[]{"All but important","Only selected"},selected?1:0,(d,w)->{
                d.dismiss();
                if(w==1)selectPauseApps();
                else confirm("Update app opening",()->prefs.edit().putBoolean("selectedPausesOnly",false).apply());
            }).setNeutralButton("Select apps",(d,w)->selectPauseApps())
            .setNegativeButton("Cancel",null).show();
    }
    private void selectPauseApps(){
        Set<String> selected=new HashSet<>(prefs.getStringSet("pauseApps",Collections.emptySet()));
        String[] names=new String[entries.size()];boolean[] checked=new boolean[entries.size()];
        for(int i=0;i<entries.size();i++){names[i]=entries.get(i).title();checked[i]=selected.contains(entries.get(i).key());}
        new AlertDialog.Builder(this).setTitle("Apps to pause")
            .setMultiChoiceItems(names,checked,(d,w,c)->checked[w]=c)
            .setNegativeButton("Cancel",null).setPositiveButton("Review",(d,w)->{
                Set<String> result=new HashSet<>();
                for(int i=0;i<entries.size();i++)if(checked[i])result.add(entries.get(i).key());
                confirm("Update selected apps",()->prefs.edit().putStringSet("pauseApps",result)
                    .putBoolean("selectedPausesOnly",true).apply());
            }).show();
    }
    private void overviewSettings(){
        boolean[] values={prefs.getBoolean("showDots",true),prefs.getBoolean("showShortcuts",true)};
        new AlertDialog.Builder(this).setTitle("Overview")
            .setMultiChoiceItems(new String[]{"Year dots","Four shortcuts"},values,(d,w,c)->values[w]=c)
            .setNegativeButton("Cancel",null).setPositiveButton("Review",(d,w)->
                confirm("Update overview",()->prefs.edit().putBoolean("showDots",values[0])
                    .putBoolean("showShortcuts",values[1]).apply())).show();
    }
    private void importantDialog(){
        Set<String> selected=new HashSet<>(important());
        String[] names=new String[entries.size()];boolean[] checked=new boolean[entries.size()];
        for(int i=0;i<entries.size();i++){names[i]=entries.get(i).title();checked[i]=selected.contains(entries.get(i).key());}
        new AlertDialog.Builder(this).setTitle("Important apps")
            .setMultiChoiceItems(names,checked,(d,w,c)->checked[w]=c)
            .setNegativeButton("Cancel",null).setPositiveButton("Review",(d,w)->{
                Set<String> result=new HashSet<>();for(int i=0;i<entries.size();i++)if(checked[i])result.add(entries.get(i).key());
                confirm("Update important apps",()->prefs.edit().putStringSet("important",result).apply());
            }).show();
    }
    private void shortcuts(){
        start("shortcuts");heading("Shortcuts",true);
        for(int i=0;i<4;i++){final int index=i;Entry current=find(prefs.getString("shortcut"+i,""));
            item(kinds[i],current==null?"Choose app":current.title(),()->pickShortcut(index));}
    }
    private void pickShortcut(int index){
        String[] names=new String[entries.size()];for(int i=0;i<entries.size();i++)names[i]=entries.get(i).title();
        new AlertDialog.Builder(this).setTitle("Choose "+kinds[index]).setItems(names,(d,w)->{
            Entry e=entries.get(w);confirm("Set "+e.title(),()->{prefs.edit().putString("shortcut"+index,e.key()).apply();shortcuts();});
        }).setNegativeButton("Cancel",null).show();
    }
    private void date(){
        LocalDate now=LocalDate.now(),initial=now.plusDays(30);
        try{LocalDate saved=LocalDate.parse(prefs.getString("date",""));if(!saved.isBefore(now))initial=saved;}catch(Exception ignored){}
        DatePickerDialog p=new DatePickerDialog(this,(v,y,m,d)->{
            String value=LocalDate.of(y,m+1,d).toString();
            confirm("Set date to "+value,()->prefs.edit().putString("date",value).apply());
        },initial.getYear(),initial.getMonthValue()-1,initial.getDayOfMonth());
        p.getDatePicker().setMinDate(System.currentTimeMillis());
        if(prefs.contains("date"))p.setButton(AlertDialog.BUTTON_NEUTRAL,"Remove",(d,w)->
            confirm("Remove countdown",()->prefs.edit().remove("date").apply()));
        p.show();
    }
    private boolean usageAllowed(){
        AppOpsManager a=(AppOpsManager)getSystemService(APP_OPS_SERVICE);
        return a.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,Process.myUid(),getPackageName())==AppOpsManager.MODE_ALLOWED;
    }
    private String duration(long ms){
        long mins=ms/60000,h=mins/60,m=mins%60;
        return h>0?h+" h "+m+" min":m+" min";
    }
    private void usage(){
        start("usage");heading("Screen time",true);
        if(!usageAllowed()){
            item("Allow usage access","Android permission is needed for app usage summaries",()->openUsageSettings());return;
        }
        Map<String,Long> times=usageTimes();
        long total=0;for(long t:times.values())total+=t;
        content.addView(label("Today",16,SUB),-1,dp(32));
        content.addView(label(duration(total),30,TEXT),-1,dp(54));rule(content);
        content.addView(label("Apps used · estimated",15,SUB),-1,dp(48));
        List<Map.Entry<String,Long>> sorted=new ArrayList<>(times.entrySet());
        sorted.sort((a,b)->Long.compare(b.getValue(),a.getValue()));
        for(Map.Entry<String,Long> e:sorted){
            if(e.getValue()<1000)continue;
            String name=e.getKey();try{name=getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(name,0)).toString();}catch(Exception ignored){}
            item(name,duration(e.getValue()),()->{});
        }
    }
    private Map<String,Long> usageTimes(){
        long end=System.currentTimeMillis(),begin=LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        Map<String,Long> times=new HashMap<>();
        UsageStatsManager manager=(UsageStatsManager)getSystemService(USAGE_STATS_SERVICE);
        if(manager==null)return times;
        UsageEvents events=manager.queryEvents(begin,end);
        if(events==null)return times;
        UsageEvents.Event event=new UsageEvents.Event();
        String active=null;long since=begin;
        while(events.hasNextEvent()){
            events.getNextEvent(event);int type=event.getEventType();String pkg=event.getPackageName();long at=event.getTimeStamp();
            if(type==UsageEvents.Event.MOVE_TO_FOREGROUND){
                if(active!=null)times.merge(active,Math.max(0,at-since),Long::sum);
                active=pkg;since=at;
            }else if((type==UsageEvents.Event.MOVE_TO_BACKGROUND && Objects.equals(active,pkg))
                    || type==UsageEvents.Event.SCREEN_NON_INTERACTIVE || type==UsageEvents.Event.KEYGUARD_SHOWN){
                if(active!=null)times.merge(active,Math.max(0,at-since),Long::sum);active=null;
            }
        }
        if(active!=null)times.merge(active,Math.max(0,end-since),Long::sum);
        times.remove(getPackageName());
        return times;
    }
    private void wallpaper(){
        start("wallpaper");heading("Plain background",true);
        boolean on=BackupStore.wallpaperChanged(this);
        ImageView image=new ImageView(this);image.setAdjustViewBounds(true);image.setImageBitmap(PlainWallpaper.picture(this,true));
        image.setContentDescription("Preview of the lock screen: plain background with the year as dots");image.setBackgroundColor(DOT);image.setPadding(dp(1),dp(1),dp(1),dp(1));
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-2,dp(300));size.gravity=Gravity.CENTER_HORIZONTAL;content.addView(image,size);
        TextView info=label("The lock screen gets the year as dots and lights one more each day. The app switcher gets the plain colour.",15,SUB);
        info.setPadding(0,dp(16),0,dp(16));content.addView(info,-1,-2);rule(content);
        if(on)item("Put my old background back",WallpaperBackup.exists(this)?"The picture you saved, on both screens":"The phone’s standard picture",()->
            background(PlainWallpaper::restore,"Your background is back","Your background could not be restored"));
        else item("Use the plain background","Saves your current picture first",this::askBackground);
    }
    private void askBackground(){
        if(WallpaperBackup.exists(this)){applyBackground();return;}
        new AlertDialog.Builder(this).setTitle("Save your current picture first")
            .setMessage("Choose it from your gallery, so Quiet Home can put it back later. Apps cannot read it themselves.\n\nNot in your gallery? Skip, and pick it again later in the phone’s wallpaper settings.")
            .setNegativeButton("Cancel",null).setNeutralButton("Skip",(d,w)->applyBackground())
            .setPositiveButton("Choose picture",(d,w)->{
                try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),81);}
                catch(RuntimeException e){Toast.makeText(this,"Image picker unavailable",Toast.LENGTH_SHORT).show();}
            }).show();
    }
    private void applyBackground(){background(PlainWallpaper::apply,"Plain background is on","The background could not be changed");}
    private void background(java.util.function.Predicate<android.content.Context> change,String done,String failed){
        android.content.Context app=getApplicationContext();
        new Thread(()->{boolean ok=change.test(app);runOnUiThread(()->{
            Toast.makeText(app,ok?done:failed,Toast.LENGTH_LONG).show();if(!isDestroyed()&&screen.equals("wallpaper"))wallpaper();
        });}).start();
    }
    @Override public void onBackPressed(){if(ownPull.shut())return;if(!screen.equals("main"))main();else super.onBackPressed();}
}
