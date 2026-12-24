package app.quiet.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Quiet Home's colours and text, shared by its screens, the panel and the background picture. */
final class Look {
    static final boolean SAMSUNG="samsung".equalsIgnoreCase(Build.MANUFACTURER);
    final Context context;
    final SharedPreferences prefs;
    final int BG,TEXT,SUB,LINE,DOT;
    Look(Context c){
        prefs=c.getSharedPreferences("quiet",0);
        // A service has no theme of its own.
        context=new ContextThemeWrapper(c,prefs.getBoolean("lightTheme",false)?R.style.QuietLight:R.style.QuietTheme);
        BG=prefs.getInt("backgroundColor",0xff202224);TEXT=prefs.getInt("textColor",0xffe1e2de);
        SUB=blend(BG,TEXT,.65f);LINE=blend(BG,TEXT,.16f);DOT=blend(BG,TEXT,.25f);
    }
    /** Enough difference in brightness to read one on the other. */
    static boolean readable(int a,int b){return Math.abs(Color.luminance(a|0xff000000)-Color.luminance(b|0xff000000))>=.25;}
    private static int blend(int a,int b,float amount){
        return Color.rgb((int)(Color.red(a)*(1-amount)+Color.red(b)*amount),
            (int)(Color.green(a)*(1-amount)+Color.green(b)*amount),
            (int)(Color.blue(a)*(1-amount)+Color.blue(b)*amount));
    }
    int dp(float n){return Math.round(n*context.getResources().getDisplayMetrics().density);}
    boolean still(){return prefs.getBoolean("reduceMotion",false);}
    TextView label(String s,float size,int color){
        TextView t=new TextView(context);t.setText(s);t.setTextSize(size*prefs.getFloat("fontScale",1f));t.setTextColor(color);
        if(prefs.getBoolean("mediumWeight",false))t.setTypeface(Typeface.create("sans-serif-medium",0));
        t.setGravity(Gravity.CENTER_VERTICAL);return t;
    }
    TextView title(String s,float size){
        TextView t=label(s,size,TEXT);
        if(!prefs.getBoolean("mediumWeight",false))t.setTypeface(Typeface.create("sans-serif-light",0));
        return t;
    }
    LinearLayout column(){
        LinearLayout l=new LinearLayout(context){
            // Fixed heights cut text off at large font sizes, so rows of text treat them as a minimum.
            @Override public void addView(View v,int w,int h){
                if(h>0&&(v instanceof TextView||v instanceof LinearLayout)){v.setMinimumHeight(h);h=-2;}
                super.addView(v,w,h);
            }
        };
        l.setOrientation(LinearLayout.VERTICAL);return l;
    }
    LinearLayout line(){LinearLayout l=new LinearLayout(context);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    void rule(LinearLayout l){View v=new View(context);v.setBackgroundColor(LINE);l.addView(v,-1,dp(1));}
}
