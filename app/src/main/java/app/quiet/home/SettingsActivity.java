package app.quiet.home;

import android.app.*;
import android.app.role.RoleManager;
import android.os.Build;
import android.app.usage.*;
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
        super.onCreate(b);main();
        if(!prefs.getBoolean("setupSeen",false))
            getWindow().getDecorView().post(()->{if(!isFinishing())offerSetup();});
    }
    private void offerSetup(){
        new AlertDialog.Builder(this).setTitle("Set up Quiet Home")
            .setMessage("Choose Quiet Home as your home app. Screen-time summaries also need Android usage access, which you can choose next.")
            .setNegativeButton("Later",(d,w)->prefs.edit().putBoolean("setupSeen",true).apply())
            .setPositiveButton("Set up",(d,w)->{
                prefs.edit().putBoolean("setupSeen",true).apply();
                requestHome(true);
            }).show();
    }
    private void requestHome(boolean continueSetup){
        BackupStore.rememberHome(this);
        try{
            if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q){
                RoleManager roles=getSystemService(RoleManager.class);
                if(roles!=null&&roles.isRoleAvailable(RoleManager.ROLE_HOME)){
                    if(roles.isRoleHeld(RoleManager.ROLE_HOME)){
                        if(continueSetup)offerUsage();return;
                    }
                    startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME),
                        continueSetup?41:42);return;
                }
            }
            startActivityForResult(new Intent(Settings.ACTION_HOME_SETTINGS),continueSetup?41:42);
        }catch(RuntimeException e){
            Toast.makeText(this,"Home selection is unavailable",Toast.LENGTH_SHORT).show();
            if(continueSetup)offerUsage();
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==41)offerUsage();
        if(request==81&&result==RESULT_OK&&data!=null&&data.getData()!=null){
            boolean saved=WallpaperBackup.save(this,data.getData());
            Toast.makeText(this,saved?"Original image saved":"Image could not be saved",Toast.LENGTH_LONG).show();
            if(screen.equals("wallpaper"))wallpaper();
        }
    }
    private void offerUsage(){
        if(usageAllowed())return;
        new AlertDialog.Builder(this).setTitle("Screen-time access")
            .setMessage("Allow usage access in Android settings to show your app usage. This is optional.")
            .setNegativeButton("Later",null)
            .setPositiveButton("Open settings",(d,w)->openUsageSettings()).show();
    }
    private void openUsageSettings(){
        try{startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));}
        catch(Exception e){Toast.makeText(this,"Usage settings unavailable",Toast.LENGTH_SHORT).show();}
    }
    @Override protected void onResume(){super.onResume();if(screen.equals("usage"))usage();}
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
        item("Appearance","Colors, typography, spacing and motion",()->startActivity(new Intent(this,AppearanceActivity.class)));
        item("Backup & restore","Restore settings or choose your previous home app",()->startActivity(new Intent(this,RecoveryActivity.class)));
        item("Notifications","Open Quiet Home’s notification center",()->startActivity(new Intent(this,NotificationCenterActivity.class)));
        item("Setup and access","Review home and screen-time access",()->offerSetup());
        item("Default home app","Choose the Android home app",()->requestHome(false));
        item("Important apps","Choose apps that open immediately",()->importantDialog());
        item("App opening","Choose which apps ask before opening",()->pauseSettings());
        item("Overview","Show or hide year dots and shortcuts",()->overviewSettings());
        item("Shortcuts","Choose the four overview apps",()->shortcuts());
        item("Countdown","Choose or remove a date",()->date());
        item("Year wallpaper","Preview and apply to lock screen",()->wallpaper());
        content.addView(label("Changes require confirmation.",14,SUB),-1,dp(48));
    }
    private void confirm(String title,Runnable r){
        new AlertDialog.Builder(this).setTitle(title).setMessage("Save this change?")
            .setNegativeButton("Cancel",null).setPositiveButton("Confirm",(d,w)->r.run()).show();
    }
    private void pauseSettings(){
        boolean selected=prefs.getBoolean("selectedPausesOnly",false);
        new AlertDialog.Builder(this).setTitle("App opening")
            .setSingleChoiceItems(new String[]{"All non-important apps","Selected distracting apps only"},selected?1:0,(d,w)->{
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
    private Bitmap wallpaperBitmap(){
        int w=getResources().getDisplayMetrics().widthPixels,h=getResources().getDisplayMetrics().heightPixels;
        Bitmap b=Bitmap.createBitmap(Math.max(360,w),Math.max(720,h),Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);c.drawColor(BG);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        int n=LocalDate.now().lengthOfYear(),day=LocalDate.now().getDayOfYear(),cols=25,rows=(n+cols-1)/cols;
        float step=Math.min(b.getWidth()*.78f/cols,b.getHeight()*.28f/rows);
        float x=(b.getWidth()-(cols-1)*step)/2,y=b.getHeight()*.48f;
        for(int i=0;i<n;i++){p.setColor(i<day?TEXT:0xff505452);c.drawCircle(x+i%cols*step,y+i/cols*step,step*.17f,p);}
        return b;
    }
    private void wallpaper(){
        screen="wallpaper";LinearLayout root=page();setContentView(root);
        TextView h=label("Year wallpaper",24,TEXT);root.addView(h,-1,dp(48));
        ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Bitmap b=wallpaperBitmap();image.setImageBitmap(b);
        root.addView(image,new LinearLayout.LayoutParams(-1,0,1));
        TextView info=label(WallpaperBackup.exists(this)?"Original image saved":"Choose your original lock image before applying.",14,SUB);
        root.addView(info,-1,dp(36));
        Button backup=new Button(this);backup.setText("Save original image");
        backup.setEnabled(!BackupStore.wallpaperChanged(this));root.addView(backup,-1,dp(46));
        backup.setOnClickListener(v->{
            new AlertDialog.Builder(this).setTitle("Save original lock image")
                .setMessage("Select the image currently used for your lock screen. Android does not provide reliable access to the existing wallpaper. Live wallpapers and system layouts cannot be backed up this way.")
                .setNegativeButton("Cancel",null).setPositiveButton("Choose image",(d,w)->{
                    try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),81);}
                    catch(RuntimeException e){Toast.makeText(this,"Image picker unavailable",Toast.LENGTH_SHORT).show();}
                }).show();
        });
        Button apply=new Button(this);apply.setText("Apply to lock screen");
        apply.setEnabled(WallpaperBackup.exists(this)&&!BackupStore.wallpaperChanged(this));root.addView(apply,-1,dp(48));
        apply.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Apply lock wallpaper?")
            .setMessage("This replaces the lock image. The image you selected is the restore copy.")
            .setNegativeButton("Cancel",null).setPositiveButton("Apply",(d,w)->{
                try{WallpaperManager.getInstance(this).setBitmap(b,null,true,WallpaperManager.FLAG_LOCK);
                    BackupStore.wallpaperChanged(this,true);
                    Toast.makeText(this,"Wallpaper applied",Toast.LENGTH_SHORT).show();}
                catch(Exception e){Toast.makeText(this,"Wallpaper could not be applied",Toast.LENGTH_LONG).show();}
                main();
            }).show());
        if(BackupStore.wallpaperChanged(this)){
            Button restore=new Button(this);restore.setText("Restore saved image");root.addView(restore,-1,dp(46));
            restore.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Restore lock image?")
                .setNegativeButton("Cancel",null).setPositiveButton("Restore",(d,w)->{
                    Toast.makeText(this,WallpaperBackup.restore(this)?"Image restored":"Restore failed",Toast.LENGTH_LONG).show();
                    wallpaper();
                }).show());
        }
        Button cancel=new Button(this);cancel.setText("Cancel");root.addView(cancel,-1,dp(44));cancel.setOnClickListener(v->main());
    }
    @Override public void onBackPressed(){if(!screen.equals("main"))main();else super.onBackPressed();}
}
