package dev.vtsal.blinkitlit.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputFilter;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;

/** Set, change or remove the monthly limit. Opened from Insights, Patches Settings and the warning itself. */
final class BudgetDialog {
    private BudgetDialog(){}
    static AlertDialog show(Activity a,String note,Runnable changed){
        int limit=RuntimePreferences.budget();
        AlertDialog.Builder b=new AlertDialog.Builder(a,SettingsStyle.dark(a)?
            android.R.style.Theme_DeviceDefault_Dialog_Alert:android.R.style.Theme_DeviceDefault_Light_Dialog_Alert);
        EditText field=new EditText(b.getContext());
        field.setInputType(InputType.TYPE_CLASS_NUMBER);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8)});
        field.setHint("Amount in ₹, such as 5000");
        field.setSelectAllOnFocus(true);
        if(limit>0)field.setText(String.valueOf(limit));
        FrameLayout box=new FrameLayout(b.getContext());
        box.setPadding(SettingsStyle.dp(a,22),0,SettingsStyle.dp(a,22),0);box.addView(field);
        b.setTitle("Monthly budget").setView(box)
            .setMessage("You get a warning inside the app at 80% and at 100%."+(note==null?"":"\n\n"+note))
            .setPositiveButton("Save",null).setNegativeButton("Cancel",null);
        if(limit>0)b.setNeutralButton("Remove",(d,w)->{RuntimePreferences.setBudget(0);changed.run();});
        AlertDialog dialog=b.create();
        if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        dialog.show();
        // Keep the dialog open when the amount cannot be used.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            int value=BudgetPolicy.parse(field.getText());
            if(value<=0){field.setError("Enter an amount such as 5000");return;}
            RuntimePreferences.setBudget(value);dialog.dismiss();changed.run();
        });
        return dialog;
    }
}
