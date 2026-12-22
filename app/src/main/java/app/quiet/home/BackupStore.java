package app.quiet.home;

import android.content.*;
import android.content.pm.ResolveInfo;
import org.json.*;
import java.util.*;

final class BackupStore {
    private static SharedPreferences meta(Context c){return c.getSharedPreferences("quiet_recovery",0);}
    static void ensure(Context c,SharedPreferences p){
        if(!meta(c).contains("snapshot"))save(c,p);
        rememberHome(c);
    }
    static void rememberHome(Context c){
        SharedPreferences m=meta(c);if(m.contains("home"))return;
        try{
            Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ResolveInfo r=c.getPackageManager().resolveActivity(home,android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if(r==null||r.activityInfo==null)return;
            String pkg=r.activityInfo.packageName;
            if(pkg.equals(c.getPackageName())||pkg.equals("android"))return;
            String name=String.valueOf(r.loadLabel(c.getPackageManager()));
            m.edit().putString("home",name).putString("homePackage",pkg).commit();
        }catch(RuntimeException ignored){}
    }
    static String homeName(Context c){return meta(c).getString("home","Not detected");}
    static boolean save(Context c,SharedPreferences p){
        try{
            JSONObject root=new JSONObject();root.put("format",1);
            JSONObject values=new JSONObject();
            for(Map.Entry<String,?> e:p.getAll().entrySet()){
                Object v=e.getValue();JSONObject item=new JSONObject();
                if(v instanceof Set){
                    item.put("type","set");JSONArray a=new JSONArray();
                    for(Object s:(Set<?>)v)a.put(String.valueOf(s));item.put("value",a);
                }else{
                    String type=v instanceof Boolean?"bool":v instanceof Integer?"int":v instanceof Long?"long":v instanceof Float?"float":"string";
                    item.put("type",type);item.put("value",v);
                }
                values.put(e.getKey(),item);
            }
            root.put("values",values);
            return meta(c).edit().putString("snapshot",root.toString()).putLong("savedAt",System.currentTimeMillis()).commit();
        }catch(Exception e){return false;}
    }
    static boolean restore(Context c,SharedPreferences p){
        try{
            JSONObject root=new JSONObject(meta(c).getString("snapshot",""));
            if(root.getInt("format")!=1)return false;
            JSONObject values=root.getJSONObject("values");
            long revision=p.getLong("appearanceRevision",0)+1;
            SharedPreferences.Editor edit=p.edit().clear();
            Iterator<String> keys=values.keys();
            while(keys.hasNext()){
                String key=keys.next();JSONObject item=values.getJSONObject(key);String type=item.getString("type");
                switch(type){
                    case "set": JSONArray a=item.getJSONArray("value");Set<String> set=new HashSet<>();
                        for(int i=0;i<a.length();i++)set.add(a.getString(i));edit.putStringSet(key,set);break;
                    case "bool":edit.putBoolean(key,item.getBoolean("value"));break;
                    case "int":edit.putInt(key,item.getInt("value"));break;
                    case "long":edit.putLong(key,item.getLong("value"));break;
                    case "float":edit.putFloat(key,(float)item.getDouble("value"));break;
                    default:edit.putString(key,item.getString("value"));
                }
            }
            edit.putBoolean("setupSeen",true);
            edit.putLong("appearanceRevision",revision);
            return edit.commit();
        }catch(Exception e){return false;}
    }
    static String wallpaperDay(Context c){return meta(c).getString("wallpaperDay","");}
    static void wallpaperDay(Context c,String day){meta(c).edit().putString("wallpaperDay",day).commit();}
    static boolean wallpaperChanged(Context c){return meta(c).getBoolean("wallpaperChanged",false);}
    static void wallpaperChanged(Context c,boolean value){meta(c).edit().putBoolean("wallpaperChanged",value).commit();}
}
