package edu.xjtlu.csi301.fogmap.ui.account;
import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.data.local.LocalRecord;
import edu.xjtlu.csi301.fogmap.data.model.Bookmark;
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
        bookmarkButton(new Bookmark(type, id, version, title, null, 0));
    }
    protected void bookmarkButton(Bookmark bookmark) {
        String key = bookmark.sharedPost() ? bookmark.targetId() : bookmark.targetType() + ":" + bookmark.targetId();
        var button = button(R.string.bookmark, () -> {});
        button.setEnabled(false);
        var account = token;
        var local = app().local();
        local.run(account, db -> db.dao().record("bookmark", key) != null, marked -> {
            if (!alive()) return;
            button.setText(marked ? R.string.remove_bookmark : R.string.bookmark);
            button.setTag(marked);
            button.setEnabled(true);
            button.setOnClickListener(v -> {
                button.setEnabled(false);
                boolean next = !Boolean.TRUE.equals(button.getTag());
                local.run(account, db -> {
                    if (next) db.dao().putRecord(new LocalRecord("bookmark", key, local.gson.toJson(bookmark)));
                    else db.dao().deleteRecord("bookmark", key);
                    return next;
                }, saved -> {
                    if (!alive()) return;
                    button.setTag(saved);
                    button.setText(saved ? R.string.remove_bookmark : R.string.bookmark);
                    button.setEnabled(true);
                    if (saved) message(R.string.saved_to_my_notes);
                }, e -> { if (alive()) { button.setEnabled(true); error(e); } });
            });
        }, e -> { if (alive()) error(e); });
    }
    protected boolean alive(){return binding!=null&&app().session().current(token);}
}
