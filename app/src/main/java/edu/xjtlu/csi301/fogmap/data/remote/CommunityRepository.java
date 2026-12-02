package edu.xjtlu.csi301.fogmap.data.remote;

import android.content.Context;
import android.net.*;
import com.google.firebase.firestore.*;
import edu.xjtlu.csi301.fogmap.logic.publishing.Publication;
import java.util.*;
import java.util.function.Consumer;

public final class CommunityRepository {
    public record Page(List<Publication.Post> posts,DocumentSnapshot cursor,boolean hasMore,int skipped){}
    private final AccountSession session;private final Context context;private FirebaseFirestore firestore;
    public CommunityRepository(Context c,AccountSession session){context=c.getApplicationContext();this.session=session;}
    public synchronized FirebaseFirestore store(){
        if(!session.configured())throw new IllegalStateException("Firebase is not configured");
        if(firestore==null){firestore=FirebaseFirestore.getInstance();firestore.setFirestoreSettings(new FirebaseFirestoreSettings.Builder().setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build());}return firestore;
    }
    public boolean online(){ConnectivityManager m=context.getSystemService(ConnectivityManager.class);if(m==null)return false;NetworkCapabilities n=m.getNetworkCapabilities(m.getActiveNetwork());return n!=null&&n.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);}
    public void list(AccountSession.Token t,String version,String node,String category,boolean mine,DocumentSnapshot cursor,Consumer<Page> done,Consumer<Throwable> fail){
        if(t.uid()==null){fail.accept(new SecurityException("Sign in required"));return;}
        Query q=store().collection("posts");if(mine)q=q.whereEqualTo("authorUid",t.uid());else q=q.whereEqualTo("publicationStatus","published").whereEqualTo("moderationStatus","visible");
        if(version!=null)q=q.whereEqualTo("courseVersionId",version);if(node!=null)q=q.whereArrayContains("linkedNodeIds",node);if(category!=null)q=q.whereEqualTo("category",category);
        q=q.orderBy("updatedAt",Query.Direction.DESCENDING).orderBy(FieldPath.documentId(),Query.Direction.DESCENDING).limit(20);if(cursor!=null)q=q.startAfter(cursor);
        q.get(Source.SERVER).addOnCompleteListener(task->{if(!session.current(t))return;if(!task.isSuccessful()){fail.accept(task.getException());return;}List<Publication.Post> posts=new ArrayList<>();int skipped=0;List<DocumentSnapshot> docs=task.getResult().getDocuments();for(DocumentSnapshot d:docs)try{Publication.Post p=parse(d);posts.add(p);}catch(Exception e){skipped++;}done.accept(new Page(posts,docs.isEmpty()?null:docs.get(docs.size()-1),docs.size()==20,skipped));});
    }
    public static Publication.Post parse(DocumentSnapshot d){String raw=Publication.GSON.toJson(d.getData());if(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>512*1024)throw new IllegalArgumentException("Oversized public record");Publication.Post p=Publication.GSON.fromJson(raw,Publication.Post.class);Publication.validate(p);if(!d.getId().equals(p.id))throw new IllegalArgumentException("Mismatched public identity");return p;}
    @SuppressWarnings("unchecked") public void publish(AccountSession.Token token,Publication.Request request,Consumer<String> done,Consumer<Throwable> fail){
        if(!online()){fail.accept(new IllegalStateException("Network unavailable"));return;}Publication.Post p=Publication.GSON.fromJson(request.snapshot,Publication.Post.class);Publication.validate(p);
        if(!Objects.equals(p.authorUid,token.uid())){fail.accept(new SecurityException("Wrong author"));return;}
        Map<String,Object> values=Publication.GSON.fromJson(request.snapshot,Map.class);
        // Firestore expects integers; Gson's raw-map numbers are doubles.
        values.put("revision",p.revision);values.put("schemaVersion",1);
        DocumentReference ref=store().collection("posts").document(p.id);
        store().runTransaction(transaction->{
            if(!session.current(token))throw new FirebaseFirestoreException("Session changed",FirebaseFirestoreException.Code.ABORTED);
            DocumentSnapshot old=transaction.get(ref);
            if(old.exists()){
                if(!token.uid().equals(old.getString("authorUid")))throw new FirebaseFirestoreException("Wrong author",FirebaseFirestoreException.Code.PERMISSION_DENIED);
                long revision=old.getLong("revision");
                if(revision==p.revision&&Publication.sameAuthorSnapshot(parse(old),p))return "confirmed";
                if(revision!=request.expectedRevision)throw new FirebaseFirestoreException("Revision conflict",FirebaseFirestoreException.Code.ABORTED);
                values.put("createdAt",old.get("createdAt"));values.put("moderationStatus",old.getString("moderationStatus"));
            }else {if(request.expectedRevision!=0)throw new FirebaseFirestoreException("Missing public version",FirebaseFirestoreException.Code.ABORTED);values.put("createdAt",FieldValue.serverTimestamp());}
            values.put("updatedAt",FieldValue.serverTimestamp());transaction.set(ref,values);return "confirmed";
        }).addOnCompleteListener(task->{if(!session.current(token))return;if(task.isSuccessful())done.accept("confirmed");else fail.accept(task.getException());});
    }
    public void get(AccountSession.Token token,String id,Consumer<Publication.Post> done,Consumer<Throwable> fail){store().collection("posts").document(id).get(Source.SERVER).addOnCompleteListener(t->{if(!session.current(token))return;if(!t.isSuccessful()){fail.accept(t.getException());return;}try{done.accept(t.getResult().exists()?parse(t.getResult()):null);}catch(Exception e){fail.accept(e);}});}
}
