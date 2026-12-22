package app.quiet.home;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;

/** A drag down from the top edge that unrolls the panel under the finger. */
final class Pull {
    interface Host{void attach(Panel p);void detach(Panel p);}
    private final Context context;
    private final Host host;
    private final int slop;
    private Panel panel;
    private VelocityTracker speed;
    private float x,y;
    private boolean dragging;
    Pull(Context c,Host h){context=c;host=h;slop=ViewConfiguration.get(c).getScaledTouchSlop();}

    /** Follows one finger; true once the drag belongs to the panel. */
    boolean touch(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            x=e.getX();y=e.getY();dragging=false;
            if(speed!=null)speed.recycle();
            speed=VelocityTracker.obtain();
        }
        if(speed==null)return false;
        speed.addMovement(e);
        // On a quick flick Android's cancel can be the first event that shows any movement.
        if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_CANCEL){
            float down=e.getY()-y;
            if(!dragging&&down>slop&&down>Math.abs(e.getX()-x)){dragging=true;show();}
            if(dragging)panel.edge(e.getY());
        }
        boolean mine=dragging;
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
            speed.computeCurrentVelocity(1000);float v=speed.getYVelocity();
            speed.recycle();speed=null;dragging=false;
            // Android cancels the drag only to give it to its own panel, so the wish to open is clear.
            if(mine)panel.settle(action==MotionEvent.ACTION_CANCEL||Panel.opens(context,v,e.getY()),v);
        }
        return mine;
    }
    void show(){
        if(panel!=null)return;
        Panel p=new Panel(new Look(context),()->close());
        panel=p;host.attach(p);
    }
    boolean isOpen(){return panel!=null;}
    void open(){show();panel.settle(true,0);}
    /** Rolls the panel up; false when there was none. */
    boolean shut(){if(panel==null)return false;panel.settle(false,0);return true;}
    /** Takes the panel away at once. */
    void close(){if(panel!=null){Panel p=panel;panel=null;dragging=false;host.detach(p);}}
}
