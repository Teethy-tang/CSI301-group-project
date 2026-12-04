package edu.xjtlu.csi301.fogmap.ui.account;
import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;
import edu.xjtlu.csi301.fogmap.R;

public final class SettingsFragment extends AuthenticatedFragment {
    private edu.xjtlu.csi301.fogmap.data.remote.PublicProfiles.Profile profile;private String profileUid;
    private void profileCard(){
        if(!java.util.Objects.equals(profileUid,token.uid())){profile=null;profileUid=token.uid();}
        card(()->{
            android.widget.TextView avatar=text(edu.xjtlu.csi301.fogmap.logic.ProfileRules.symbol(profile==null?"fox":profile.avatar()),42);avatar.setTextIsSelectable(false);
            heading(profile==null?app().session().displayName():profile.name());
            var user=app().session().auth().getCurrentUser();if(user!=null)caption(user.getEmail());
            caption(getString(R.string.profile_visibility));
            button(R.string.profile_edit,this::editProfile);
        });
        var request=token;
        edu.xjtlu.csi301.fogmap.data.remote.PublicProfiles.load(app().community(),app().session(),request,request.uid(),value->{if(!alive())return;if(value!=null&&!value.equals(profile)){profile=value;app().session().publicName(request,value.name());clear();renderAccount();}},e->{if(alive())caption(getString(R.string.profile_load_error));});
    }
    private void editProfile(){
        var request=token;
        android.widget.LinearLayout form=new android.widget.LinearLayout(requireContext());form.setOrientation(android.widget.LinearLayout.VERTICAL);form.setPadding(dp(20),dp(8),dp(20),0);
        android.widget.TextView preview=new android.widget.TextView(requireContext());preview.setTextSize(44);preview.setGravity(android.view.Gravity.CENTER);form.addView(preview);
        android.widget.EditText name=new android.widget.EditText(requireContext());name.setHint(R.string.display_name);name.setSingleLine(true);name.setText(profile==null?app().session().displayName():profile.name());form.addView(name);
        String[] selected={profile==null?"fox":profile.avatar()};preview.setText(edu.xjtlu.csi301.fogmap.logic.ProfileRules.symbol(selected[0]));
        String[] ids=edu.xjtlu.csi301.fogmap.logic.ProfileRules.AVATARS.toArray(String[]::new);
        int[] names={R.string.avatar_fox,R.string.avatar_cat,R.string.avatar_panda,R.string.avatar_owl,R.string.avatar_koala,R.string.avatar_rabbit};
        String[] labels=new String[ids.length];for(int i=0;i<ids.length;i++)labels[i]=edu.xjtlu.csi301.fogmap.logic.ProfileRules.symbol(ids[i])+"  "+getString(names[i]);
        android.widget.Spinner avatar=new android.widget.Spinner(requireContext());avatar.setMinimumHeight(dp(48));avatar.setContentDescription(getString(R.string.profile_avatar));avatar.setAdapter(new android.widget.ArrayAdapter<>(requireContext(),android.R.layout.simple_spinner_dropdown_item,labels));avatar.setSelection(java.util.Arrays.asList(ids).indexOf(selected[0]));form.addView(avatar);
        avatar.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> p){}public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){selected[0]=ids[pos];preview.setText(edu.xjtlu.csi301.fogmap.logic.ProfileRules.symbol(selected[0]));}});
        android.widget.TextView status=new android.widget.TextView(requireContext());status.setText(R.string.profile_visibility);status.setPadding(0,dp(12),0,dp(12));form.addView(status);
        android.widget.ScrollView scroll=new android.widget.ScrollView(requireContext());scroll.addView(form);
        var dialog=new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.profile_edit).setView(scroll).setPositiveButton(R.string.profile_save,null).setNegativeButton(R.string.cancel,null).create();
        android.os.Handler progress=new android.os.Handler(android.os.Looper.getMainLooper());
        Runnable slow=()->{if(dialog.isShowing())status.setText(R.string.profile_waiting);};
        dialog.setOnDismissListener(v->progress.removeCallbacks(slow));
        dialog.setOnShowListener(v->dialog.getButton(-1).setOnClickListener(w->{String clean;try{clean=edu.xjtlu.csi301.fogmap.logic.ProfileRules.name(name.getText().toString());}catch(IllegalArgumentException ex){name.setError(getString(R.string.profile_invalid));return;}
            if(!app().community().online()){status.setText(R.string.offline);return;}
            dialog.getButton(-1).setEnabled(false);name.setEnabled(false);avatar.setEnabled(false);status.setText(R.string.profile_saving);progress.postDelayed(slow,15000);
            edu.xjtlu.csi301.fogmap.data.remote.PublicProfiles.save(app().community(),app().session(),request,clean,selected[0],()->{progress.removeCallbacks(slow);if(!alive())return;profile=new edu.xjtlu.csi301.fogmap.data.remote.PublicProfiles.Profile(clean,selected[0]);((edu.xjtlu.csi301.fogmap.ui.MainActivity)requireActivity()).showProfileAvatar(selected[0]);dialog.dismiss();clear();renderAccount();message(R.string.profile_saved);},e->{progress.removeCallbacks(slow);if(!alive())return;dialog.getButton(-1).setEnabled(true);name.setEnabled(true);avatar.setEnabled(true);status.setText(e instanceof com.google.firebase.firestore.FirebaseFirestoreException failure&&failure.getCode()==com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED?R.string.profile_permission_error:R.string.profile_save_error);});
        }));dialog.show();
        getViewLifecycleOwner().getLifecycle().addObserver(new androidx.lifecycle.DefaultLifecycleObserver(){@Override public void onDestroy(androidx.lifecycle.LifecycleOwner owner){dialog.dismiss();}});
    }

    @Override protected void renderAccount(){profileCard();disclosure(R.string.local_storage_details,()->caption(getString(R.string.local_only)));
        section(R.string.style_preferences);
        var prefs=requireContext().getSharedPreferences("preferences-"+edu.xjtlu.csi301.fogmap.data.local.LocalRepository.accountDigest(token.uid()),0);
        for(String key:new String[]{"nudge","stats","notes"}){SwitchMaterial control=new SwitchMaterial(requireContext());control.setText(key.equals("nudge")?R.string.nudge_enabled:key.equals("notes")?R.string.notes_enabled:R.string.stats_enabled);control.setMinHeight(dp(56));control.setTextSize(15);control.setPadding(0,dp(8),0,dp(8));control.setChecked(prefs.getBoolean(key,!key.equals("stats")));control.setOnCheckedChangeListener((b,value)->prefs.edit().putBoolean(key,value).apply());content.addView(control);}
        button(R.string.clear_stats,()->app().local().run(token,db->{db.dao().clearKind("statistics");return true;},v->message(R.string.saved),this::error));
        button(R.string.my_posts,()->{Bundle b=new Bundle();b.putBoolean("mine",true);go(R.id.community,b);});
        button(R.string.review_learning,()->go(R.id.review,null));button(R.string.my_feedback,()->go(R.id.feedback,null));
        section(R.string.style_data_controls);
        button(R.string.clear_local,()->new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.clear_local).setMessage(R.string.clear_local_body).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.delete,(d,w)->app().local().run(token,db->{db.clearAllTables();return true;},v->{app().alarms().cancelAll();prefs.edit().clear().apply();if(alive())message(R.string.saved);},this::error)).show());
        button(R.string.clear_feature, () -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.clear_feature)
                .setItems(new String[]{getString(R.string.clear_positions), getString(R.string.clear_marks),
                                getString(R.string.clear_documents), getString(R.string.clear_events)},
                        (dialog, index) -> confirmFeatureClear(index)).show());
        button(R.string.sign_out,()->app().session().signOut());
    }

    private void confirmFeatureClear(int index) {
        new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.delete)
                .setMessage(index == 1 ? R.string.clear_marks_body : R.string.clear_local_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) -> clearFeature(index)).show();
    }

    private void clearFeature(int index) {
        if (index == 1) {
            app().local().clearLearningMarks(token, this::finishFeatureClear, this::error);
            return;
        }
        app().local().run(token, db -> {
            db.runInTransaction(() -> {
                var dao = db.dao();
                switch (index) {
                    case 0 -> { dao.clearKind("recent"); dao.clearKind("reading"); }
                    case 2 -> { dao.clearDocuments(); dao.clearDrafts(); }
                    case 3 -> { dao.clearKind("personalEvent"); dao.clearKind("eventPreference"); }
                }
            });
            return true;
        }, ignored -> finishFeatureClear(), this::error);
    }

    private void finishFeatureClear() {
        app().alarms().cancelAll();
        if (alive()) message(R.string.saved);
    }
}
