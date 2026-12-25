package app.quiet.home;

import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import app.quiet.home.Apps.Entry;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

public class HomeActivity extends QuietActivity {
    private int page=0;
    private FrameLayout body;
    private ScrollView overview;
    private ListView list;
    private final Rows rows=new Rows();
    private EditText search;
    private GestureDetector taps;
    private float downX,downY,hidden=1;
    private boolean maySlide,sliding;
    private VelocityTracker speed;
    private ValueAnimator motion;
    private String query="";
    private LocalDate shownDay;
    private List<Entry> shown;
    private final Runnable refill=()->{fillOverview();fillList();};
    // Changed settings and new or removed apps show at once, also behind another screen, so returning needs no work.
    private final Runnable changed=()->{body.removeCallbacks(refill);body.post(refill);};
    private final SharedPreferences.OnSharedPreferenceChangeListener settings=(p,key)->changed.run();
    private final BroadcastReceiver clock=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){newDay();}};

    @Override public void onCreate(Bundle b){
        super.onCreate(b);render();
        Apps.watch(changed);prefs.registerOnSharedPreferenceChangeListener(settings);
    }
    @Override protected void onDestroy(){
        Apps.unwatch(changed);prefs.unregisterOnSharedPreferenceChangeListener(settings);super.onDestroy();
    }
    @Override protected void onStart(){
        super.onStart();
        IntentFilter f=new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(clock,f);PlainWallpaper.newDay(getApplicationContext());newDay();
        // A new profile or becoming the home app also changes the list, and Android sends no message about either.
        if(apps()!=shown)refill.run();
    }
    @Override protected void onResume(){
        super.onResume();
        // Not in onStart: behind an app that lets it show through, Home never stops.
        if(launched){launched=false;reset();}
    }
    @Override protected void onStop(){unregisterReceiver(clock);super.onStop();}
    private void newDay(){if(!LocalDate.now().equals(shownDay))fillOverview();}
    @Override protected void onNewIntent(Intent i){
        super.onNewIntent(i);ownPull.shut();if(dialog!=null)dialog.dismiss();
        // Pressing Home while the list is open slides it away; coming from another app starts on the overview.
        if(hasWindowFocus())slide(false,0);else reset();
    }
    @Override public void onBackPressed(){
        if(ownPull.shut())return;
        if(!query.isEmpty())search.setText("");else if(page==1)slide(false,0);
    }
    /** The overview, with nothing typed. */
    private void reset(){
        if(motion!=null)motion.cancel();
        page=0;search.setText("");search.clearFocus();overview.scrollTo(0,0);place(1);
    }

    private void render(){
        LinearLayout root=column();root.setBackgroundColor(BG);root.setFocusableInTouchMode(true);
        LinearLayout top=page();top.setPadding(dp(24),top.getPaddingTop(),dp(24),0);root.addView(top,-1,-2);
        LinearLayout bar=look.line();bar.addView(new Glyph("Search",SUB),dp(18),dp(18));
        search=new EditText(this);
        search.setSingleLine(true);search.setHint("Search apps");search.setHintTextColor(SUB);
        search.setTextColor(TEXT);search.setTextSize(16*prefs.getFloat("fontScale",1f));
        search.setPadding(dp(12),0,0,0);search.setBackgroundColor(BG);
        // The keyboard must not "correct" the name of an app, least of all on the way to opening it.
        search.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_GO|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.setOnEditorActionListener((v,id,key)->{
            if(rows.first!=null&&!query.isEmpty()&&(key==null||key.getAction()==KeyEvent.ACTION_DOWN))open(rows.first);
            return true;
        });
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int b,int c){
                String q=Search.plain(s.toString());if(q.equals(query))return;
                query=q;fillList();toTop();place(query.isEmpty()&&page==0?1:0);
            }
            public void afterTextChanged(Editable e){}
        });
        bar.addView(search,new LinearLayout.LayoutParams(0,-1,1));top.addView(bar,-1,dp(48));rule(top);

        overview=new ScrollView(this);overview.setFillViewport(true);overview.setVerticalScrollBarEnabled(false);overview.setOverScrollMode(View.OVER_SCROLL_NEVER);
        // With a keyboard Android would otherwise tint the whole page.
        root.setDefaultFocusHighlightEnabled(false);overview.setDefaultFocusHighlightEnabled(false);
        list=new ListView(this);list.setBackgroundColor(BG);list.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list.setDivider(new ColorDrawable(LINE));list.setDividerHeight(dp(1));
        // The letters to jump by sit in the margin, beside the names.
        list.setPadding(dp(24),0,dp(24),dp(16));list.setClipToPadding(false);
        list.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);list.setFastScrollEnabled(true);
        list.setAdapter(rows);
        // Scrolling before a slide has begun means the letters took this touch, which they do anywhere on the right edge.
        list.setOnScrollListener(new AbsListView.OnScrollListener(){
            @Override public void onScrollStateChanged(AbsListView l,int state){if(state==SCROLL_STATE_TOUCH_SCROLL)maySlide=false;}
            @Override public void onScroll(AbsListView l,int first,int seen,int all){}
        });
        list.setOnItemClickListener((l,v,i,id)->open((Entry)rows.getItem(i)));
        list.setOnItemLongClickListener((l,v,i,id)->{held();menu((Entry)rows.getItem(i));return true;});
        body=new FrameLayout(this);body.addView(overview,-1,-1);body.addView(list,-1,-1);
        body.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(b-t!=ob-ot)place(hidden);});
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        taps=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDoubleTap(MotionEvent e){return PanelService.lock();}
        });
        taps.setIsLongpressEnabled(false);
        setContentView(root);refill.run();place(1);
    }

    // ---- Moving between the two pages ----

    private View current(){return page==0?overview:list;}
    /** Where the app list is: 0 fills the screen, 1 is out of sight below it. */
    private void place(float h){
        hidden=Math.max(0,Math.min(1,h));
        // Next time it opens at the top again.
        if(hidden==1&&list.getVisibility()==View.VISIBLE)toTop();
        list.setTranslationY(hidden*body.getHeight());list.setVisibility(hidden<1?View.VISIBLE:View.INVISIBLE);
        overview.setAlpha(Math.max(0,hidden*2-1));overview.setVisibility(hidden>0?View.VISIBLE:View.INVISIBLE);
    }
    /** With a keyboard the list starts at the first app, not at the heading above it; the extra room brings the heading back. */
    private void toTop(){list.setSelectionFromTop(0,dp(200));}
    private void slide(boolean open,float velocity){
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(),0);
        if(motion!=null)motion.cancel();
        float from=hidden;search.setText("");search.clearFocus();place(from);
        page=open?1:0;
        float to=open?0:1,distance=Math.abs(to-hidden)*body.getHeight();
        long time=Math.round(Math.min(260,Math.max(120,1800*distance/Math.max(1,Math.abs(velocity)))));
        motion=ValueAnimator.ofFloat(hidden,to).setDuration(reduceMotion()?0:time);
        motion.setInterpolator(new DecelerateInterpolator(1.8f));
        motion.addUpdateListener(a->place((float)a.getAnimatedValue()));motion.start();
    }
    @Override void held(){super.held();maySlide=false;}
    @Override boolean pullsFrom(MotionEvent e){
        return super.pullsFrom(e)||page==0&&query.isEmpty()&&!overview.canScrollVertically(-1);
    }
    // The list follows the finger up from the overview, and back down once it is scrolled to its top.
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN){
            downX=e.getX();downY=e.getY();sliding=false;
            maySlide=!ownPull.isOpen()&&query.isEmpty()&&!super.pullsFrom(e)&&!current().canScrollVertically(page==0?1:-1);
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

    // ---- The app list ----

    private void fillList(){
        rows.clear();shown=apps();
        Set<String> important=chosen("important"),out=chosen("hiddenApps");
        if(query.isEmpty()){
            // Only the apps you need are bright; everything else recedes.
            rows.add("Important","Important");
            for(Entry e:shown)if(important.contains(e.key)&&!out.contains(e.key))rows.add(e,null);
            rows.add("All apps",null);
            for(Entry e:shown)if(!important.contains(e.key)&&!out.contains(e.key)){
                rows.add(e,!e.plain.isEmpty()&&Character.isLetter(e.plain.codePointAt(0))?e.plain.substring(0,e.plain.offsetByCodePoints(0,1)).toUpperCase():"#");
            }
        }else{
            // The best fit comes first, since Enter opens it. An app hidden from the list is still found here.
            TreeMap<Integer,List<Entry>> found=new TreeMap<>();
            for(Entry e:shown){
                int fit=Search.rank(e.plain,query);
                if(fit>=0)found.computeIfAbsent(fit*2+(important.contains(e.key)?0:1),k->new ArrayList<>()).add(e);
            }
            for(List<Entry> same:found.values())for(Entry e:same)rows.add(e,null);
            if(found.isEmpty())rows.add("No matching apps",null);
        }
        rows.notifyDataSetChanged();
    }
    /** Headings are text, the rest are apps. Letters mark where each part begins, for jumping through a long list. */
    private class Rows extends BaseAdapter implements SectionIndexer {
        private final List<Object> rows=new ArrayList<>();
        private final List<String> letters=new ArrayList<>();
        private final List<Integer> starts=new ArrayList<>();
        Entry first;
        void clear(){rows.clear();letters.clear();starts.clear();first=null;}
        void add(Object row,String letter){
            if(letter!=null&&(letters.isEmpty()||!letters.get(letters.size()-1).equals(letter))){letters.add(letter);starts.add(rows.size());}
            if(first==null&&row instanceof Entry)first=(Entry)row;
            rows.add(row);
        }
        @Override public int getCount(){return rows.size();}
        @Override public Object getItem(int i){return rows.get(i);}
        @Override public long getItemId(int i){return i;}
        @Override public boolean areAllItemsEnabled(){return false;}
        @Override public boolean isEnabled(int i){return rows.get(i) instanceof Entry;}
        @Override public int getViewTypeCount(){return 2;}
        @Override public int getItemViewType(int i){return isEnabled(i)?1:0;}
        @Override public View getView(int i,View old,ViewGroup parent){
            boolean app=isEnabled(i);TextView t=(TextView)old;
            if(t==null){
                t=label("",app?20:15,SUB);t.setMinHeight(dp(app?rowHeight():48));t.setPadding(0,app?dp(8):0,0,dp(8));
                if(!app)t.setGravity(Gravity.BOTTOM);
            }
            if(!app){t.setText((String)rows.get(i));return t;}
            Entry e=(Entry)rows.get(i);t.setText(e.title());
            t.setTextColor(!query.isEmpty()||chosen("important").contains(e.key)?TEXT:SUB);
            return t;
        }
        @Override public Object[] getSections(){return letters.toArray();}
        @Override public int getPositionForSection(int s){return starts.isEmpty()?0:starts.get(Math.min(s,starts.size()-1));}
        @Override public int getSectionForPosition(int i){int s=Collections.binarySearch(starts,i);return s>=0?s:Math.max(0,-s-2);}
    }
    /** What holding an app offers: its own shortcuts first, then what Quiet Home and the phone can do with it. */
    private void menu(Entry e){
        List<String> names=new ArrayList<>();List<Runnable> does=new ArrayList<>();
        LauncherApps phone=getSystemService(LauncherApps.class);String pkg=e.component.getPackageName();
        if(e.shortcut==null)for(ShortcutInfo s:Apps.offers(e)){
            String label=String.valueOf(s.getShortLabel());names.add(label);does.add(()->open(e,s.getId(),label));
        }
        boolean important=chosen("important").contains(e.key),out=chosen("hiddenApps").contains(e.key);
        names.add(important?"Remove from Important":"Add to Important");
        does.add(()->confirm(important?"Remove "+e.title()+" from Important?":"Add "+e.title()+" to Important?",
            important?"It moves to All apps.":"It opens at once, and its notifications come first.",()->mark("important",e,!important)));
        names.add(out?"Show in the list":"Hide from the list");
        does.add(()->confirm(out?"Show "+e.title()+" in the list?":"Hide "+e.title()+"?",
            out?"It comes back where it was.":"It leaves the list. Search still finds it.",()->mark("hiddenApps",e,!out)));
        if(e.shortcut!=null){names.add("Remove");does.add(()->confirm("Remove "+e.title()+"?","The app it belongs to stays.",()->Apps.remove(e)));}
        else{
            names.add("App info");does.add(()->phone.startAppDetailsActivity(e.component,e.user,null,null));
            boolean own=false;
            try{own=(phone.getApplicationInfo(pkg,0,e.user).flags&ApplicationInfo.FLAG_SYSTEM)==0;}catch(PackageManager.NameNotFoundException ignored){}
            // Apps that came with the phone cannot be uninstalled. Android asks before it removes any other.
            if(own){names.add("Uninstall");does.add(()->startActivity(new Intent(Intent.ACTION_DELETE,Uri.fromParts("package",pkg,null)).putExtra(Intent.EXTRA_USER,e.user)));}
        }
        dialog=new AlertDialog.Builder(this).setTitle(e.title()).setItems(names.toArray(new String[0]),(d,i)->{
            try{does.get(i).run();}catch(RuntimeException gone){Toast.makeText(this,"App unavailable",Toast.LENGTH_SHORT).show();}
        }).show();
    }
    private void mark(String set,Entry e,boolean on){
        Set<String> keys=new HashSet<>(chosen(set));if(on)keys.add(e.key);else keys.remove(e.key);
        prefs.edit().putStringSet(set,keys).apply();
    }

    // ---- The overview ----

    private void fillOverview(){
        LinearLayout content=column();content.setPadding(dp(24),0,dp(24),dp(16));
        LocalDate today=shownDay=LocalDate.now();
        LinearLayout day=look.line();day.setPadding(0,dp(8),0,dp(8));
        day.addView(label(today.format(DateTimeFormatter.ofPattern("EEEE d MMM",Locale.getDefault())),16,TEXT),new LinearLayout.LayoutParams(0,-2,1));
        day.addView(label(today.getDayOfYear()+" / "+today.lengthOfYear(),14,SUB));
        content.addView(day,-1,dp(56));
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
            LinearLayout dock=new LinearLayout(this);content.addView(dock,-1,dp(88));
            for(int i=0;i<4;i++)dock.addView(dockItem(i),new LinearLayout.LayoutParams(0,-1,1));
        }
        TextView swipe=label("Swipe up for apps",13,SUB);swipe.setOnClickListener(v->slide(true,0));content.addView(swipe,-1,dp(48));
        // An empty part of Home: hold it for the controls, tap it twice to lock the screen.
        content.setOnLongClickListener(v->{held();if(controls()!=null)launch(controls(),null);return true;});
        content.setOnTouchListener((v,e)->{taps.onTouchEvent(e);return false;});
        overview.removeAllViews();overview.addView(content);
    }
    private View dockItem(int slot){
        Entry e=shortcut(slot);
        LinearLayout item=column();item.setGravity(Gravity.CENTER);
        item.addView(new Glyph(e==null?"+":sign(e,slot),TEXT),dp(iconSize()),dp(iconSize()));
        TextView name=label(e==null?"Choose":e.name,11,SUB);name.setGravity(Gravity.CENTER);
        name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);item.addView(name,-1,dp(24));
        item.setContentDescription(e==null?"Choose shortcut "+(slot+1):e.title());
        item.setOnClickListener(v->{if(e!=null)open(e);else pickShortcut(slot,()->{});});
        item.setOnLongClickListener(v->{held();pickShortcut(slot,()->{});return true;});
        return item;
    }
    private LocalDate date(LocalDate today){
        // A date that has passed counts as not chosen, as it does in the controls.
        try{LocalDate d=LocalDate.parse(prefs.getString("date",""));return d.isBefore(today)?null:d;}catch(Exception e){return null;}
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
            else if(kind.equals("Calendar")){c.drawRoundRect(3,5,23,23,3,3,p);path(c,3,11,23,11);path(c,8,2,8,7);path(c,18,2,18,7);}
            else{
                // Any other app: its first letter, in the same thin line.
                c.drawRoundRect(3,3,23,23,3,3,p);p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(13);
                c.drawText(kind,13,13-(p.ascent()+p.descent())/2,p);
            }
            c.restore();
        }
        void path(Canvas c,float... a){Path path=new Path();path.moveTo(a[0],a[1]);for(int i=2;i<a.length;i+=2)path.lineTo(a[i],a[i+1]);c.drawPath(path,p);}
    }
}
