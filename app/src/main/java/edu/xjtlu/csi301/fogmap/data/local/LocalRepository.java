package edu.xjtlu.csi301.fogmap.data.local;

import android.content.Context;
import android.os.*;
import androidx.room.Room;
import com.google.gson.Gson;
import edu.xjtlu.csi301.fogmap.data.model.PersonalDocument;
import edu.xjtlu.csi301.fogmap.data.model.ScheduleData.LearningState;
import edu.xjtlu.csi301.fogmap.data.remote.AccountSession;
import edu.xjtlu.csi301.fogmap.logic.graph.DocumentRules;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

public final class LocalRepository {
    public interface Work<T>{T run(PrivateDatabase db) throws Exception;}
    private final Context context;private final ExecutorService io;private final AccountSession session;private final Handler main=new Handler(Looper.getMainLooper());
    private final Map<String,PrivateDatabase> databases=new HashMap<>();public final Gson gson=new Gson();
    public LocalRepository(Context c,ExecutorService io,AccountSession session){context=c.getApplicationContext();this.io=io;this.session=session;}
    public static String accountDigest(String uid){try{byte[] hash=MessageDigest.getInstance("SHA-256").digest(uid.getBytes(StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();for(byte v:hash)b.append(String.format(Locale.ROOT,"%02x",v));return b.toString();}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
    public <T> void run(AccountSession.Token token,Work<T> work,Consumer<T> done,Consumer<Throwable> failed){
        io.execute(()->{try{T result=session.guarded(token,()->{
            PrivateDatabase db=databases.computeIfAbsent(token.uid(),uid->Room.databaseBuilder(context,PrivateDatabase.class,"private-"+accountDigest(uid)+".db").build());return work.run(db);
        });main.post(()->{if(session.current(token))done.accept(result);});}catch(Exception e){main.post(()->{if(session.current(token))failed.accept(e);});}});
    }
    public void save(AccountSession.Token t,PersonalDocument buffer,Consumer<PersonalDocument> done,Consumer<Throwable> failed){
        PersonalDocument d=DocumentRules.clone(buffer);
        run(t,db->{if(!t.uid().equals(d.ownerUid))throw new SecurityException("Wrong document owner");DocumentRules.validate(d);if(d.title.isBlank())throw new IllegalArgumentException("Title required");
            db.runInTransaction(()->{DocumentEntity old=db.dao().document(d.id);int revision=old==null?0:old.revision;if(revision!=d.revision)throw new IllegalStateException("Document revision changed; draft retained");d.revision++;d.updatedAt=System.currentTimeMillis();DocumentEntity row=new DocumentEntity();row.id=d.id;row.ownerUid=t.uid();row.courseId=d.courseId;row.courseVersionId=d.courseVersionId;row.title=d.title;row.revision=d.revision;row.updatedAt=d.updatedAt;row.payload=gson.toJson(d);db.dao().putDocument(row);db.dao().deleteDraft(d.id);});return d;},done,failed);
    }
    public void draft(AccountSession.Token t,PersonalDocument buffer,Consumer<Boolean> done,Consumer<Throwable> failed){PersonalDocument copy=DocumentRules.clone(buffer);run(t,db->{if(!t.uid().equals(copy.ownerUid))throw new SecurityException("Wrong draft owner");DraftEntity draft=new DraftEntity();draft.documentId=copy.id;draft.ownerUid=t.uid();draft.courseId=copy.courseId;draft.baseRevision=copy.revision;draft.payload=gson.toJson(copy);draft.updatedAt=System.currentTimeMillis();db.dao().putDraft(draft);return true;},done,failed);}
    public void record(AccountSession.Token t,String kind,String id,Object value){String json=gson.toJson(value);run(t,db->{db.dao().putRecord(new LocalRecord(kind,id,json));return true;},v->{},e->{});}
    public void record(AccountSession.Token t,String kind,String id,Object value,Runnable done,Consumer<Throwable> failed){String json=gson.toJson(value);run(t,db->{db.dao().putRecord(new LocalRecord(kind,id,json));return true;},v->done.run(),failed);}
    public void clearLearningMarks(AccountSession.Token token, Runnable done, Consumer<Throwable> failed) {
        run(token, db -> {
            db.runInTransaction(() -> {
                var dao = db.dao();
                for (LocalRecord row : dao.records("learningState")) {
                    LearningState state = gson.fromJson(row.payload, LearningState.class);
                    if (state == null || state.annotation == null || state.annotation.isBlank()) {
                        dao.deleteRecord(row.kind, row.id);
                    } else {
                        state.bookmarked = false;
                        state.status = "none";
                        row.payload = gson.toJson(state);
                        dao.putRecord(row);
                    }
                }
                dao.clearKind("bookmark");
            });
            return true;
        }, ignored -> done.run(), failed);
    }

    public android.content.SharedPreferences preferences(AccountSession.Token token){return context.getSharedPreferences("preferences-"+accountDigest(token.uid()),0);}
    public void statistics(AccountSession.Token token,String id,long foregroundMillis,boolean visit){
        if(token==null||token.uid()==null||!preferences(token).getBoolean("stats",false))return;
        run(token,db->{if(!preferences(token).getBoolean("stats",false))return false;LocalRecord row=db.dao().record("statistics",id);long[] values=row==null?new long[2]:gson.fromJson(row.payload,long[].class);values[0]+=visit?1:0;values[1]+=Math.max(0,foregroundMillis);db.dao().putRecord(new LocalRecord("statistics",id,gson.toJson(values)));return true;},v->{},e->{});
    }
}
