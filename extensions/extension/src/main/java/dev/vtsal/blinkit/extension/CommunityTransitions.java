package dev.vtsal.blinkit.extension;
import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.animation.ValueAnimator;

final class CommunityTransitions {
    private CommunityTransitions(){}
    static boolean isProfile(Activity a){
        String n=a.getClass().getName();
        return n.equals("com.blinkit.consumerapp.ui.screens.profile.views.ProfileActivity") ||
            n.equals("com.blinkit.consumerapp.ui.screens.profile.views.ProfileCwActivity");
    }
    private static int anim(Activity a,String name,int fallback){
        int id=a.getResources().getIdentifier(name,"anim",a.getPackageName());
        return id==0?fallback:id;
    }
    static void configure(Activity a){
        if(!ValueAnimator.areAnimatorsEnabled())return;
        try{
            int enter=anim(a,"community_screen_enter",android.R.anim.fade_in);
            int leave=anim(a,"community_screen_exit",android.R.anim.fade_out);
            if(Build.VERSION.SDK_INT>=34){
                a.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN,enter,android.R.anim.fade_out);
                a.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE,android.R.anim.fade_in,leave);
            }else if(isProfile(a))a.overridePendingTransition(enter,android.R.anim.fade_out);
        }catch(RuntimeException ignored){}
    }
    static void openSettings(Activity a){
        a.startActivity(new Intent(a,PatchSettingsActivity.class));
        if(Build.VERSION.SDK_INT<34 && ValueAnimator.areAnimatorsEnabled())
            a.overridePendingTransition(anim(a,"community_screen_enter",android.R.anim.fade_in),android.R.anim.fade_out);
    }
    static void onFinish(Activity a){
        if(Build.VERSION.SDK_INT<34 && ValueAnimator.areAnimatorsEnabled())
            a.overridePendingTransition(android.R.anim.fade_in,anim(a,"community_screen_exit",android.R.anim.fade_out));
    }
}
