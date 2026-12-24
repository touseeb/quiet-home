package app.quiet.home;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import app.quiet.home.Apps.Entry;

/** The stop before a distracting app: leaving is instant, continuing takes a breath. */
public class PauseActivity extends QuietActivity {
    // shortcut: one fixed wait for every app, make it a setting if it feels too long or too short.
    private static final int SECONDS=3;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private TextView go;

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        // From the app list, or from a notification, which only knows its package.
        Entry app=find(getIntent().getStringExtra("app"));String pkg=getIntent().getStringExtra("package"),notice=getIntent().getStringExtra("notice");
        for(Entry e:apps())if(app==null&&e.shortcut==null&&e.component.getPackageName().equals(pkg))app=e;
        if(app==null){finish();return;}
        Entry chosen=app;String shortcut=getIntent().getStringExtra("shortcut"),label=getIntent().getStringExtra("label");
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);
        LinearLayout p=page();sc.addView(p);setContentView(sc);
        p.addView(new View(this),new LinearLayout.LayoutParams(1,0,2));
        p.addView(title("What did you plan to do?",36),-1,-2);
        TextView name=label("Opening "+app.title()+(label==null?"":" · "+label),18,SUB);name.setPadding(0,dp(16),0,dp(24));p.addView(name,-1,-2);
        p.addView(new View(this),new LinearLayout.LayoutParams(1,0,3));
        TextView back=label("Go back",18,BG);back.setBackgroundColor(TEXT);back.setGravity(Gravity.CENTER);
        back.setOnClickListener(v->finish());p.addView(back,-1,dp(56));
        go=label("",18,SUB);go.setGravity(Gravity.CENTER);
        go.setOnClickListener(v->{if(notice==null||!NoticeService.open(this,notice))launch(chosen,shortcut);finish();});p.addView(go,-1,dp(64));
    }
    private void count(int left){
        go.setEnabled(left==0);go.setTextColor(left==0?TEXT:SUB);
        go.setText(left==0?"Continue":"Continue in "+left);
        if(left>0)handler.postDelayed(()->count(left-1),1000);
    }
    // The wait only counts while you are looking at it.
    @Override protected void onResume(){super.onResume();if(go!=null)count(SECONDS);}
    @Override protected void onPause(){handler.removeCallbacksAndMessages(null);super.onPause();}
}
