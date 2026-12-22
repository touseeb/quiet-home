package app.quiet.home;

import android.app.AlertDialog;
import android.content.Intent;
import android.provider.Settings;
import android.widget.TextView;
import android.widget.Toast;

public class RecoveryActivity extends QuietActivity {
    @Override public void onCreate(android.os.Bundle b){super.onCreate(b);render();}
    private void render(){
        android.widget.ScrollView sc=new android.widget.ScrollView(this);sc.setFillViewport(true);
        android.widget.LinearLayout p=page();sc.addView(p);setContentView(sc);
        TextView back=label("←  Quiet Home",16,SUB);back.setOnClickListener(v->finish());p.addView(back,-1,dp(48));
        p.addView(label("Backup & restore",30,TEXT),-1,dp(60));
        p.addView(label("Previous home app · "+BackupStore.homeName(this)+"\n\nA local snapshot of Quiet Home settings is saved on first launch. Other apps and Android settings remain separate.\n",16,SUB),-1,-2);
        row(p,"Save current settings as snapshot",()->new AlertDialog.Builder(this)
            .setTitle("Replace saved snapshot?")
            .setMessage("This replaces the previous Quiet Home settings snapshot.")
            .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->
                Toast.makeText(this,BackupStore.save(this,prefs)?"Snapshot saved":"Could not save snapshot",Toast.LENGTH_SHORT).show()).show());
        row(p,"Restore snapshot",()->askRestore(false));
        row(p,"Restore and choose home app",()->askRestore(true));
        row(p,"Choose home app only",()->chooseHome());
    }
    private void row(android.widget.LinearLayout p,String s,Runnable action){
        TextView t=label(s,18,TEXT);t.setOnClickListener(v->action.run());t.setPadding(0,dp(8),0,dp(8));p.addView(t,-1,dp(56));rule(p);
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
