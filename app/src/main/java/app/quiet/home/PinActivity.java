package app.quiet.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.LauncherApps;
import android.content.pm.LauncherApps.PinItemRequest;
import android.os.Bundle;
import android.widget.Toast;

/** Answers "Add to home screen" in other apps: the page or chat becomes a line in the app list. */
public class PinActivity extends Activity {
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        // Any app can open this screen; only a real request, which Android itself vouches for, gets a question.
        PinItemRequest ask=getSystemService(LauncherApps.class).getPinItemRequest(getIntent());
        if(ask==null||!ask.isValid()||ask.getRequestType()!=PinItemRequest.REQUEST_TYPE_SHORTCUT){finish();return;}
        new AlertDialog.Builder(new Look(this).context).setTitle("Add "+ask.getShortcutInfo().getShortLabel()+"?")
            .setMessage("It becomes a line in the app list. Hold it there to remove it.")
            .setNegativeButton("Cancel",null).setPositiveButton("Add",(d,w)->{
                boolean added=ask.isValid()&&ask.accept();if(added)Apps.reload();
                Toast.makeText(this,added?"Added to the app list":"It could not be added",Toast.LENGTH_SHORT).show();
            }).setOnDismissListener(d->finish()).show();
    }
}
