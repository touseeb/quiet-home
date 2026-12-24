package app.quiet.home;

import android.app.AlertDialog;
import android.content.Intent;
import android.provider.Settings;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import org.json.JSONException;

public class RecoveryActivity extends QuietActivity {
    private static final int SAVE=1,OPEN=2;
    @Override public void onCreate(android.os.Bundle b){super.onCreate(b);render();}
    private void render(){
        android.widget.ScrollView sc=new android.widget.ScrollView(this);sc.setFillViewport(true);
        android.widget.LinearLayout p=page();sc.addView(p);setContentView(sc);
        TextView back=label("←  Quiet Home",16,SUB);back.setOnClickListener(v->finish());p.addView(back,-1,dp(48));
        p.addView(label("Backup & restore",30,TEXT),-1,dp(60));
        p.addView(label("Previous home app · "+BackupStore.homeName(this)+"\n\nA local snapshot of Quiet Home settings is saved on first launch. It is lost when Quiet Home is uninstalled; a file is not. Other apps and Android settings remain separate.\n",16,SUB),-1,-2);
        row(p,"Save current settings as snapshot",()->new AlertDialog.Builder(this)
            .setTitle("Replace saved snapshot?")
            .setMessage("This replaces the previous Quiet Home settings snapshot.")
            .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->
                Toast.makeText(this,BackupStore.save(this,prefs)?"Snapshot saved":"Could not save snapshot",Toast.LENGTH_SHORT).show()).show());
        row(p,"Restore snapshot",()->askRestore(false));
        row(p,"Restore and choose home app",()->askRestore(true));
        row(p,"Save settings to a file",()->file(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").putExtra(Intent.EXTRA_TITLE,"quiet-home-settings.json"),SAVE));
        row(p,"Restore settings from a file",()->file(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"),OPEN));
        row(p,"Choose home app only",()->chooseHome());
    }
    private void row(android.widget.LinearLayout p,String s,Runnable action){
        TextView t=label(s,18,TEXT);t.setOnClickListener(v->action.run());t.setPadding(0,dp(8),0,dp(8));p.addView(t,-1,dp(56));rule(p);
    }
    private void file(Intent i,int what){
        try{startActivityForResult(i.addCategory(Intent.CATEGORY_OPENABLE),what);}
        catch(RuntimeException e){Toast.makeText(this,"No file picker on this phone",Toast.LENGTH_SHORT).show();}
    }
    @Override protected void onActivityResult(int what,int result,Intent data){
        super.onActivityResult(what,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        if(what==SAVE){
            boolean saved=false;
            try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){out.write(BackupStore.write(prefs).getBytes(StandardCharsets.UTF_8));saved=true;}
            catch(IOException|JSONException|RuntimeException ignored){}
            Toast.makeText(this,saved?"Settings saved to the file":"The file could not be written",Toast.LENGTH_LONG).show();
        }
        if(what==OPEN)new AlertDialog.Builder(this).setTitle("Restore from this file?").setMessage("It replaces your current Quiet Home settings.")
            .setNegativeButton("Cancel",null).setPositiveButton("Restore",(d,w)->{
                boolean read=false;
                try(InputStream in=getContentResolver().openInputStream(data.getData())){
                    // A settings file is a few kilobytes; never load a film someone picked by mistake.
                    byte[] text=new byte[1<<20];int n,size=0;
                    while(size<text.length&&(n=in.read(text,size,text.length-size))>0)size+=n;
                    read=size<text.length&&BackupStore.read(prefs,new String(text,0,size,StandardCharsets.UTF_8));
                }catch(IOException|RuntimeException ignored){}
                Toast.makeText(this,read?"Quiet Home settings restored":"Not a Quiet Home settings file. Nothing changed.",Toast.LENGTH_LONG).show();
                if(read)finish();
            }).show();
    }
    private void askRestore(boolean choose){
        String message="Replace current Quiet Home settings with the saved snapshot?";
        if(BackupStore.wallpaperChanged(this))message+=" Your old background also comes back.";
        new AlertDialog.Builder(this).setTitle("Restore snapshot?").setMessage(message)
            .setNegativeButton("Cancel",null).setPositiveButton("Restore",(d,w)->{
                if(BackupStore.wallpaperChanged(this)&&!PlainWallpaper.restore(this)){
                    Toast.makeText(this,"The background could not be restored. Settings were left unchanged.",Toast.LENGTH_LONG).show();return;
                }
                if(!BackupStore.restore(this,prefs)){
                    Toast.makeText(this,"Snapshot could not be restored",Toast.LENGTH_LONG).show();return;
                }
                Toast.makeText(this,"Quiet Home settings restored",Toast.LENGTH_SHORT).show();
                if(choose)chooseHome();
                finish();
            }).show();
    }
    private void chooseHome(){
        try{startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));}
        catch(RuntimeException e){Toast.makeText(this,"Home settings unavailable",Toast.LENGTH_SHORT).show();}
    }
}
