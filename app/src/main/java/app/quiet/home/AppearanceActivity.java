package app.quiet.home;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;
import android.view.View;

public class AppearanceActivity extends QuietActivity {
    private LinearLayout content,preview;
    private int bg,fg,rows,icons;
    private float scale;
    private boolean medium,motion;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        bg=prefs.getInt("backgroundColor",0xff202224);fg=prefs.getInt("textColor",0xffe1e2de);
        rows=rowHeight();icons=iconSize();scale=prefs.getFloat("fontScale",1f);
        medium=prefs.getBoolean("mediumWeight",false);motion=reduceMotion();render();
    }
    private void render(){
        ScrollView sc=new ScrollView(this);content=page();sc.addView(content);setContentView(sc);
        TextView back=label("←  Quiet Home",16,SUB);back.setOnClickListener(v->finish());content.addView(back,-1,dp(48));
        content.addView(label("Appearance",32,TEXT),-1,dp(58));
        preview=column();preview.setPadding(dp(16),dp(12),dp(16),dp(12));content.addView(preview,-1,-2);updatePreview();
        item("Layout preset","Compact, balanced or spacious",()->choices("Layout preset",
            new String[]{"Compact","Balanced","Spacious"},i->{
                rows=new int[]{48,52,64}[i];icons=new int[]{20,26,32}[i];
                scale=new float[]{.9f,1f,1.15f}[i];render();
            }));
        item("Colors","Choose a palette or custom colors",()->palette());
        item("Text size",Math.round(scale*100)+"%",()->choices("Text size",
            new String[]{"Small","Standard","Large"},i->{scale=new float[]{.9f,1f,1.15f}[i];render();}));
        item("Text weight",medium?"Medium":"Regular",()->choices("Text weight",
            new String[]{"Regular","Medium"},i->{medium=i==1;render();}));
        item("List spacing",rows+" dp",()->choices("List spacing",
            new String[]{"Compact","Standard","Spacious"},i->{rows=new int[]{48,52,64}[i];render();}));
        item("Shortcut icon size",icons+" dp",()->choices("Icon size",
            new String[]{"Small","Standard","Large"},i->{icons=new int[]{20,26,32}[i];render();}));
        item("Reduce motion",motion?"On":"Off",()->choices("Reduce motion",
            new String[]{"On","Off"},i->{motion=i==0;render();}));
        TextView save=label("Review and save",18,BG);save.setBackgroundColor(TEXT);save.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams under=new LinearLayout.LayoutParams(-1,dp(56));under.topMargin=dp(24);content.addView(save,under);
        save.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Save appearance?")
            .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
                long r=prefs.getLong("appearanceRevision",0)+1;
                boolean light=Color.luminance(bg)>.5;
                prefs.edit().putInt("backgroundColor",bg).putInt("textColor",fg)
                    .putInt("rowHeight",rows).putInt("iconSize",icons).putFloat("fontScale",scale)
                    .putBoolean("mediumWeight",medium).putBoolean("reduceMotion",motion)
                    .putBoolean("lightTheme",light).putLong("appearanceRevision",r).commit();
                if(BackupStore.wallpaperChanged(this)){android.content.Context app=getApplicationContext();new Thread(()->PlainWallpaper.apply(app)).start();}
                finish();
            }).show());
    }
    private interface Choice {void pick(int i);}
    private void choices(String title,String[] options,Choice c){
        new AlertDialog.Builder(this).setTitle(title).setItems(options,(d,i)->c.pick(i))
            .setNegativeButton("Cancel",null).show();
    }
    private void palette(){
        choices("Colors",new String[]{"Charcoal","Paper","Midnight","Custom hex colors"},i->{
            if(i==3){customColors();return;}
            int[] backgrounds={0xff202224,0xfff0eee7,0xff18232e};
            int[] foregrounds={0xffe1e2de,0xff242824,0xffdce5eb};
            bg=backgrounds[i];fg=foregrounds[i];render();
        });
    }
    private void customColors(){
        LinearLayout fields=column();fields.setPadding(dp(20),0,dp(20),0);
        EditText b=new EditText(this),f=new EditText(this);
        b.setSingleLine();f.setSingleLine();b.setHint("Background #RRGGBB");f.setHint("Text #RRGGBB");
        b.setText(String.format("#%06X",bg&0xffffff));f.setText(String.format("#%06X",fg&0xffffff));
        fields.addView(b);fields.addView(f);
        new AlertDialog.Builder(this).setTitle("Custom colors").setView(fields)
            .setNegativeButton("Cancel",null).setPositiveButton("Preview",(d,w)->{
                try{
                    String bs=b.getText().toString().trim(),fs=f.getText().toString().trim();
                    if(!bs.matches("#[0-9a-fA-F]{6}")||!fs.matches("#[0-9a-fA-F]{6}"))throw new IllegalArgumentException();
                    int nb=Color.parseColor(bs),nf=Color.parseColor(fs);
                    if(!Look.readable(nb,nf)){
                        Toast.makeText(this,"Choose colors with more contrast",Toast.LENGTH_LONG).show();return;
                    }
                    bg=nb;fg=nf;render();
                }catch(IllegalArgumentException e){Toast.makeText(this,"Use #RRGGBB colors",Toast.LENGTH_SHORT).show();}
            }).show();
    }
    private void updatePreview(){
        preview.removeAllViews();preview.setBackgroundColor(bg);
        TextView sample=new TextView(this);sample.setText("Preview\nPhone\nMessages");sample.setTextColor(fg);
        sample.setTextSize(20*scale);sample.setTypeface(Typeface.create(medium?"sans-serif-medium":"sans-serif",0));
        sample.setLineSpacing(dp(Math.max(0,rows-44)/3f),1f);preview.addView(sample);
    }
    private void item(String name,String value,Runnable action){
        TextView t=label(name+"  ·  "+value,18,TEXT);t.setOnClickListener(v->action.run());
        t.setPadding(0,dp(8),0,dp(8));content.addView(t,-1,dp(52));rule(content);
    }
}
