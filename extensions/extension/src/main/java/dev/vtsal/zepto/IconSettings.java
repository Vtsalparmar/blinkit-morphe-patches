package dev.vtsal.zepto;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;

public final class IconSettings extends ContentProvider implements Application.ActivityLifecycleCallbacks {
    private static final String[] names={"Original","Midnight Lime","Coral Cube","Violet Rush","Mint Bolt"};
    private Surface surface;
    public boolean onCreate(){
        Context c=getContext().getApplicationContext();
        if(c instanceof Application) ((Application)c).registerActivityLifecycleCallbacks(this);
        return true;
    }
    private static int dp(Context a,int n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
    public void onActivityResumed(Activity a){
        if(!a.getClass().getName().equals("com.zeptoconsumerapp.MainActivity"))return;
        remove();
        try { surface=new Surface(a); surface.start(); } catch(RuntimeException ignored){remove();}
    }
    private void remove(){
        if(surface!=null){surface.stop();surface=null;}
    }
    private static ComponentName id(Activity a,int i){return new ComponentName(a,a.getPackageName()+".PatchIcon"+i);}
    private static boolean enabled(Activity a,int i){
        int s=a.getPackageManager().getComponentEnabledSetting(id(a,i));
        return s==1 || (i==0 && s==0);
    }
    static void show(Activity a){
        LinearLayout box=new LinearLayout(a); box.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll=new ScrollView(a);scroll.addView(box);
        AlertDialog d=new AlertDialog.Builder(a,Night.system()&&a.getSharedPreferences("zepto_features",0).getBoolean("amoled",true)?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert).setTitle("Patch settings · App icon").setView(scroll).setNegativeButton("Close",null).create();
        for(int i=0;i<names.length;i++){
            final int index=i;
            LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(a,20),dp(a,7),dp(a,16),dp(a,7));
            ImageView preview=new ImageView(a);
            try{
                ActivityInfo info=a.getPackageManager().getActivityInfo(id(a,i),PackageManager.MATCH_DISABLED_COMPONENTS);
                preview.setImageDrawable(i==0?a.getApplicationInfo().loadIcon(a.getPackageManager()):info.loadIcon(a.getPackageManager()));
            }catch(Exception ignored){}
            row.addView(preview,dp(a,48),dp(a,48));
            TextView title=new TextView(d.getContext());title.setText(names[i]);title.setTextSize(16);title.setPadding(dp(a,14),0,0,0);
            row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            RadioButton radio=new RadioButton(d.getContext());radio.setChecked(enabled(a,i));radio.setClickable(false);radio.setFocusable(false);row.addView(radio);
            row.setOnClickListener(x->{
                try{
                    PackageManager pm=a.getPackageManager();
                    pm.setComponentEnabledSetting(id(a,index),1,PackageManager.DONT_KILL_APP);
                    for(int j=0;j<names.length;j++)if(j!=index && enabled(a,j))
                        pm.setComponentEnabledSetting(id(a,j),2,PackageManager.DONT_KILL_APP);
                    Toast.makeText(a,names[index]+" selected. Launcher refresh may take a moment.",Toast.LENGTH_SHORT).show();
                }catch(RuntimeException ex){Toast.makeText(a,"Could not finish switching. Select Original to restore.",Toast.LENGTH_LONG).show();}
                d.dismiss();
            });
            box.addView(row);
        }
        d.show();
    }
    public void onActivityPaused(Activity a){if(surface!=null && surface.a==a)remove();}
    public void onActivityStarted(Activity a){}
    public void onActivityCreated(Activity a,Bundle b){}
    public void onActivityStopped(Activity a){}
    public void onActivityDestroyed(Activity a){}
    public void onActivitySaveInstanceState(Activity a,Bundle b){}
    public Cursor query(Uri u,String[] p,String s,String[] args,String o){return null;}
    public String getType(Uri u){return null;}
    public Uri insert(Uri u,ContentValues v){return null;}
    public int delete(Uri u,String s,String[] args){return 0;}
    public int update(Uri u,ContentValues v,String s,String[] args){return 0;}
}