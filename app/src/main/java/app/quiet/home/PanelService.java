package app.quiet.home;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowManager.LayoutParams;
import android.view.accessibility.AccessibilityEvent;

/**
 * Catches the swipe from the top edge in every app, so it pulls down Quiet Home's panel, and locks the screen for Home.
 * It asks Android for no events and no window content: it cannot see what is on the screen.
 */
public class PanelService extends AccessibilityService implements Pull.Host {
    /** Null while the switch is off in Android's accessibility settings. */
    static PanelService on;
    Pull pull;
    private WindowManager windows;
    private View strip;
    private int buttons;
    private final BroadcastReceiver screen=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            String a=i.getAction();
            // Sent when Home or the app switcher opens.
            if(Intent.ACTION_CLOSE_SYSTEM_DIALOGS.equals(a)){pull.shut();return;}
            PlainWallpaper.newDay(c);
            // The lock screen keeps its own panel, so nothing private can be pulled down over it.
            if(Intent.ACTION_SCREEN_OFF.equals(a)||getSystemService(KeyguardManager.class).isKeyguardLocked())hide();
            else show();
        }
    };
    @Override protected void onServiceConnected(){
        windows=getSystemService(WindowManager.class);pull=new Pull(this,this);
        IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);f.addAction(Intent.ACTION_DATE_CHANGED);
        // Exported because the unlock message comes from Android's own interface app; only Android may send any of these.
        if(Build.VERSION.SDK_INT>=33)registerReceiver(screen,f,RECEIVER_EXPORTED);else registerReceiver(screen,f);
        on=this;
        if(!getSystemService(KeyguardManager.class).isKeyguardLocked())show();
    }
    @Override public boolean onUnbind(Intent i){
        if(on!=null){on=null;hide();unregisterReceiver(screen);}
        return super.onUnbind(i);
    }
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);if(pull!=null)pull.close();}
    @Override public void onAccessibilityEvent(AccessibilityEvent e){}
    @Override public void onInterrupt(){}

    private void show(){
        if(strip!=null)return;
        strip=new View(this){
            @Override public boolean onTouchEvent(MotionEvent e){
                int a=e.getActionMasked();
                // Android hands a drag from the top to its status bar unless the focused window handles that swipe
                // itself. The panel does (see attach), so it has to be there from the first touch.
                if(a==MotionEvent.ACTION_DOWN)pull.show();
                boolean mine=pull.touch(e);
                if(!mine&&(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL))pull.close();
                // If Android was quicker, its panel opens underneath: close it again, also after the finger lifts.
                if(mine&&a==MotionEvent.ACTION_CANCEL)for(int wait:new int[]{0,300,900})postDelayed(()->closeStock(),wait);
                return true;
            }
        };
        // A plain tap does nothing, as on any status bar; TalkBack opens the panel with a double tap.
        strip.setDefaultFocusHighlightEnabled(false);strip.setContentDescription("Notifications");strip.setOnClickListener(v->pull.open());
        int top=getResources().getDimensionPixelSize(getResources().getIdentifier("status_bar_height","dimen","android"));
        // shortcut: full-screen apps lose taps on this strip too, because Android does not tell an overlay when the status bar hides.
        if(Build.VERSION.SDK_INT>=30)strip.setOnApplyWindowInsetsListener((v,i)->{
            buttons=i.getInsetsIgnoringVisibility(WindowInsets.Type.tappableElement()).bottom;return i;
        });
        windows.addView(strip,window(top,LayoutParams.FLAG_NOT_FOCUSABLE));
    }
    private void hide(){
        pull.close();
        if(strip!=null){windows.removeViewImmediate(strip);strip=null;}
    }
    private LayoutParams window(int height,int flags){
        LayoutParams w=new LayoutParams(-1,height,LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags|LayoutParams.FLAG_LAYOUT_IN_SCREEN|LayoutParams.FLAG_LAYOUT_NO_LIMITS,PixelFormat.TRANSLUCENT);
        w.gravity=Gravity.TOP;w.setTitle("Quiet Home");
        if(Build.VERSION.SDK_INT>=30){w.setFitInsetsTypes(0);w.layoutInDisplayCutoutMode=LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;}
        else if(Build.VERSION.SDK_INT>=28)w.layoutInDisplayCutoutMode=LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        return w;
    }
    @Override public void attach(Panel p){
        // Covers the gesture line at the bottom, but never the buttons of a three-button bar.
        int h=buttons==0||Build.VERSION.SDK_INT<30?-1:windows.getMaximumWindowMetrics().getBounds().height()-buttons;
        p.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        windows.addView(p,window(h,0));
    }
    @Override public void detach(Panel p){windows.removeViewImmediate(p);}
    private void closeStock(){if(Build.VERSION.SDK_INT>=31&&pull.isOpen())performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE);}
    /** The same as the power button, so fingerprint and face unlock keep working. False when the service is off. */
    static boolean lock(){return on!=null&&Build.VERSION.SDK_INT>=28&&on.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);}
    void stockPanel(){pull.close();performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);}
}
