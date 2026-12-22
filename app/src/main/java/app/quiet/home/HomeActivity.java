package app.quiet.home;

import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.*;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

public class HomeActivity extends QuietActivity {
    private int page=0;
    private FrameLayout body;
    private ScrollView overview,list;
    private EditText search;
    private float downX,downY,hidden=1;
    private boolean maySlide,sliding;
    private VelocityTracker speed;
    private ValueAnimator motion;
    private String query="";
    private LocalDate shownDay;
    private final BroadcastReceiver clock=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            // Only the overview shows dates; leave an open list or search alone.
            if(page==0&&query.trim().isEmpty()&&!LocalDate.now().equals(shownDay))fillBody();
        }
    };

    @Override protected void onStart(){
        super.onStart();
        IntentFilter f=new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(clock,f);PlainWallpaper.newDay(getApplicationContext());
    }
    @Override protected void onStop(){unregisterReceiver(clock);super.onStop();}
    @Override public void onCreate(Bundle b){super.onCreate(b);render();}
    @Override protected void onNewIntent(android.content.Intent i){super.onNewIntent(i);loadEntries();
        // Pressing Home while the list is open slides it away; coming from another app starts on the overview.
        if(page==1&&query.isEmpty()&&hasWindowFocus())slide(false,0);else{page=0;query="";render();}
    }
    @Override protected void onRestart(){
        super.onRestart();
        int y=current().getScrollY();loadEntries();render();
        // Going back from the pause keeps your place in the list.
        ScrollView sc=current();sc.post(()->sc.scrollTo(0,y));
    }
    @Override public void onBackPressed(){if(ownPull.shut())return;if(page==1&&query.isEmpty())slide(false,0);else if(!query.isEmpty()){query="";render();}}

    private void render(){
        LinearLayout root=page();root.setFocusableInTouchMode(true);
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(new Glyph("Search",SUB),dp(18),dp(18));
        search=new EditText(this);
        search.setSingleLine(true);search.setHint("Search apps");search.setHintTextColor(SUB);
        search.setTextColor(TEXT);search.setTextSize(16*prefs.getFloat("fontScale",1f));search.setText(query);
        search.setPadding(dp(12),0,0,0);search.setBackgroundColor(BG);
        bar.addView(search,new LinearLayout.LayoutParams(0,-1,1));
        root.addView(bar,-1,dp(48));rule(root);
        body=new FrameLayout(this);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        fillBody();
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int b,int c){query=s.toString();fillBody();}
            public void afterTextChanged(Editable e){}
        });
    }
    private ScrollView current(){return page==0?overview:list;}
    /** Where the app list is: 0 fills the screen, 1 is out of sight below it. */
    private void place(float h){
        hidden=Math.max(0,Math.min(1,h));
        list.setTranslationY(hidden*body.getHeight());list.setVisibility(hidden<1?View.VISIBLE:View.INVISIBLE);
        overview.setAlpha(Math.max(0,hidden*2-1));overview.setVisibility(hidden>0?View.VISIBLE:View.INVISIBLE);
    }
    private void slide(boolean open,float velocity){
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(),0);
        search.clearFocus();
        if(!query.isEmpty())search.setText("");
        page=open?1:0;if(motion!=null)motion.cancel();
        float to=open?0:1,distance=Math.abs(to-hidden)*body.getHeight();
        long time=Math.round(Math.min(260,Math.max(120,1800*distance/Math.max(1,Math.abs(velocity)))));
        motion=ValueAnimator.ofFloat(hidden,to).setDuration(reduceMotion()?0:time);
        motion.setInterpolator(new DecelerateInterpolator(1.8f));
        motion.addUpdateListener(a->place((float)a.getAnimatedValue()));motion.start();
    }
    @Override boolean pullsFrom(MotionEvent e){
        return super.pullsFrom(e)||page==0&&query.trim().isEmpty()&&!overview.canScrollVertically(-1);
    }
    // The list follows the finger up from the overview, and back down once it is scrolled to its top.
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN){
            downX=e.getX();downY=e.getY();sliding=false;
            maySlide=!ownPull.isOpen()&&query.trim().isEmpty()&&!super.pullsFrom(e)&&!current().canScrollVertically(page==0?1:-1);
            if(speed!=null)speed.recycle();speed=VelocityTracker.obtain();
        }
        if(speed!=null)speed.addMovement(e);
        float dx=e.getX()-downX,dy=e.getY()-downY;
        if(maySlide&&!sliding&&a==MotionEvent.ACTION_MOVE&&Math.hypot(dx,dy)>ViewConfiguration.get(this).getScaledTouchSlop()){
            maySlide=Math.abs(dy)>Math.abs(dx)&&dy<0==(page==0);
            if(maySlide){sliding=true;if(motion!=null)motion.cancel();cancelTouch(e);}
        }
        if(!sliding)return super.dispatchTouchEvent(e);
        if(a==MotionEvent.ACTION_MOVE)place((page==0?1:0)+dy/body.getHeight());
        if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){
            sliding=false;speed.computeCurrentVelocity(1000);float v=speed.getYVelocity(),flick=dp(400);
            // A flick decides; otherwise a fifth of the screen is enough.
            boolean open=a==MotionEvent.ACTION_CANCEL?page==1:v<-flick||v<flick&&(page==0?hidden<.8f:hidden<.2f);
            slide(open,v);
        }
        return true;
    }
    private void fillBody(){
        if(body==null)return;body.removeAllViews();
        String q=query.trim().toLowerCase(Locale.ROOT);
        ScrollView sc=new ScrollView(this);sc.setVerticalScrollBarEnabled(false);sc.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout rows=column();sc.addView(rows);
        if(q.isEmpty()){
            list=sc;list.setBackgroundColor(BG);overview();body.addView(overview,-1,-1);body.addView(list,-1,-1);
            place(page==0?1:0);if(body.getHeight()==0)body.post(()->place(page==0?1:0));
            // Only the apps you need are bright; everything else recedes.
            heading(rows,"Important");
            for(Entry e:entries)if(important().contains(e.key()))row(rows,e,TEXT);
            heading(rows,"All apps");
            for(Entry e:entries)if(!important().contains(e.key()))row(rows,e,SUB);
        }else{
            body.addView(sc,-1,-1);
            int count=0;
            for(Entry e:entries)if(e.title().toLowerCase(Locale.ROOT).contains(q)){row(rows,e,TEXT);count++;}
            if(count==0)rows.addView(label("No matching apps",17,SUB),-1,dp(56));
        }
    }
    private void heading(LinearLayout l,String s){
        TextView t=label(s,15,SUB);t.setGravity(Gravity.BOTTOM);t.setPadding(0,0,0,dp(8));
        l.addView(t,-1,dp(48));
    }
    private void row(LinearLayout l,Entry e,int color){
        TextView t=label(e.title(),20,color);t.setMinHeight(dp(rowHeight()));t.setPadding(0,dp(8),0,dp(8));
        t.setOnClickListener(v->open(e));l.addView(t,-1,-2);rule(l);
    }
    private void overview(){
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.setVerticalScrollBarEnabled(false);sc.setOverScrollMode(View.OVER_SCROLL_NEVER);overview=sc;
        LinearLayout content=column();sc.addView(content);
        LocalDate today=shownDay=LocalDate.now();
        LinearLayout year=new LinearLayout(this);year.setGravity(Gravity.CENTER_VERTICAL);
        year.addView(label(String.valueOf(today.getYear()),16,TEXT),new LinearLayout.LayoutParams(0,-2,1));
        year.addView(label(today.getDayOfYear()+" / "+today.lengthOfYear(),14,SUB));
        content.addView(year,-1,dp(56));
        if(prefs.getBoolean("showDots",true))content.addView(new DotView(today),-1,-2);
        // Without a chosen date the countdown runs to the end of the year, matching the unlit dots.
        LocalDate date=date(today),end=date==null?LocalDate.of(today.getYear(),12,31):date;
        long n=ChronoUnit.DAYS.between(today,end);
        TextView have=label("You have",16,SUB);have.setPadding(0,dp(28),0,0);content.addView(have,-1,-2);
        content.addView(title(n+(n==1?" day left":" days left"),40),-1,-2);
        TextView until=label(date==null?"in "+today.getYear():"until "+date.format(DateTimeFormatter.ofPattern("d MMMM yyyy",Locale.getDefault())),16,SUB);
        until.setPadding(0,0,0,dp(24));content.addView(until,-1,-2);
        content.addView(new View(this),new LinearLayout.LayoutParams(1,0,1));
        if(prefs.getBoolean("showShortcuts",true)){
        rule(content);
        LinearLayout dock=new LinearLayout(this);
        content.addView(dock,-1,dp(88));
        String[] kinds={"Camera","Phone","Messages","Calendar"};
        for(int i=0;i<4;i++){
            Entry e=shortcut(i,kinds[i]);
            LinearLayout item=column();item.setGravity(Gravity.CENTER);
            final String kind=kinds[i];item.addView(new Glyph(kind,TEXT),dp(iconSize()),dp(iconSize()));
            TextView name=label(e==null?kind:e.name,11,SUB);name.setGravity(Gravity.CENTER);
            name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);item.addView(name,-1,dp(24));
            item.setContentDescription(e==null?kind+" unavailable":e.title());
            item.setOnClickListener(v->{if(e!=null)open(e);else new AlertDialog.Builder(this)
                .setMessage("Choose this shortcut in Quiet Home.").setPositiveButton("OK",null).show();});
            dock.addView(item,new LinearLayout.LayoutParams(0,-1,1));
        }
        }
        TextView swipe=label("Swipe up for apps",13,SUB);swipe.setOnClickListener(v->slide(true,0));content.addView(swipe,-1,dp(48));
    }
    private LocalDate date(LocalDate today){
        // A date that has passed counts as not chosen, as it does in the controls.
        try{LocalDate d=LocalDate.parse(prefs.getString("date",""));return d.isBefore(today)?null:d;}catch(Exception e){return null;}
    }
    private Entry shortcut(int i,String kind){
        String key=prefs.getString("shortcut"+i,"");if(!key.isEmpty())return find(key);
        for(Entry e:entries)if(e.name.equalsIgnoreCase(kind))return e;
        for(Entry e:entries)if(e.name.toLowerCase(Locale.ROOT).contains(kind.toLowerCase(Locale.ROOT)))return e;
        return null;
    }
    private class DotView extends View{
        static final int COLS=25;
        static final float R=.2f;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final int days,day;
        float step;
        DotView(LocalDate d){
            super(HomeActivity.this);days=d.lengthOfYear();day=d.getDayOfYear();
            setContentDescription("Day "+day+" of "+days);
        }
        @Override protected void onMeasure(int w,int h){
            // Outer dots touch the text margins; the cap stops wide screens from growing huge dots.
            step=Math.min(MeasureSpec.getSize(w)/(COLS-1+2*R),dp(16));
            setMeasuredDimension(MeasureSpec.getSize(w),Math.round(((days-1)/COLS+2*R)*step));
        }
        @Override protected void onDraw(Canvas c){
            for(int i=0;i<days;i++){p.setColor(i<day?TEXT:DOT);
                c.drawCircle((i%COLS+R)*step,(i/COLS+R)*step,R*step,p);}
        }
    }
    private class Glyph extends View{
        final String kind;final int color;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(String k,int color){super(HomeActivity.this);kind=k;this.color=color;}
        protected void onDraw(Canvas c){
            c.save();c.scale(getWidth()/26f,getHeight()/26f);p.setColor(color);p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            if(kind.equals("Search")){c.drawCircle(11,11,8,p);path(c,17,17,23,23);}
            else if(kind.equals("Camera")){c.drawRoundRect(2,7,24,22,3,3,p);c.drawCircle(13,14.5f,4,p);path(c,7,7,10,3,16,3,19,7);}
            else if(kind.equals("Phone")){path(c,5,3,2,7,5,15,12,22,19,24,24,19,19,15,15,18,8,11,11,7,7,3,5,3);}
            else if(kind.equals("Messages")){c.drawRoundRect(2,3,24,19,4,4,p);path(c,8,19,7,24,14,19);}
            else {c.drawRoundRect(3,5,23,23,3,3,p);path(c,3,11,23,11);path(c,8,2,8,7);path(c,18,2,18,7);}
            c.restore();
        }
        void path(Canvas c,float... a){Path path=new Path();path.moveTo(a[0],a[1]);for(int i=2;i<a.length;i+=2)path.lineTo(a[i],a[i+1]);c.drawPath(path,p);}
    }
}
