package app.quiet.home;

import android.app.AlertDialog;
import android.graphics.*;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

public class HomeActivity extends QuietActivity {
    private int page=0;
    private LinearLayout body;
    private EditText search;
    private float downX,downY;
    private boolean tracking;
    private boolean listAtTop;
    private ScrollView appScroll;
    private String query="";

    @Override public void onCreate(Bundle b){super.onCreate(b);render();}
    @Override protected void onNewIntent(android.content.Intent i){super.onNewIntent(i);page=0;query="";loadEntries();render();}
    @Override protected void onRestart(){super.onRestart();loadEntries();render();}
    @Override public void onBackPressed(){if(page==1){switchPage(0);}else if(!query.isEmpty()){query="";render();}}

    private void render(){
        LinearLayout root=page();root.setFocusableInTouchMode(true);
        search=new EditText(this);
        search.setSingleLine(true);search.setHint("Search apps");search.setHintTextColor(SUB);
        search.setTextColor(TEXT);search.setTextSize(18);search.setText(query);
        search.setPadding(0,0,0,0);search.setBackgroundColor(BG);
        root.addView(search,-1,dp(48));rule(root);
        body=column();root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        fillBody();
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int b,int c){query=s.toString();fillBody();}
            public void afterTextChanged(Editable e){}
        });
    }
    private void switchPage(int next){
        if(next==page)return;
        if(search!=null)((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(),0);
        page=next;query="";render();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
            downX=e.getX();downY=e.getY();tracking=true;
            listAtTop=appScroll==null||appScroll.getScrollY()==0;
        }
        if(e.getActionMasked()==MotionEvent.ACTION_UP&&tracking){
            tracking=false;float dx=e.getX()-downX,dy=e.getY()-downY;
            if(query.trim().isEmpty()&&Math.abs(dy)>dp(75)&&Math.abs(dy)>Math.abs(dx)*1.7f
                    &&((dy<0&&page==0)||(dy>0&&page==1&&listAtTop))){
                MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);cancel.recycle();switchPage(dy<0?1:0);return true;
            }
        }
        return super.dispatchTouchEvent(e);
    }
    private void fillBody(){
        if(body==null)return;body.removeAllViews();appScroll=null;
        if(page==0&&query.trim().isEmpty()){overview();return;}
        ScrollView sc=new ScrollView(this);sc.setVerticalScrollBarEnabled(false);appScroll=sc;
        LinearLayout rows=column();sc.addView(rows);body.addView(sc,-1,-1);
        String q=query.trim().toLowerCase(Locale.ROOT);
        if(page==1&&q.isEmpty()){
            heading(rows,"Important");
            for(Entry e:entries)if(important().contains(e.key()))row(rows,e);
            heading(rows,"All apps");
            for(Entry e:entries)if(!important().contains(e.key()))row(rows,e);
        }else{
            int count=0;
            for(Entry e:entries)if(e.title().toLowerCase(Locale.ROOT).contains(q)){row(rows,e);count++;}
            if(count==0)rows.addView(label("No matching apps",17,SUB),-1,dp(56));
        }
    }
    private void heading(LinearLayout l,String s){
        TextView t=label(s,15,SUB);t.setGravity(Gravity.BOTTOM);t.setPadding(0,0,0,dp(8));
        l.addView(t,-1,dp(48));
    }
    private void row(LinearLayout l,Entry e){
        TextView t=label(e.title(),20,TEXT);t.setMinHeight(dp(rowHeight()));t.setPadding(0,dp(8),0,dp(8));
        t.setOnClickListener(v->open(e));l.addView(t,-1,-2);rule(l);
    }
    private void overview(){
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.setVerticalScrollBarEnabled(false);
        LinearLayout content=column();sc.addView(content);body.addView(sc,-1,-1);
        LocalDate today=LocalDate.now();
        TextView year=label(today.getYear()+"  ·  "+today.getDayOfYear()+" / "+today.lengthOfYear()+" days",16,TEXT);
        content.addView(year,-1,dp(48));
        if(prefs.getBoolean("showDots",true)){
            DotView dots=new DotView();content.addView(dots,-1,dp(92));
        }
        TextView count=label(countdown(),30,TEXT);count.setTypeface(prefs.getBoolean("mediumWeight",false)?
            android.graphics.Typeface.create("sans-serif-medium",0):TypefaceHolder.LIGHT);
        count.setPadding(0,dp(18),0,0);content.addView(count,-1,dp(72));
        TextView hint=label(prefs.getString("date","").isEmpty()?"Set a date in Quiet Home":"Countdown",13,SUB);content.addView(hint,-1,dp(24));
        content.addView(new View(this),new LinearLayout.LayoutParams(1,0,1));
        if(prefs.getBoolean("showShortcuts",true)){
        rule(content);
        LinearLayout dock=new LinearLayout(this);
        content.addView(dock,-1,dp(88));
        String[] kinds={"Camera","Phone","Messages","Calendar"};
        for(int i=0;i<4;i++){
            Entry e=shortcut(i,kinds[i]);
            LinearLayout item=column();item.setGravity(Gravity.CENTER);
            final String kind=kinds[i];item.addView(new Glyph(kind),dp(iconSize()),dp(iconSize()));
            TextView name=label(e==null?kind:e.name,12,SUB);name.setGravity(Gravity.CENTER);
            name.setSingleLine(true);item.addView(name,-1,dp(24));
            item.setContentDescription(e==null?kind+" unavailable":e.title());
            item.setOnClickListener(v->{if(e!=null)open(e);else new AlertDialog.Builder(this)
                .setMessage("Choose this shortcut in Quiet Home.").setPositiveButton("OK",null).show();});
            dock.addView(item,new LinearLayout.LayoutParams(0,-1,1));
        }
        }
        TextView swipe=label("Swipe up for apps",13,SUB);content.addView(swipe,-1,dp(30));
    }
    static class TypefaceHolder {static final android.graphics.Typeface LIGHT=android.graphics.Typeface.create("sans-serif-light",0);}
    private String countdown(){
        try{
            String s=prefs.getString("date","");
            if(s.isEmpty())return "No date set";
            long n=Math.max(0,ChronoUnit.DAYS.between(LocalDate.now(),LocalDate.parse(s)));
            return "You have "+n+(n==1?" day left":" days left");
        }catch(Exception e){return "No date set";}
    }
    private Entry shortcut(int i,String kind){
        String key=prefs.getString("shortcut"+i,"");if(!key.isEmpty())return find(key);
        for(Entry e:entries)if(e.name.equalsIgnoreCase(kind))return e;
        for(Entry e:entries)if(e.name.toLowerCase(Locale.ROOT).contains(kind.toLowerCase(Locale.ROOT)))return e;
        return null;
    }
    private class DotView extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        DotView(){super(HomeActivity.this);setContentDescription("Year progress");}
        protected void onDraw(Canvas c){
            int n=LocalDate.now().lengthOfYear(),day=LocalDate.now().getDayOfYear();
            int cols=37,rows=(n+cols-1)/cols;
            float step=Math.min(getWidth()/(float)cols,getHeight()/(float)rows);
            for(int i=0;i<n;i++){p.setColor(i<day?TEXT:0xff505452);
                c.drawCircle((getWidth()-cols*step)/2+(i%cols+.5f)*step,(i/cols+.5f)*step,step*.17f,p);}
        }
    }
    private class Glyph extends View{
        final String kind;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(String k){super(HomeActivity.this);kind=k;}
        protected void onDraw(Canvas c){
            c.save();c.scale(getWidth()/26f,getHeight()/26f);p.setColor(TEXT);p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            if(kind.equals("Camera")){c.drawRoundRect(2,7,24,22,3,3,p);c.drawCircle(13,14.5f,4,p);path(c,7,7,10,3,16,3,19,7);}
            else if(kind.equals("Phone")){path(c,5,3,2,7,5,15,12,22,19,24,24,19,19,15,15,18,8,11,11,7,7,3,5,3);}
            else if(kind.equals("Messages")){c.drawRoundRect(2,3,24,19,4,4,p);path(c,8,19,7,24,14,19);}
            else {c.drawRoundRect(3,5,23,23,3,3,p);path(c,3,11,23,11);path(c,8,2,8,7);path(c,18,2,18,7);}
            c.restore();
        }
        void path(Canvas c,float... a){Path path=new Path();path.moveTo(a[0],a[1]);for(int i=2;i<a.length;i+=2)path.lineTo(a[i],a[i+1]);c.drawPath(path,p);}
    }
}
