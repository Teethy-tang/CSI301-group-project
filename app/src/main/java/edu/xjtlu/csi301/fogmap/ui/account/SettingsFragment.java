package edu.xjtlu.csi301.fogmap.ui.account;
import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;
import edu.xjtlu.csi301.fogmap.R;

public final class SettingsFragment extends AuthenticatedFragment {
    @Override protected void renderAccount(){featureHeader(getString(R.string.settings),R.string.style_settings_intro,false);text(getString(R.string.account_format,app().session().displayName()),18);label(R.string.local_only);
        section(R.string.style_preferences);
        var prefs=requireContext().getSharedPreferences("preferences-"+edu.xjtlu.csi301.fogmap.data.local.LocalRepository.accountDigest(token.uid()),0);
        for(String key:new String[]{"nudge","stats","notes"}){SwitchMaterial control=new SwitchMaterial(requireContext());control.setText(key.equals("nudge")?R.string.nudge_enabled:key.equals("notes")?R.string.notes_enabled:R.string.stats_enabled);control.setMinHeight(dp(56));control.setTextSize(15);control.setPadding(0,dp(8),0,dp(8));control.setChecked(prefs.getBoolean(key,!key.equals("stats")));control.setOnCheckedChangeListener((b,value)->prefs.edit().putBoolean(key,value).apply());content.addView(control);}
        button(R.string.clear_stats,()->app().local().run(token,db->{db.dao().clearKind("statistics");return true;},v->message(R.string.saved),this::error));
        button(R.string.my_posts,()->{Bundle b=new Bundle();b.putBoolean("mine",true);go(R.id.community,b);});
        button(R.string.review_learning,()->go(R.id.review,null));button(R.string.my_feedback,()->go(R.id.feedback,null));
        section(R.string.style_data_controls);
        button(R.string.clear_local,()->new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.clear_local).setMessage(R.string.clear_local_body).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.delete,(d,w)->app().local().run(token,db->{db.clearAllTables();return true;},v->{app().alarms().cancelAll();prefs.edit().clear().apply();if(alive())message(R.string.saved);},this::error)).show());
        button(R.string.clear_feature,()->new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.clear_feature).setItems(new String[]{getString(R.string.clear_positions),getString(R.string.clear_marks),getString(R.string.clear_documents),getString(R.string.clear_events)},(dialog,index)->new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.delete).setMessage(R.string.clear_local_body).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.delete,(d,w)->app().local().run(token,db->{db.runInTransaction(()->{switch(index){case 0:db.dao().clearKind("recent");db.dao().clearKind("reading");break;case 1:db.dao().clearKind("learningState");db.dao().clearKind("bookmark");break;case 2:db.dao().clearDocuments();db.dao().clearDrafts();break;case 3:db.dao().clearKind("personalEvent");db.dao().clearKind("eventPreference");break;}});return true;},v->{app().alarms().cancelAll();if(alive())message(R.string.saved);},this::error)).show()).show());
        button(R.string.sign_out,()->app().session().signOut());
    }
}
