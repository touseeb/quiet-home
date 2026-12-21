package app.quiet.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.text.Collator;
import java.util.*;

public abstract class QuietActivity extends Activity {
    int BG=0xff202224, TEXT=0xffe1e2de, SUB=0xff969a98, LINE=0xff343739;
    private long appearanceRevision;
    static int blend(int a,int b,float amount){
        return android.graphics.Color.rgb(
            (int)(android.graphics.Color.red(a)*(1-amount)+android.graphics.Color.red(b)*amount),
            (int)(android.graphics.Color.green(a)*(1-amount)+android.graphics.Color.green(b)*amount),
            (int)(android.graphics.Color.blue(a)*(1-amount)+android.graphics.Color.blue(b)*amount));
    }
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
        BG=prefs.getInt("backgroundColor",BG);TEXT=prefs.getInt("textColor",TEXT);
        SUB=blend(BG,TEXT,.65f);LINE=blend(BG,TEXT,.16f);
        getWindow().setStatusBarColor(BG);
        if(prefs.getBoolean("lightTheme",false)){
            getWindow().getDecorView().setSystemUiVisibility(
                android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR |
                android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        getWindow().setNavigationBarColor(BG);
        loadEntries();
    }
    @Override protected void onResume(){
        super.onResume();
        if(prefs.getLong("appearanceRevision",0)!=appearanceRevision){recreate();}
    }
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    int rowHeight(){return prefs.getInt("rowHeight",52);}
    int iconSize(){return prefs.getInt("iconSize",26);}
    boolean reduceMotion(){return prefs.getBoolean("reduceMotion",true);}
    @Override public void startActivity(Intent intent){
        boolean own=intent.getComponent()!=null && intent.getComponent().getPackageName().equals(getPackageName());
        super.startActivity(intent);
        if(own&&reduceMotion())overridePendingTransition(0,0);
    }
    @Override public void finish(){
        super.finish();if(prefs!=null&&reduceMotion())overridePendingTransition(0,0);
    }
    TextView label(String s,float size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size*prefs.getFloat("fontScale",1f));t.setTextColor(color);
        if(prefs.getBoolean("mediumWeight",false))t.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
        t.setGravity(Gravity.CENTER_VERTICAL);return t;
    }
    LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    void rule(LinearLayout l){View v=new View(this);v.setBackgroundColor(LINE);l.addView(v,-1,dp(1));}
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
                    ||p.equals(getPackageName()))important.add(e.key());
            }
            prefs.edit().putStringSet("important",important).putBoolean("initialized",true).apply();
        }
    }
    Set<String> important(){return prefs.getStringSet("important",Collections.emptySet());}
    Entry find(String key){for(Entry e:entries)if(e.key().equals(key))return e;return null;}
    void open(Entry e){
        if(e==null)return;
        Runnable go=()->{
            try{
                Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(e.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                startActivity(i);
            }catch(RuntimeException ex){Toast.makeText(this,"App unavailable",Toast.LENGTH_SHORT).show();}
        };
        boolean pause=!important().contains(e.key());
        if(prefs.getBoolean("selectedPausesOnly",false))
            pause=prefs.getStringSet("pauseApps",Collections.emptySet()).contains(e.key())&&!important().contains(e.key());
        if(!pause||e.component.getPackageName().equals(getPackageName()))go.run();
        else new AlertDialog.Builder(this).setTitle("What did you plan to do?")
            .setMessage("Opening "+e.title()).setNegativeButton("Go back",null)
            .setPositiveButton("Continue",(d,w)->go.run()).show();
    }
    LinearLayout page(){
        LinearLayout p=column();p.setBackgroundColor(BG);p.setPadding(dp(24),dp(16),dp(24),dp(16));return p;
    }
}
