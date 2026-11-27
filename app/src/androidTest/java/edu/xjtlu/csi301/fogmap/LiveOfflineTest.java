package edu.xjtlu.csi301.fogmap;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.firebase.FirebaseApp;
import edu.xjtlu.csi301.fogmap.data.model.PersonalDocument;
import edu.xjtlu.csi301.fogmap.logic.publishing.Publication;
import org.junit.*;
import org.junit.runner.RunWith;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class LiveOfflineTest {
    @Test public void offlineWorkAndReconnectDoNotPublishAutomatically()throws Exception{
        var args=InstrumentationRegistry.getArguments();Assume.assumeTrue("true".equals(args.getString("cloudBackend")));FogMapApp app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();assertEquals("fogmap-7f21f",FirebaseApp.getInstance().getOptions().getProjectId());var token=app.session().token();assertNotNull(token.uid());String run=args.getString("runId");assertTrue(run!=null&&run.startsWith("verification-"));
        if("reconnected".equals(args.getString("offlinePhase"))){assertTrue(app.community().online());CompletableFuture<Publication.Post> f=new CompletableFuture<>();app.community().get(token,run+"-offline",f::complete,f::completeExceptionally);assertNull(f.get(45,TimeUnit.SECONDS));return;}
        assertFalse("Disable both Wi-Fi and mobile data on the dedicated test device",app.community().online());CompletableFuture<PersonalDocument> existing=new CompletableFuture<>();app.local().run(token,db->{var marker=db.dao().record("liveVerification",run+"reader");assertNotNull(marker);return app.local().gson.fromJson(db.dao().document(marker.payload).payload,PersonalDocument.class);},existing::complete,existing::completeExceptionally);PersonalDocument d=existing.get(15,TimeUnit.SECONDS);String retained=d.nodes.get(0).explanation;
        Publication.Request r=new Publication.Request();r.postId=run+"-offline";r.documentId=d.id;r.snapshot=Publication.snapshot(d,new HashSet<>(d.nodes.stream().map(n->n.id).toList()),true,"Offline verification","explanation","reference",List.of(),r.postId,0);CompletableFuture<Throwable> rejected=new CompletableFuture<>();app.community().publish(token,r,s->rejected.complete(new AssertionError("Offline publication accepted")),rejected::complete);assertTrue(rejected.get(5,TimeUnit.SECONDS) instanceof IllegalStateException);assertEquals(retained,d.nodes.get(0).explanation);
        d.overallExplanation="Private edit completed without a network connection.";CompletableFuture<PersonalDocument> saved=new CompletableFuture<>();app.local().save(token,d,saved::complete,saved::completeExceptionally);assertEquals(d.overallExplanation,saved.get(15,TimeUnit.SECONDS).overallExplanation);
    }
}
