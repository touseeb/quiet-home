package app.quiet.home;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Notifications and quick controls as plain text. It unrolls from the top edge under the finger and rolls back up the same way. */
final class Panel extends FrameLayout {
    private static final int NONE=0,ROLL=1,SWIPE=2;
    private final Look look;
    private final Runnable gone;
    private final LinearLayout sheet,content,list,controls;
    private final ScrollView scroll;
    final TopLine topLine;
    private final Paint edgeLine=new Paint();
    private final Rect shown=new Rect();
    private final int slop;
    private final Runnable refresh=this::fill;
    private final CameraManager camera;
    private String torch;
    private boolean torchOn,othersOpen,stale;
    private final CameraManager.TorchCallback torchState=new CameraManager.TorchCallback(){
        @Override public void onTorchModeChanged(String id,boolean on){if(id.equals(torch)&&on!=torchOn){torchOn=on;fill();}}
    };
    private float edge,startX,startY;
    private int mode;
    private boolean atEnd;
    private View swiped;
    private VelocityTracker speed;
    private ValueAnimator motion;
    private Boolean settleLater;

    /** Whether letting go here opens the panel: a flick decides, otherwise how far it was pulled. */
    static boolean opens(Context c,float velocity,float y){
        float flick=400*c.getResources().getDisplayMetrics().density;
        return velocity>flick||velocity>-flick&&y>c.getResources().getDisplayMetrics().heightPixels*.3f;
    }
    Panel(Look l,Runnable gone){
        super(l.context);look=l;this.gone=gone;slop=ViewConfiguration.get(l.context).getScaledTouchSlop();
        edgeLine.setColor(l.DOT);setWillNotDraw(false);
        sheet=new LinearLayout(l.context);sheet.setOrientation(LinearLayout.VERTICAL);sheet.setBackgroundColor(l.BG);
        topLine=new TopLine(l,false);sheet.addView(topLine,-1,-2);
        scroll=new ScrollView(l.context);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        content=l.column();content.setPadding(l.dp(24),l.dp(8),l.dp(24),0);scroll.addView(content);
        list=l.column();content.addView(list,-1,-2);
        sheet.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        controls=l.column();
        // Within reach of the thumb when there is room, otherwise after the notifications.
        if(getResources().getConfiguration().screenHeightDp>=480){controls.setPadding(l.dp(24),0,l.dp(24),0);sheet.addView(controls,-1,-2);}
        else content.addView(controls,-1,-2);
        addView(sheet,-1,-1);
        setFocusableInTouchMode(true);setDefaultFocusHighlightEnabled(false);
        if(Build.VERSION.SDK_INT>=28)setAccessibilityPaneTitle("Notifications");
        camera=l.context.getSystemService(CameraManager.class);
        try{
            for(String id:camera.getCameraIdList())
                if(torch==null&&Boolean.TRUE.equals(camera.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE)))torch=id;
        }catch(Exception ignored){}
        edge(0);fill();
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();requestFocus();requestApplyInsets();
        NoticeService.watch(refresh);if(torch!=null)camera.registerTorchCallback(torchState,getHandler());
    }
    @Override protected void onDetachedFromWindow(){
        NoticeService.unwatch(refresh);if(torch!=null)camera.unregisterTorchCallback(torchState);super.onDetachedFromWindow();
    }
    @Override public WindowInsets onApplyWindowInsets(WindowInsets i){
        WindowInsets all=getRootWindowInsets();if(all==null)all=i;
        if(Build.VERSION.SDK_INT>=30){
            android.graphics.Insets bars=all.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            topLine.fit(bars.top,all.getDisplayCutout());sheet.setPadding(bars.left,0,bars.right,bars.bottom);
        }else sheet.setPadding(0,all.getSystemWindowInsetTop(),0,all.getSystemWindowInsetBottom());
        return i;
    }

    // ---- Motion ----

    void edge(float y){
        int h=getHeight();if(h>0)y=Math.min(y,h);
        edge=Math.max(0,y);
        // The text stays where it will end up; only the edge moves, like a blind being pulled down.
        shown.set(0,0,Math.max(1,getWidth()),(int)edge);sheet.setClipBounds(shown);
        setBackgroundColor(Color.argb(h==0?0:(int)(150*edge/h),0,0,0));
        invalidate();
    }
    @Override protected void dispatchDraw(Canvas c){
        super.dispatchDraw(c);
        if(edge>0&&edge<getHeight())c.drawRect(0,edge-look.dp(1),getWidth(),edge,edgeLine);
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        super.onLayout(changed,l,t,r,b);
        if(changed)edge(edge);
        if(settleLater!=null&&b>t){boolean open=settleLater;settleLater=null;post(()->settle(open,0));}
    }
    void settle(boolean open,float velocity){
        int h=getHeight();if(h==0){settleLater=open;return;}
        if(motion!=null){motion.removeAllListeners();motion.cancel();}
        float to=open?h:0,distance=Math.abs(to-edge);
        // As fast as the finger was, within what still reads as one movement.
        long time=Math.round(Math.min(280,Math.max(120,1800*distance/Math.max(1,Math.abs(velocity)))));
        motion=ValueAnimator.ofFloat(edge,to).setDuration(look.still()||distance==0?0:time);
        motion.setInterpolator(new DecelerateInterpolator(1.8f));
        motion.addUpdateListener(a->edge((float)a.getAnimatedValue()));
        if(!open)motion.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator a){gone.run();}});
        motion.start();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(e.getKeyCode()==KeyEvent.KEYCODE_BACK){if(e.getAction()==KeyEvent.ACTION_UP)settle(false,0);return true;}
        return super.dispatchKeyEvent(e);
    }
    // A drag up rolls the panel away; a drag sideways over a notification dismisses it.
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN){
            startX=e.getX();startY=e.getY();mode=NONE;swiped=null;
            if(speed!=null)speed.recycle();speed=VelocityTracker.obtain();
            boolean onList=startY>scroll.getTop()&&startY<scroll.getBottom();
            atEnd=!onList||!scroll.canScrollVertically(1);
            if(onList)swiped=noticeAt(startY);
        }
        if(speed==null)return true;
        speed.addMovement(e);
        float dx=e.getX()-startX,dy=e.getY()-startY;
        if(a==MotionEvent.ACTION_MOVE&&mode==NONE){
            if(swiped!=null&&Math.abs(dx)>slop&&Math.abs(dx)>Math.abs(dy))mode=SWIPE;
            else if(atEnd&&-dy>slop&&-dy>Math.abs(dx))mode=ROLL;
            if(mode!=NONE){
                MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);cancel.recycle();
            }
        }
        if(mode==NONE)super.dispatchTouchEvent(e);
        else if(mode==ROLL)edge(getHeight()+Math.min(0,dy));
        else{swiped.setTranslationX(dx);swiped.setAlpha(1-Math.min(1,Math.abs(dx)/getWidth()));}
        if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){
            speed.computeCurrentVelocity(1000);float vx=speed.getXVelocity(),vy=speed.getYVelocity();speed.recycle();speed=null;
            float flick=look.dp(400);
            if(mode==ROLL)settle(a==MotionEvent.ACTION_CANCEL||vy>-flick&&edge>getHeight()*.75f,vy);
            if(mode==SWIPE){
                boolean away=a==MotionEvent.ACTION_UP&&(Math.abs(vx)>flick&&vx*dx>0||Math.abs(dx)>getWidth()*.4f);
                View row=swiped;mode=NONE;
                row.animate().translationX(away?Math.signum(dx)*getWidth():0).alpha(away?0:1).setDuration(look.still()?0:140)
                    .withEndAction(()->{if(away)dismiss((StatusBarNotification)row.getTag());else if(stale)fill();});
            }
            mode=NONE;
        }
        return true;
    }
    private View noticeAt(float y){
        y+=scroll.getScrollY()-scroll.getTop()-content.getTop()-list.getTop();
        for(int i=0;i<list.getChildCount();i++){
            View v=list.getChildAt(i);
            if(y>=v.getTop()&&y<v.getBottom())
                return v.getTag() instanceof StatusBarNotification&&((StatusBarNotification)v.getTag()).isClearable()?v:null;
        }
        return null;
    }
    private void dismiss(StatusBarNotification n){if(NoticeService.on!=null)NoticeService.on.cancelNotification(n.getKey());}

    // ---- Content ----

    private void fill(){
        // A row being dragged must not be rebuilt under the finger.
        if(mode==SWIPE){stale=true;return;}
        stale=false;list.removeAllViews();controls.removeAllViews();
        LocalDate today=LocalDate.now();
        list.addView(look.title(today.format(DateTimeFormatter.ofPattern("EEEE",Locale.getDefault())),34),-1,-2);
        TextView date=look.label(today.format(DateTimeFormatter.ofPattern("d MMMM",Locale.getDefault())),16,look.SUB);
        date.setPadding(0,0,0,look.dp(12));list.addView(date,-1,-2);
        List<StatusBarNotification> all=NoticeService.list(),important=new ArrayList<>(),others=new ArrayList<>();
        for(StatusBarNotification n:all)(NoticeService.important(look.prefs,n)?important:others).add(n);
        if(NoticeService.on==null){
            TextView off=look.label("Notifications are not turned on yet. Tap to set them up.",17,look.TEXT);
            off.setPadding(0,look.dp(16),0,look.dp(16));off.setOnClickListener(v->go(new Intent(getContext(),SettingsActivity.class).putExtra("screen","setup")));
            list.addView(off,-1,-2);
        }else if(important.isEmpty()){
            TextView none=look.label(others.isEmpty()?"No notifications":"Nothing important",17,look.SUB);
            list.addView(none,-1,look.dp(56));
        }else{
            heading("Important");
            for(StatusBarNotification n:important)notice(n);
        }
        if(!others.isEmpty()){
            LinearLayout fold=look.line();fold.setMinimumHeight(look.dp(56));
            fold.addView(look.label(others.size()+(others.size()==1?" from another app":" from other apps"),17,look.SUB),new LinearLayout.LayoutParams(0,-2,1));
            fold.addView(look.label(othersOpen?"Hide":"Show",17,look.TEXT));
            fold.setOnClickListener(v->{othersOpen=!othersOpen;fill();});
            if(important.isEmpty())look.rule(list);
            list.addView(fold,-1,-2);look.rule(list);
            if(othersOpen)for(StatusBarNotification n:others)notice(n);
        }
        controls();
        boolean clearable=false;for(StatusBarNotification n:all)clearable|=n.isClearable();
        LinearLayout foot=look.line();foot.setMinimumHeight(look.dp(56));
        TextView clear=look.label("Clear all",16,clearable?look.TEXT:look.DOT);clear.setMinHeight(look.dp(56));clear.setEnabled(clearable);
        clear.setOnClickListener(v->{NoticeService.on.cancelAllNotifications();settle(false,0);});
        // With large text each takes a second line instead of running into the other.
        int width=getResources().getDisplayMetrics().widthPixels-look.dp(48);clear.setMaxWidth(width/2);clear.measure(0,0);
        foot.addView(clear);foot.addView(new View(getContext()),new LinearLayout.LayoutParams(0,1,1));
        // Quick replies, music and brightness live there. Without the service that panel still opens by itself.
        if(PanelService.on!=null){
            TextView stock=look.label(Look.SAMSUNG?"Samsung panel":"Android panel",16,look.SUB);stock.setMinHeight(look.dp(56));
            stock.setMaxWidth(width-clear.getMeasuredWidth()-look.dp(16));stock.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
            stock.setOnClickListener(v->PanelService.on.stockPanel());foot.addView(stock);
        }
        controls.addView(foot,-1,-2);
    }
    private void heading(String s){
        TextView t=look.label(s,15,look.SUB);t.setGravity(Gravity.BOTTOM);t.setPadding(0,0,0,look.dp(4));list.addView(t,-1,look.dp(40));
    }
    private void notice(StatusBarNotification n){
        LinearLayout r=look.column();r.setPadding(0,look.dp(12),0,look.dp(12));r.setTag(n);
        LinearLayout from=look.line();
        from.addView(line(look.label(appName(n.getPackageName()),14,look.SUB),1),new LinearLayout.LayoutParams(0,-2,1));
        from.addView(look.label(time(n.getPostTime()),14,look.SUB));r.addView(from,-1,-2);
        String title=NoticeService.title(n),text=NoticeService.text(n);
        if(!title.isEmpty())r.addView(line(look.label(title,18,look.TEXT),2),-1,-2);
        if(!text.isEmpty())r.addView(line(look.label(text,15,look.SUB),2),-1,-2);
        r.setOnClickListener(v->open(n));
        if(n.isClearable()&&Build.VERSION.SDK_INT>=30)androidAction(r,n);
        list.addView(r,-1,-2);look.rule(list);
    }
    private static TextView line(TextView t,int lines){t.setMaxLines(lines);t.setEllipsize(TextUtils.TruncateAt.END);return t;}
    // Swiping is not possible with TalkBack, so it offers "Dismiss" in its own menu.
    private void androidAction(View r,StatusBarNotification n){
        r.setAccessibilityDelegate(new AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo i){
                super.onInitializeAccessibilityNodeInfo(v,i);i.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_DISMISS);i.setDismissable(true);
            }
            @Override public boolean performAccessibilityAction(View v,int action,android.os.Bundle b){
                if(action==android.view.accessibility.AccessibilityNodeInfo.ACTION_DISMISS){dismiss(n);return true;}
                return super.performAccessibilityAction(v,action,b);
            }
        });
    }
    private String appName(String pkg){
        try{PackageManager m=getContext().getPackageManager();return m.getApplicationLabel(m.getApplicationInfo(pkg,0)).toString();}
        catch(PackageManager.NameNotFoundException e){return "System";}
    }
    private String time(long at){
        return DateUtils.isToday(at)?DateFormat.getTimeFormat(getContext()).format(new Date(at))
            :DateUtils.formatDateTime(getContext(),at,DateUtils.FORMAT_SHOW_DATE|DateUtils.FORMAT_ABBREV_MONTH|DateUtils.FORMAT_NO_YEAR);
    }

    // ---- Quick controls ----

    private void controls(){
        look.rule(controls);
        ConnectivityManager net=getContext().getSystemService(ConnectivityManager.class);
        NetworkCapabilities now=net.getNetworkCapabilities(net.getActiveNetwork());
        String internet=now==null?"Not connected":now.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"Wi-Fi"
            :now.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)?"Mobile data":"Connected";
        boolean bluetooth=Settings.Global.getInt(getContext().getContentResolver(),Settings.Global.BLUETOOTH_ON,0)!=0;
        LinearLayout a=look.line();
        control(a,"Internet",internet,false,()->go(new Intent(Build.VERSION.SDK_INT>=29?Settings.Panel.ACTION_INTERNET_CONNECTIVITY:Settings.ACTION_WIRELESS_SETTINGS)));
        control(a,"Bluetooth",bluetooth?"On":"Off",false,()->go(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        controls.addView(a,-1,-2);look.rule(controls);
        LinearLayout b=look.line();
        control(b,"Flashlight",torch==null?"None":torchOn?"On":"Off",torchOn,this::torch);
        boolean quiet=NoticeService.on!=null&&NoticeService.on.getCurrentInterruptionFilter()>NotificationListenerService.INTERRUPTION_FILTER_ALL;
        control(b,"Do not disturb",quiet?"On":"Off",quiet,()->{
            if(NoticeService.on==null)go(new Intent("android.settings.ZEN_MODE_SETTINGS"));
            else NoticeService.on.requestInterruptionFilter(quiet?NotificationListenerService.INTERRUPTION_FILTER_ALL:NotificationListenerService.INTERRUPTION_FILTER_PRIORITY);
        });
        controls.addView(b,-1,-2);look.rule(controls);
    }
    private void control(LinearLayout row,String name,String state,boolean lit,Runnable action){
        LinearLayout cell=look.column();cell.setGravity(Gravity.CENTER_VERTICAL);cell.setPadding(look.dp(lit?12:0),look.dp(10),0,look.dp(10));
        if(lit)cell.setBackgroundColor(look.TEXT);
        cell.addView(line(look.label(name,15,lit?look.BG:look.TEXT),1),-1,-2);
        cell.addView(line(look.label(state,14,lit?look.BG:look.SUB),1),-1,-2);
        cell.setOnClickListener(v->action.run());
        row.addView(cell,new LinearLayout.LayoutParams(0,-1,1));
    }
    private void torch(){
        if(torch!=null)try{camera.setTorchMode(torch,!torchOn);}catch(Exception e){android.widget.Toast.makeText(getContext(),"The camera is in use",android.widget.Toast.LENGTH_SHORT).show();}
    }

    // ---- Leaving ----

    private void open(StatusBarNotification n){
        String pkg=n.getPackageName();
        boolean asks=!NoticeService.important(look.prefs,n)&&getContext().getPackageManager().getLaunchIntentForPackage(pkg)!=null
            &&(!look.prefs.getBoolean("selectedPausesOnly",false)||NoticeService.has(look.prefs.getStringSet("pauseApps",Collections.emptySet()),pkg));
        if(asks)go(new Intent(getContext(),PauseActivity.class).putExtra("package",pkg).putExtra("notice",n.getKey()));
        else if(NoticeService.open(getContext(),n.getKey()))settle(false,0);
    }
    private void go(Intent i){
        try{getContext().startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));settle(false,0);}
        catch(ActivityNotFoundException e){android.widget.Toast.makeText(getContext(),"Not available on this phone",android.widget.Toast.LENGTH_SHORT).show();}
    }
}
