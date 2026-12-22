package app.quiet.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.service.notification.StatusBarNotification;
import android.text.format.DateFormat;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Date;

/** Quiet Home's own status bar: the time, how many important notifications wait, and the battery. */
final class TopLine extends LinearLayout {
    private final Look look;
    private final boolean count;
    private final TextView time,waiting,battery;
    private final Runnable notices=this::fill;
    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){if(Intent.ACTION_BATTERY_CHANGED.equals(i.getAction()))battery(i);else fill();}
    };
    private void battery(Intent i){
        int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,0)*100/Math.max(1,i.getIntExtra(BatteryManager.EXTRA_SCALE,100));
        battery.setText((i.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0?"Charging ":"")+level+"%");
    }
    TopLine(Look l,boolean count){
        super(l.context);look=l;this.count=count;
        setGravity(android.view.Gravity.CENTER_VERTICAL);setPadding(l.dp(24),0,l.dp(24),0);
        time=l.label("",14,l.TEXT);waiting=l.label("",14,l.SUB);battery=l.label("",14,l.SUB);
        waiting.setPadding(l.dp(12),0,0,0);
        addView(time);addView(waiting,new LayoutParams(0,-2,1));addView(battery);
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        IntentFilter f=new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);f.addAction(Intent.ACTION_TIMEZONE_CHANGED);f.addAction(Intent.ACTION_BATTERY_CHANGED);
        Intent now=getContext().registerReceiver(receiver,f);if(now!=null)battery(now);NoticeService.watch(notices);fill();
    }
    @Override protected void onDetachedFromWindow(){
        getContext().unregisterReceiver(receiver);NoticeService.unwatch(notices);super.onDetachedFromWindow();
    }
    private void fill(){
        time.setText(DateFormat.getTimeFormat(getContext()).format(new Date()));
        if(!count)return;
        int n=0;
        for(StatusBarNotification s:NoticeService.list())if(s.isClearable()&&NoticeService.important(look.prefs,s))n++;
        waiting.setText(n==0?"":n+" important");
    }
}
