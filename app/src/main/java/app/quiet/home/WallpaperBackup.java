package app.quiet.home;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.BitmapFactory;
import android.net.Uri;
import java.io.*;

final class WallpaperBackup {
    private static File file(Context c){return new File(c.getFilesDir(),"original-lock-image");}
    static boolean exists(Context c){return file(c).isFile();}
    static boolean save(Context c,Uri uri){
        if(BackupStore.wallpaperChanged(c))return false;
        File temp=new File(c.getFilesDir(),"lock-image.tmp");
        try{
            try(InputStream in=c.getContentResolver().openInputStream(uri);
                OutputStream out=new FileOutputStream(temp)){
                if(in==null)throw new IOException("No image");
                byte[] buf=new byte[8192];int n;long total=0;
                while((n=in.read(buf))!=-1){
                    total+=n;if(total>32L*1024*1024)throw new IOException("Image too large");
                    out.write(buf,0,n);
                }
            }
            BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;
            BitmapFactory.decodeFile(temp.getAbsolutePath(),options);
            if(options.outWidth<=0||options.outHeight<=0)throw new IOException("Invalid image");
            if(!temp.renameTo(file(c)))throw new IOException("Cannot save");
            return true;
        }catch(Exception e){temp.delete();return false;}
    }
    static boolean restore(Context c){
        if(!exists(c))return false;
        try(InputStream in=new FileInputStream(file(c))){
            WallpaperManager.getInstance(c).setStream(in,null,true,WallpaperManager.FLAG_SYSTEM|WallpaperManager.FLAG_LOCK);
            BackupStore.wallpaperChanged(c,false);return true;
        }catch(Exception e){return false;}
    }
}
