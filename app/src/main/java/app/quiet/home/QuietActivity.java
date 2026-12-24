package app.quiet.home;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.LauncherApps;
import android.content.pm.ResolveInfo;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.provider.MediaStore;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import app.quiet.home.Apps.Entry;
import java.util.*;

public abstract class QuietActivity extends Activity {
    Look look;
    int BG,TEXT,SUB,LINE,DOT;
    private long appearanceRevision;
    private TopLine topLine;
    Pull ownPull;
    private boolean mayPull,pulling;
    SharedPreferences prefs;
    /** Set once an app has opened: Home then starts fresh, while "Go back" from the pause keeps your place. */
    static boolean launched;
    /** The last dialog, so pressing Home can close it. */
    AlertDialog dialog;
    @Override public void onCreate(Bundle b){
        prefs=getSharedPreferences("quiet",MODE_PRIVATE);
        if(prefs.getBoolean("lightTheme",false))setTheme(R.style.QuietLight);
        super.onCreate(b);
        BackupStore.ensure(this,prefs);
        appearanceRevision=prefs.getLong("appearanceRevision",0);
        look=new Look(this);BG=look.BG;TEXT=look.TEXT;SUB=look.SUB;LINE=look.LINE;DOT=look.DOT;
        ownPull=new Pull(this,new Pull.Host(){
            // Without the swipe-down switch the panel still works here, inside this screen.
            @Override public void attach(Panel p){((ViewGroup)getWindow().getDecorView()).addView(p,-1,-1);}
            @Override public void detach(Panel p){((ViewGroup)getWindow().getDecorView()).removeView(p);}
        });
        getWindow().setStatusBarColor(BG);
        if(prefs.getBoolean("lightTheme",false)){
            getWindow().getDecorView().setSystemUiVisibility(
                android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR |
                android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        getWindow().setNavigationBarColor(BG);
        if(!prefs.getBoolean("initialized",false)){
            Set<String> important=new HashSet<>();if(controls()!=null)important.add(controls().key);
            for(int i=0;i<4;i++){Entry e=shortcut(i);if(e!=null)important.add(e.key);}
            prefs.edit().putStringSet("important",important).putBoolean("initialized",true).apply();
        }
    }
    /** Every screen starts with Quiet Home's own status line; the phone's status bar stays hidden behind it. */
    @Override public void setContentView(View v){
        // shortcut: Android 8 to 10 keep their own status bar, the calls to replace it start with 11.
        if(Build.VERSION.SDK_INT<30){super.setContentView(v);return;}
        LinearLayout all=new LinearLayout(this);all.setOrientation(LinearLayout.VERTICAL);all.setBackgroundColor(BG);
        topLine=new TopLine(look,true);topLine.setTooltipText("Opens notifications");topLine.setOnClickListener(x->pull().open());
        all.addView(topLine,-1,-2);all.addView(v,new LinearLayout.LayoutParams(-1,0,1));
        // Left to itself Android starts the page below the camera, with an empty band beside it.
        getWindow().setDecorFitsSystemWindows(false);getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        all.setOnApplyWindowInsetsListener((w,i)->{
            Insets top=i.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()|WindowInsets.Type.displayCutout()),
                rest=i.getInsets(WindowInsets.Type.navigationBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            topLine.fit(top.top,i.getDisplayCutout());w.setPadding(rest.left,0,rest.right,rest.bottom);return WindowInsets.CONSUMED;
        });
        super.setContentView(all);
        WindowManager.LayoutParams window=getWindow().getAttributes();
        window.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;getWindow().setAttributes(window);
        WindowInsetsController bars=getWindow().getInsetsController();
        bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);bars.hide(WindowInsets.Type.statusBars());
    }
    Pull pull(){return PanelService.on!=null?PanelService.on.pull:ownPull;}
    /** Whether a drag down that starts here pulls the panel: from the status line on every screen. */
    boolean pullsFrom(MotionEvent e){return topLine!=null&&e.getY()<topLine.getHeight();}
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){pulling=false;mayPull=!ownPull.isOpen()&&pullsFrom(e);}
        if(mayPull&&pull().touch(e)){
            if(!pulling){
                pulling=true;cancelTouch(e);
                if(pull()==ownPull){topLine.giveWay();ownPull.panel.topLine.giveWay();}
            }
            return true;
        }
        return super.dispatchTouchEvent(e);
    }
    /** After a long press, the finger that is still down must not also drag a page. */
    void held(){mayPull=false;}
    /** Takes a drag away from whatever was touched, so it is not also a tap. */
    void cancelTouch(MotionEvent e){
        MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
    }
    @Override public void onBackPressed(){if(!ownPull.shut())super.onBackPressed();}
    @Override protected void onStop(){ownPull.close();super.onStop();}
    /** Whatever covers part of this page, such as a question from Android, brings the phone's status bar with it: never show both. */
    @Override protected void onPause(){super.onPause();if(topLine!=null)topLine.setVisibility(View.INVISIBLE);}
    @Override protected void onResume(){
        super.onResume();if(topLine!=null)topLine.setVisibility(View.VISIBLE);
        if(prefs.getLong("appearanceRevision",0)!=appearanceRevision){recreate();}
    }
    int dp(float n){return look.dp(n);}
    int rowHeight(){return prefs.getInt("rowHeight",52);}
    int iconSize(){return prefs.getInt("iconSize",26);}
    boolean reduceMotion(){return look.still();}
    // One short movement everywhere, also into other apps.
    @Override public void startActivity(Intent intent){super.startActivity(intent,motion());}
    private Bundle motion(){
        return (reduceMotion()?ActivityOptions.makeCustomAnimation(this,0,0)
            :ActivityOptions.makeCustomAnimation(this,R.anim.quiet_in,R.anim.quiet_stay)).toBundle();
    }
    @Override public void finish(){
        super.finish();if(look==null)return;
        if(reduceMotion())overridePendingTransition(0,0);else overridePendingTransition(R.anim.quiet_stay,R.anim.quiet_out);
    }
    TextView label(String s,float size,int color){return look.label(s,size,color);}
    TextView title(String s,float size){return look.title(s,size);}
    LinearLayout column(){return look.column();}
    void rule(LinearLayout l){look.rule(l);}
    List<Entry> apps(){return Apps.all(this);}
    Set<String> chosen(String set){return prefs.getStringSet(set,Collections.emptySet());}
    Entry find(String key){for(Entry e:apps())if(e.key.equals(key))return e;return null;}
    Entry controls(){return find(new ComponentName(this,SettingsActivity.class).flattenToString());}
    /** A page or chat added to the list follows the app it belongs to. */
    private boolean in(String set,Entry e){
        return chosen(set).contains(e.key)||e.shortcut!=null&&NoticeService.has(chosen(set),e.component.getPackageName());
    }
    boolean pauses(Entry e){
        return !e.component.getPackageName().equals(getPackageName())&&!in("important",e)
            &&(!prefs.getBoolean("selectedPausesOnly",false)||in("pauseApps",e));
    }
    void open(Entry e){open(e,e.shortcut,null);}
    /** Opens an app, or one of its own shortcuts, after the pause if it has one. */
    void open(Entry e,String shortcut,String label){
        if(!pauses(e))launch(e,shortcut);
        else startActivity(new Intent(this,PauseActivity.class).putExtra("app",e.key).putExtra("shortcut",shortcut).putExtra("label",label));
    }
    void launch(Entry e,String shortcut){
        LauncherApps phone=getSystemService(LauncherApps.class);
        try{
            if(shortcut==null)phone.startMainActivity(e.component,e.user,null,motion());
            else phone.startShortcut(e.component.getPackageName(),shortcut,null,motion(),e.user);
            launched=true;
        }catch(RuntimeException ex){Toast.makeText(this,"App unavailable",Toast.LENGTH_SHORT).show();}
    }

    // ---- The four shortcuts ----

    static final String[] KINDS={"Camera","Phone","Messages","Calendar"};
    private static final Intent[] TASKS={new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),new Intent(Intent.ACTION_DIAL),
        new Intent(Intent.ACTION_SENDTO,Uri.parse("smsto:")),new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)};
    /** The chosen app, or else the one the phone uses for that task; null when there is none. */
    Entry shortcut(int slot){
        String key=prefs.getString("shortcut"+slot,"");if(!key.isEmpty())return find(key);
        List<ResolveInfo> able=new ArrayList<>(getPackageManager().queryIntentActivities(TASKS[slot],0));
        ResolveInfo set=getPackageManager().resolveActivity(TASKS[slot],0);if(set!=null)able.add(0,set);
        for(ResolveInfo r:able)for(Entry e:apps())
            if(e.shortcut==null&&e.user.equals(Process.myUserHandle())&&e.component.getPackageName().equals(r.activityInfo.packageName))return e;
        // Not every maker's app says what it is for.
        for(Entry e:apps())if(e.name.equalsIgnoreCase(KINDS[slot]))return e;
        return null;
    }
    /** What to draw for an app: the picture of the task it does, or else its first letter. */
    String sign(Entry e,int slot){
        for(int i=0;i<4&&e.shortcut==null;i++){
            int kind=(slot+i)%4;
            if(!getPackageManager().queryIntentActivities(new Intent(TASKS[kind]).setPackage(e.component.getPackageName()),0).isEmpty())return KINDS[kind];
        }
        return e.name.substring(0,e.name.offsetByCodePoints(0,1)).toUpperCase();
    }
    void pickShortcut(int slot,Runnable then){
        List<Entry> all=apps();String[] names=new String[all.size()];for(int i=0;i<names.length;i++)names[i]=all.get(i).title();
        dialog=new AlertDialog.Builder(this).setTitle("Choose shortcut "+(slot+1)).setItems(names,(d,w)->
            confirm("Set "+names[w],"Save this change?",()->{prefs.edit().putString("shortcut"+slot,all.get(w).key).apply();then.run();})
        ).setNegativeButton("Cancel",null).show();
    }
    void confirm(String title,String message,Runnable r){
        dialog=new AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton("Cancel",null).setPositiveButton("Confirm",(d,w)->r.run()).show();
    }
    LinearLayout page(){
        LinearLayout p=column();p.setBackgroundColor(BG);p.setPadding(dp(24),dp(Build.VERSION.SDK_INT<30?16:4),dp(24),dp(16));return p;
    }
}
