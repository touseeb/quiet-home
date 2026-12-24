package app.quiet.home;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.view.Display;
import java.time.LocalDate;

/** The plain colour behind the app switcher, and the same with the year's dots on the lock screen. */
final class PlainWallpaper {
    static Bitmap picture(Context c,boolean dots){
        Look look=new Look(c);Point size=new Point();
        c.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY).getRealSize(size);
        int w=Math.min(size.x,size.y),h=Math.max(size.x,size.y);
        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(b);canvas.drawColor(look.BG);
        if(!dots)return b;
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        int n=LocalDate.now().lengthOfYear(),day=LocalDate.now().getDayOfYear(),cols=25,rows=(n+cols-1)/cols;
        // Fits between Android's large clock and its padlock. A phone maker's lock screen may differ.
        float step=Math.min(w*.44f/cols,h*.14f/rows),x=(w-(cols-1)*step)/2,y=h*.68f;
        for(int i=0;i<n;i++){p.setColor(i<day?look.TEXT:look.DOT);canvas.drawCircle(x+i%cols*step,y+i/cols*step,step*.17f,p);}
        return b;
    }
    /** Slow: call it off the main thread. */
    static synchronized boolean apply(Context c){
        try{
            WallpaperManager m=WallpaperManager.getInstance(c);
            BackupStore.wallpaperChanged(c,true);
            m.setBitmap(picture(c,false),null,false,WallpaperManager.FLAG_SYSTEM);
            return lock(c);
        }catch(Exception e){return false;}
    }
    private static boolean lock(Context c)throws java.io.IOException{
        WallpaperManager.getInstance(c).setBitmap(picture(c,true),null,false,WallpaperManager.FLAG_LOCK);
        BackupStore.wallpaperDay(c,LocalDate.now().toString());return true;
    }
    /** Lights the next dot once a day. */
    static void newDay(Context c){
        if(!BackupStore.wallpaperChanged(c)||LocalDate.now().toString().equals(BackupStore.wallpaperDay(c)))return;
        new Thread(()->{synchronized(PlainWallpaper.class){
            try{if(BackupStore.wallpaperChanged(c))lock(c);}catch(Exception ignored){}
        }}).start();
    }
    /** The picture you saved, or the phone's standard one if you skipped that. */
    static synchronized boolean restore(Context c){
        if(WallpaperBackup.exists(c))return WallpaperBackup.restore(c);
        try{
            WallpaperManager m=WallpaperManager.getInstance(c);m.clear(WallpaperManager.FLAG_SYSTEM);m.clear(WallpaperManager.FLAG_LOCK);
            BackupStore.wallpaperChanged(c,false);return true;
        }catch(Exception e){return false;}
    }
}
