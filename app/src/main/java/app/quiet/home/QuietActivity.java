package app.quiet.home;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.graphics.Insets;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.text.Collator;
import java.util.*;

public abstract class QuietActivity extends Activity {
    Look look;
    int BG,TEXT,SUB,LINE,DOT;
    private long appearanceRevision;
    private TopLine topLine;
    Pull ownPull;
    private boolean mayPull,pulling;
    SharedPreferences prefs;
    final ArrayList<Entry> entries=new ArrayList<>();
    static class Entry {
        final ComponentName component;
        final String name;
        String publisher="";
        Entry(ComponentName c,String n){component=c;name=n;}
        String key(){return component.flattenToString();}
        String title(){return publisher.isEmpty()?name:name+" · "+publisher;}
    }
    @Override public void onCreate(android.os.Bundle b){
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
        loadEntries();
    }
    /** Every screen starts with Quiet Home's own status line; the phone's status bar stays hidden behind it. */
    @Override public void setContentView(View v){
        // shortcut: Android 8 to 10 keep their own status bar, the calls to replace it start with 11.
        if(Build.VERSION.SDK_INT<30){super.setContentView(v);return;}
        LinearLayout all=new LinearLayout(this);all.setOrientation(LinearLayout.VERTICAL);all.setBackgroundColor(BG);
        topLine=new TopLine(look,true);topLine.setContentDescription("Status. Opens notifications");topLine.setOnClickListener(x->pull().open());
        all.addView(topLine,-1,-2);all.addView(v,new LinearLayout.LayoutParams(-1,0,1));
        all.setOnApplyWindowInsetsListener((w,i)->{
            Insets top=w.getRootWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()|WindowInsets.Type.displayCutout());
            topLine.setMinimumHeight(Math.max(top.top,dp(24)));w.setPadding(top.left,0,top.right,0);return i;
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
            if(!pulling){pulling=true;cancelTouch(e);}
            return true;
        }
        return super.dispatchTouchEvent(e);
    }
    /** Takes a drag away from whatever was touched, so it is not also a tap. */
    void cancelTouch(MotionEvent e){
        MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
    }
    @Override public void onBackPressed(){if(!ownPull.shut())super.onBackPressed();}
    @Override protected void onStop(){ownPull.close();super.onStop();}
    @Override protected void onResume(){
        super.onResume();
        if(prefs.getLong("appearanceRevision",0)!=appearanceRevision){recreate();}
    }
    int dp(float n){return look.dp(n);}
    int rowHeight(){return prefs.getInt("rowHeight",52);}
    int iconSize(){return prefs.getInt("iconSize",26);}
    boolean reduceMotion(){return look.still();}
    // One short movement everywhere, also into other apps.
    @Override public void startActivity(Intent intent){
        super.startActivity(intent,(reduceMotion()?ActivityOptions.makeCustomAnimation(this,0,0)
            :ActivityOptions.makeCustomAnimation(this,R.anim.quiet_in,R.anim.quiet_stay)).toBundle());
    }
    @Override public void finish(){
        super.finish();if(look==null)return;
        if(reduceMotion())overridePendingTransition(0,0);else overridePendingTransition(R.anim.quiet_stay,R.anim.quiet_out);
    }
    TextView label(String s,float size,int color){return look.label(s,size,color);}
    TextView title(String s,float size){return look.title(s,size);}
    LinearLayout column(){return look.column();}
    void rule(LinearLayout l){look.rule(l);}
    void loadEntries(){
        entries.clear();
        Set<String> seen=new HashSet<>();
        Intent q=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for(ResolveInfo r:getPackageManager().queryIntentActivities(q,0)){
            if(r.activityInfo==null || r.activityInfo.packageName.equals(getPackageName()))continue;
            ComponentName c=new ComponentName(r.activityInfo.packageName,r.activityInfo.name);
            if(!seen.add(c.flattenToString()))continue;
            CharSequence n=r.loadLabel(getPackageManager());
            entries.add(new Entry(c,n==null?c.getPackageName():n.toString()));
        }
        entries.add(new Entry(new ComponentName(this,SettingsActivity.class),"Quiet Home"));
        Map<String,Integer> counts=new HashMap<>();
        for(Entry e:entries)counts.merge(e.name.toLowerCase(Locale.ROOT),1,Integer::sum);
        for(Entry e:entries)if(counts.get(e.name.toLowerCase(Locale.ROOT))>1){
            String p=e.component.getPackageName();
            e.publisher=p.startsWith("com.google.")?"Google":p.startsWith("com.samsung.")?"Samsung":p;
        }
        Collator c=Collator.getInstance();entries.sort((a,b)->c.compare(a.title(),b.title()));
        if(!prefs.getBoolean("initialized",false)){
            Set<String> important=new HashSet<>();
            for(Entry e:entries){
                String p=e.component.getPackageName();
                if(p.equals("com.samsung.android.dialer")||p.equals("com.google.android.dialer")
                    ||p.equals("com.samsung.android.messaging")||p.equals("com.google.android.apps.messaging")
                    ||p.equals("com.samsung.android.calendar")||p.equals("com.google.android.calendar")
                    ||p.equals("com.sec.android.app.camera")||p.equals("com.google.android.GoogleCamera")||p.equals("com.android.camera2")
                    ||p.equals(getPackageName()))important.add(e.key());
            }
            prefs.edit().putStringSet("important",important).putBoolean("initialized",true).apply();
        }
    }
    Set<String> important(){return prefs.getStringSet("important",Collections.emptySet());}
    Entry find(String key){for(Entry e:entries)if(e.key().equals(key))return e;return null;}
    void launch(Entry e){
        try{
            Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(e.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(i);
        }catch(RuntimeException ex){Toast.makeText(this,"App unavailable",Toast.LENGTH_SHORT).show();}
    }
    void open(Entry e){
        if(e==null)return;
        boolean pause=!important().contains(e.key());
        if(prefs.getBoolean("selectedPausesOnly",false))
            pause=prefs.getStringSet("pauseApps",Collections.emptySet()).contains(e.key())&&!important().contains(e.key());
        if(!pause||e.component.getPackageName().equals(getPackageName()))launch(e);
        else startActivity(new Intent(this,PauseActivity.class).putExtra("app",e.key()));
    }
    LinearLayout page(){
        LinearLayout p=column();p.setBackgroundColor(BG);p.setPadding(dp(24),dp(Build.VERSION.SDK_INT<30?16:4),dp(24),dp(16));return p;
    }
}
