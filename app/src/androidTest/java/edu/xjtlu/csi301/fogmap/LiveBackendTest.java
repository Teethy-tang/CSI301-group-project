package edu.xjtlu.csi301.fogmap;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.firestore.*;
import edu.xjtlu.csi301.fogmap.data.local.*;
import edu.xjtlu.csi301.fogmap.data.model.PersonalDocument;
import edu.xjtlu.csi301.fogmap.data.remote.AccountSession;
import edu.xjtlu.csi301.fogmap.logic.publishing.Publication;
import org.junit.*;
import org.junit.runner.RunWith;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.Assert.*;

/** Explicit real-project acceptance, run in ordered phases on two separate devices. */
@RunWith(AndroidJUnit4.class)
public final class LiveBackendTest {
    private FogMapApp app;
    private String run;
    private static final String VERSION="can201-2025-26-s1";
    private AccountSession.Token token(){return app.session().token();}
    private void waitSession(String uid)throws Exception{
        CountDownLatch ready=new CountDownLatch(1);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->app.session().state().observeForever(new androidx.lifecycle.Observer<AccountSession.Token>(){
            public void onChanged(AccountSession.Token t){if(Objects.equals(uid,t.uid())){app.session().state().removeObserver(this);ready.countDown();}}
        }));
        assertTrue("Auth state was not propagated",ready.await(30,TimeUnit.SECONDS));
    }
    private void createAccount(String role)throws Exception{
        String email=run+"-"+role+"@example.invalid",password=UUID.randomUUID()+"Aa9!";
        String uid=Tasks.await(app.session().auth().createUserWithEmailAndPassword(email,password),60,TimeUnit.SECONDS).getUser().getUid();
        waitSession(uid);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->app.session().signOut());waitSession(null);
        Tasks.await(app.session().auth().signInWithEmailAndPassword(email,password),60,TimeUnit.SECONDS);waitSession(uid);
        assertTrue("A new account must start empty",local(db->db.dao().documents("can201")).isEmpty());
    }
    private <T>T local(edu.xjtlu.csi301.fogmap.data.local.LocalRepository.Work<T> work)throws Exception{
        CompletableFuture<T> f=new CompletableFuture<>();app.local().run(token(),work,f::complete,f::completeExceptionally);return f.get(30,TimeUnit.SECONDS);
    }
    private PersonalDocument save(PersonalDocument d)throws Exception{CompletableFuture<PersonalDocument> f=new CompletableFuture<>();app.local().save(token(),d,f::complete,f::completeExceptionally);return f.get(30,TimeUnit.SECONDS);}
    private Publication.Post read()throws Exception{CompletableFuture<Publication.Post> f=new CompletableFuture<>();app.community().get(token(),run,f::complete,f::completeExceptionally);return f.get(60,TimeUnit.SECONDS);}
    private void publish(Publication.Request request)throws Exception{CompletableFuture<String> f=new CompletableFuture<>();app.community().publish(token(),request,f::complete,f::completeExceptionally);assertEquals("confirmed",f.get(60,TimeUnit.SECONDS));}
    private Publication.Request request(PersonalDocument d,int revision){Publication.Request r=new Publication.Request();r.postId=run;r.documentId=d.id;r.expectedRevision=revision;r.snapshot=Publication.snapshot(d,new HashSet<>(d.nodes.stream().map(n->n.id).toList()),true,"FogMap verification","explanation","reference",List.of(),run,revision);return r;}
    private DocumentReference post(){return app.community().store().collection("posts").document(run);}
    private void denied(com.google.android.gms.tasks.Task<?> task)throws Exception{
        try{Tasks.await(task,45,TimeUnit.SECONDS);fail("Server accepted an unauthorized operation");}catch(ExecutionException e){assertTrue(e.getCause() instanceof FirebaseFirestoreException);assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED,((FirebaseFirestoreException)e.getCause()).getCode());}
    }
    private PersonalDocument savedDocument(String key)throws Exception{return local(db->{LocalRecord r=db.dao().record("liveVerification",run+key);assertNotNull(r);DocumentEntity d=db.dao().document(r.payload);assertNotNull(d);return app.local().gson.fromJson(d.payload,PersonalDocument.class);});}
    private void remember(String key,String document)throws Exception{local(db->{db.dao().putRecord(new LocalRecord("liveVerification",run+key,document));return true;});}
    private List<Publication.Post> listed()throws Exception{CompletableFuture<edu.xjtlu.csi301.fogmap.data.remote.CommunityRepository.Page> f=new CompletableFuture<>();app.community().list(token(),VERSION,null,"explanation",false,null,f::complete,f::completeExceptionally);return f.get(60,TimeUnit.SECONDS).posts();}

    @Test public void realProjectPhase()throws Exception{
        var args=InstrumentationRegistry.getArguments();Assume.assumeTrue("true".equals(args.getString("cloudBackend")));
        assertNotEquals("true",args.getString("emulatorBackend"));app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        assertEquals("fogmap-7f21f",FirebaseApp.getInstance().getOptions().getProjectId());run=args.getString("runId");assertNotNull(run);assertTrue(run.matches("verification-[a-z0-9-]+"));
        switch(args.getString("livePhase","")){
            case "cleanup_ui" -> {
                var docs=Tasks.await(app.community().store().collection("posts").whereEqualTo("authorUid",token().uid()).get(com.google.firebase.firestore.Source.SERVER),45,TimeUnit.SECONDS);
                for(var doc:docs)if(("[UI verification] "+run).equals(doc.getString("title"))&&"published".equals(doc.getString("publicationStatus"))){Publication.Post p=edu.xjtlu.csi301.fogmap.data.remote.CommunityRepository.parse(doc);Publication.Request r=new Publication.Request();r.postId=p.id;r.expectedRevision=p.revision;p.revision++;p.publicationStatus="withdrawn";r.snapshot=Publication.GSON.toJson(p);publish(r);}
            }

            case "author_publish" -> {
                createAccount("author");PersonalDocument d=new PersonalDocument();d.ownerUid=token().uid();d.courseId="can201";d.courseVersionId=VERSION;d.title="[Verification] "+run;d.overallExplanation="Automated two-device verification; this post will be withdrawn.";
                PersonalDocument.Node a=new PersonalDocument.Node(),b=new PersonalDocument.Node();a.title="Test concept A";a.explanation="First public version";b.title="Test concept B";d.nodes.add(a);d.nodes.add(b);PersonalDocument.Edge e=new PersonalDocument.Edge();e.fromNodeId=a.id;e.toNodeId=b.id;e.type="related";d.edges.add(e);
                d=save(d);remember("author",d.id);Publication.Request r=request(d,0);publish(r);publish(r);assertEquals(1,read().revision);
            }
            case "reader_copy_deny" -> {
                InstrumentationRegistry.getInstrumentation().runOnMainSync(()->app.session().signOut());waitSession(null);denied(post().get(Source.SERVER));
                assertFalse(Tasks.await(app.community().store().collection("courseEvents").get(Source.SERVER),45,TimeUnit.SECONDS).isEmpty());
                createAccount("reader");Publication.Post p=read();assertEquals(1,p.revision);assertTrue(listed().stream().anyMatch(x->run.equals(x.id)));
                PersonalDocument copy=save(Publication.copy(p,token().uid()));assertNotEquals(p.payload.nodes.get(0).id,copy.nodes.get(0).id);remember("reader",copy.id);
                denied(post().update(Map.of("title","Unauthorized change","revision",2,"updatedAt",FieldValue.serverTimestamp())));
                Map<String,Object> forged=Tasks.await(post().get(Source.SERVER),45,TimeUnit.SECONDS).getData();forged.put("id",run+"-forged");forged.put("createdAt",FieldValue.serverTimestamp());forged.put("updatedAt",FieldValue.serverTimestamp());denied(app.community().store().collection("posts").document(run+"-forged").set(forged));
                Map<String,Object> ticket=new HashMap<>();ticket.put("id",run);ticket.put("reporterUid",token().uid());ticket.put("targetKind","post");ticket.put("targetId",run);ticket.put("courseVersionId",VERSION);ticket.put("reason","Automated live verification ticket; no user report.");ticket.put("status","open");ticket.put("resolution",null);ticket.put("createdAt",FieldValue.serverTimestamp());ticket.put("updatedAt",FieldValue.serverTimestamp());Tasks.await(app.community().store().collection("feedbackTickets").document(run).set(ticket),45,TimeUnit.SECONDS);
            }
            case "author_update" -> {
                PersonalDocument d=savedDocument("author");d.nodes.get(0).explanation="Second public version";d=save(d);assertEquals("First public version",read().payload.nodes.get(0).explanation);publish(request(d,1));assertEquals(2,read().revision);
                denied(app.community().store().collection("feedbackTickets").document(run).get(Source.SERVER));
            }
            case "reader_updated_copy_independent" -> {assertEquals(2,read().revision);assertEquals("Second public version",read().payload.nodes.get(0).explanation);assertEquals("First public version",savedDocument("reader").nodes.get(0).explanation);}
            case "author_cannot_unhide" -> {assertEquals("hidden",read().moderationStatus);denied(post().update(Map.of("moderationStatus","visible","revision",3,"updatedAt",FieldValue.serverTimestamp())));}
            case "reader_hidden" -> {denied(post().get(Source.SERVER));assertTrue(listed().stream().noneMatch(x->run.equals(x.id)));assertNotNull(savedDocument("reader"));}
            case "author_withdraw" -> {Publication.Post p=read();Publication.Request r=new Publication.Request();r.postId=run;r.expectedRevision=p.revision;p.revision++;p.publicationStatus="withdrawn";r.snapshot=Publication.GSON.toJson(p);publish(r);assertEquals("withdrawn",read().publicationStatus);}
            case "reader_withdrawn" -> {denied(post().get(Source.SERVER));assertTrue(listed().stream().noneMatch(x->run.equals(x.id)));assertEquals("First public version",savedDocument("reader").nodes.get(0).explanation);assertEquals("resolved",Tasks.await(app.community().store().collection("feedbackTickets").document(run).get(Source.SERVER),45,TimeUnit.SECONDS).getString("status"));}
            default -> fail("Unknown live acceptance phase");
        }
    }
}
