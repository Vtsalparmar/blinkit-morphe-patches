package dev.vtsal.blinkit.extension;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
final class SettingsStyle {
    static final int INK=0xff202020, SECONDARY=0xff686868, LINE=0xffe9e9e9, WHITE=0xffffffff, GREEN=0xff16853e;
    static int dp(Context c,int n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    static Typeface font(Context c,boolean bold){
        try {
            int id=c.getResources().getIdentifier(bold?"okra_semibold":"okra_regular","font",c.getPackageName());
            if(id!=0 && Build.VERSION.SDK_INT>=26)return c.getResources().getFont(id);
        }catch(RuntimeException ignored){}
        return Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL);
    }
    static TextView text(Context c,String value,int size,int color,boolean bold){
        TextView t=new TextView(c);t.setText(value);t.setTextColor(color);t.setTextSize(size);t.setTypeface(font(c,bold));return t;
    }
    static GradientDrawable rounded(Context c,int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));return d;
    }
    static LinearLayout row(Context c,String title,String sub,boolean arrow){
        LinearLayout r=new LinearLayout(c);r.setOrientation(LinearLayout.HORIZONTAL);r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(c,56));r.setPadding(dp(c,16),dp(c,12),dp(c,16),dp(c,12));
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(0x12000000),rounded(c,WHITE,0),null));
        LinearLayout words=new LinearLayout(c);words.setOrientation(LinearLayout.VERTICAL);
        words.addView(text(c,title,15,INK,true));
        if(sub!=null){TextView s=text(c,sub,12,SECONDARY,false);s.setPadding(0,dp(c,4),0,0);words.addView(s);}
        r.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        if(arrow){TextView a=text(c,"›",24,SECONDARY,false);a.setPadding(dp(c,12),0,0,0);r.addView(a);}
        return r;
    }
}
