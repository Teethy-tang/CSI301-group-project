package edu.xjtlu.csi301.fogmap.data.remote;

import android.app.NotificationManager;
import android.content.Context;
import androidx.lifecycle.*;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.*;
import java.util.*;

/** Generation tokens reject stale callbacks, including after logout and relogin to the same UID. */
public final class AccountSession {
    public record Token(String uid,long generation){}
    private final FirebaseAuth auth;private long generation;private String uid;private String publicName;
    private final MutableLiveData<Token> state=new MutableLiveData<>();private final List<Runnable> cleanup=new ArrayList<>();
    private final Context context;
    public AccountSession(Context c){context=c.getApplicationContext();auth=FirebaseApp.getApps(c).isEmpty()?null:FirebaseAuth.getInstance();
        if(auth!=null){FirebaseUser user=auth.getCurrentUser();uid=user==null?null:user.getUid();auth.addAuthStateListener(a->changed(a.getCurrentUser()));}
        state.setValue(token());
    }
    private void changed(FirebaseUser user){String next=user==null?null:user.getUid();synchronized(this){if(Objects.equals(uid,next))return;cleanup.forEach(Runnable::run);context.getSystemService(NotificationManager.class).cancelAll();uid=next;publicName=null;generation++;state.setValue(token());}}
    public synchronized Token token(){return new Token(uid,generation);}
    public synchronized boolean current(Token t){return t!=null&&t.generation==generation&&Objects.equals(t.uid,uid);}
    public synchronized <T> T guarded(Token t,java.util.concurrent.Callable<T> work) throws Exception {if(t.uid==null||!current(t))throw new IllegalStateException("Account session changed");return work.call();}
    public LiveData<Token> state(){return state;}
    public FirebaseAuth auth(){return auth;}
    public boolean configured(){return auth!=null;}
    public synchronized void onCleanup(Runnable r){cleanup.add(r);}
    public synchronized void removeCleanup(Runnable r){cleanup.remove(r);}
    public synchronized void publicName(Token t,String value){if(current(t))publicName=value;}
    public String displayName(){if(publicName!=null)return publicName;FirebaseUser u=auth==null?null:auth.getCurrentUser();return u==null?"":(u.getDisplayName()==null||u.getDisplayName().isBlank())?context.getString(edu.xjtlu.csi301.fogmap.R.string.default_display_name):u.getDisplayName();}
    public void signOut(){if(auth!=null){changed(null);auth.signOut();}}
}
