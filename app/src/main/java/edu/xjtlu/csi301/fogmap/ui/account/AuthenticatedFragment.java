package edu.xjtlu.csi301.fogmap.ui.account;
import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.data.remote.AccountSession;
import edu.xjtlu.csi301.fogmap.ui.ScreenFragment;

public abstract class AuthenticatedFragment extends ScreenFragment {
    protected AccountSession.Token token;
    protected AuthenticatedFragment() {}
    protected AuthenticatedFragment(int layout) { super(layout); }
    @Override public void onViewCreated(@NonNull View view,Bundle state){super.onViewCreated(view,state);app().session().state().observe(getViewLifecycleOwner(),t->{token=t;clear();if(t.uid()==null){heading(getString(signInHeading()));card(()->label(R.string.auth_needed));if(!app().session().configured())label(R.string.cloud_missing);else button(R.string.sign_in,()->go(R.id.auth,null));}else renderAccount();});}
    protected int signInHeading() {
        if (this instanceof edu.xjtlu.csi301.fogmap.ui.personal.PersonalFragment) return R.string.personal;
        if (this instanceof edu.xjtlu.csi301.fogmap.ui.community.CommunityFragment) return R.string.community;
        return R.string.settings;
    }
    protected abstract void renderAccount();
    protected void bookmarkButton(String type,String id,String version,String title){
        String key=type.equals("post")?id:type+":"+id;
        var button=button(R.string.bookmark,()->{});button.setEnabled(false);
        app().local().run(token,db->db.dao().record("bookmark",key)!=null,marked->{if(!alive())return;boolean[] checked={marked};button.setText(marked?R.string.remove_bookmark:R.string.bookmark);button.setEnabled(true);button.setOnClickListener(v->{button.setEnabled(false);boolean next=!checked[0];app().local().run(token,db->{if(next)db.dao().putRecord(new edu.xjtlu.csi301.fogmap.data.local.LocalRecord("bookmark",key,app().local().gson.toJson(java.util.Map.of("targetType",type,"targetId",id,"courseVersionId",version,"title",title))));else db.dao().deleteRecord("bookmark",key);return next;},saved->{if(!alive())return;checked[0]=saved;button.setText(saved?R.string.remove_bookmark:R.string.bookmark);button.setEnabled(true);},e->{if(alive()){button.setEnabled(true);error(e);}});});},e->{if(alive())error(e);});
    }
    protected boolean alive(){return binding!=null&&app().session().current(token);}
}
