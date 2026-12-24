package app.quiet.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.StatusBarNotification;
import android.telephony.PhoneStateListener;
import android.telephony.SignalStrength;
import android.telephony.TelephonyManager;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Date;

/** Quiet Home's own status bar: the time and how many important notifications wait, then Wi-Fi, mobile signal and battery. */
final class TopLine extends LinearLayout {
    private final Look look;
    private final boolean count;
    private final TextView time,waiting,battery;
    private final Signs signs;
    private final View camera;
    private final boolean mobile;
    private boolean live;
    private final Runnable notices=this::fill;
    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){if(Intent.ACTION_BATTERY_CHANGED.equals(i.getAction()))battery(i);else fill();}
    };
    private final ConnectivityManager.NetworkCallback network=new ConnectivityManager.NetworkCallback(){
        @Override public void onCapabilitiesChanged(Network n,NetworkCapabilities c){signs.show(c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),signs.bars,signs.charging);}
        @Override public void onLost(Network n){signs.show(false,signs.bars,signs.charging);}
    };
    // The replacement for this listener starts with Android 12; this one needs no permission and works on all.
    private final PhoneStateListener signal=new PhoneStateListener(){
        @Override public void onSignalStrengthsChanged(SignalStrength s){signs.show(signs.wifi,s.getLevel(),signs.charging);}
    };
    private void battery(Intent i){
        int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,0)*100/Math.max(1,i.getIntExtra(BatteryManager.EXTRA_SCALE,100));
        battery.setText(level+"%");battery.setContentDescription("Battery "+level+"%");
        signs.show(signs.wifi,signs.bars,i.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0);
    }
    TopLine(Look l,boolean count){
        super(l.context);look=l;this.count=count;
        time=text(l.TEXT);battery=text(l.SUB);
        waiting=text(l.SUB);waiting.setPadding(l.dp(8),0,0,0);waiting.setEllipsize(TextUtils.TruncateAt.END);
        mobile=l.context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY);
        signs=new Signs(l,time.getTextSize()/14);if(mobile)signs.bars=0;
        // Two equal halves, so a camera in the middle has text beside it and never on it.
        LinearLayout left=l.line(),right=l.line();
        left.addView(time);left.addView(waiting);right.addView(signs,new LayoutParams(0,-1,1));right.addView(battery);
        setGravity(Gravity.CENTER_VERTICAL);
        addView(left,new LayoutParams(0,-2,1));addView(camera=new View(l.context),0,1);addView(right,new LayoutParams(0,-2,1));
        fit(0,null);
    }
    /** Grows with the text size only as far as both halves still fit beside the camera. */
    private TextView text(int color){
        TextView t=look.label("",14,color);t.setSingleLine();
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX,Math.min(t.getTextSize(),look.dp(16)));return t;
    }
    /** As tall as the phone's own status bar and clear of the camera, wherever that sits. */
    void fit(int height,DisplayCutout cut){
        Rect hole=cut==null||Build.VERSION.SDK_INT<29?new Rect():cut.getBoundingRectTop();
        int side=look.dp(24),gap=look.dp(4),width=getResources().getDisplayMetrics().widthPixels,from=side,to=side,middle=0;
        if(hole.right>width*.65f)to=Math.max(side,width-hole.left+gap);
        else if(hole.left>width*.35f)middle=hole.width()+2*gap;
        else if(hole.right>0)from=Math.max(side,hole.right+gap);
        setMinimumHeight(Math.max(height,look.dp(24)));setPadding(from,0,to,0);
        camera.getLayoutParams().width=middle;camera.requestLayout();
    }
    private final Runnable back=()->setAlpha(1);
    /** After a swipe from the top edge Android shows its own bar for almost three seconds; two at once cannot be read. */
    void giveWay(){setAlpha(0);removeCallbacks(back);postDelayed(back,3000);}
    // Listens only while someone can see it, so a screen left open behind other apps costs no battery.
    @Override public void onVisibilityAggregated(boolean visible){
        super.onVisibilityAggregated(visible);
        if(visible==live)return;live=visible;
        ConnectivityManager networks=getContext().getSystemService(ConnectivityManager.class);
        if(mobile)getContext().getSystemService(TelephonyManager.class).listen(signal,visible?PhoneStateListener.LISTEN_SIGNAL_STRENGTHS:PhoneStateListener.LISTEN_NONE);
        if(!visible){getContext().unregisterReceiver(receiver);networks.unregisterNetworkCallback(network);NoticeService.unwatch(notices);return;}
        IntentFilter f=new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);f.addAction(Intent.ACTION_TIMEZONE_CHANGED);f.addAction(Intent.ACTION_BATTERY_CHANGED);
        Intent now=getContext().registerReceiver(receiver,f);if(now!=null)battery(now);
        // Without a network there is no first call.
        signs.show(false,signs.bars,signs.charging);networks.registerDefaultNetworkCallback(network,new Handler(Looper.getMainLooper()));
        NoticeService.watch(notices);fill();
    }
    private void fill(){
        // Without AM or PM, as on the phone's own status bar: there is a camera in the way.
        time.setText(DateFormat.format(DateFormat.is24HourFormat(getContext())?"HH:mm":"h:mm",new Date()));
        if(!count)return;
        int n=0;
        for(StatusBarNotification s:NoticeService.list())if(s.isClearable()&&NoticeService.important(look.prefs,s))n++;
        waiting.setText(n==0?"":n+" new");waiting.setContentDescription(n==0?null:n+(n==1?" important notification":" important notifications"));
    }
    /** Wi-Fi, mobile signal and charging, against the battery level and as large as its text, or smaller beside a wide camera. */
    private static final class Signs extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path bolt=new Path();
        private final Look look;
        private final float unit;
        private boolean wifi,charging;
        /** 0 to 4, or -1 for a device without a phone in it. */
        private int bars=-1;
        Signs(Look l,float unit){
            super(l.context);look=l;this.unit=unit;
            bolt.moveTo(4.6f,0);bolt.lineTo(0,7);bolt.lineTo(3,7);bolt.lineTo(2,12);bolt.lineTo(6.6f,4.8f);bolt.lineTo(3.6f,4.8f);bolt.close();
        }
        void show(boolean wifi,int bars,boolean charging){
            setContentDescription((wifi?"Wi-Fi. ":"")+(bars<0?"":"Mobile signal "+bars+" of 4. ")+(charging?"Charging.":""));
            if(wifi==this.wifi&&bars==this.bars&&charging==this.charging)return;
            this.wifi=wifi;this.bars=bars;this.charging=charging;invalidate();
        }
        @Override protected void onDraw(Canvas c){
            int wide=(wifi?22:0)+(bars<0?0:21)+(charging?10:0);if(wide==0)return;
            float size=Math.min(unit,getWidth()/(float)wide);
            c.translate(getWidth()-wide*size,(getHeight()-12*size)/2);c.scale(size,size);paint.setColor(look.SUB);
            if(wifi){
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.7f);
                for(float r=3.6f;r<11;r+=3.4f)c.drawArc(8-r,11-r,8+r,11+r,225,90,false,paint);
                paint.setStyle(Paint.Style.FILL);c.drawCircle(8,10.7f,1.3f,paint);c.translate(22,0);
            }
            paint.setStyle(Paint.Style.FILL);
            if(bars>=0){
                for(int i=0;i<4;i++){paint.setColor(i<bars?look.SUB:look.DOT);c.drawRect(i*4,9-i*3,i*4+3,12,paint);}
                c.translate(21,0);paint.setColor(look.SUB);
            }
            if(charging)c.drawPath(bolt,paint);
        }
    }
}
