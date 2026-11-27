package edu.xjtlu.csi301.fogmap;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.*;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import edu.xjtlu.csi301.fogmap.data.remote.AccountSession;
import edu.xjtlu.csi301.fogmap.data.model.PersonalDocument;
import edu.xjtlu.csi301.fogmap.logic.publishing.Publication;

@RunWith(AndroidJUnit4.class)
public class EmulatorAccountTest {
    private FogMapApp app;
    @Before public void explicitLocalBackendOnly(){Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("emulatorBackend")));app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();}
    private AccountSession.Token session(String uid)throws Exception{CountDownLatch ready=new CountDownLatch(1);InstrumentationRegistry.getInstrumentation().runOnMainSync(()->app.session().state().observeForever(new androidx.lifecycle.Observer<AccountSession.Token>(){public void onChanged(AccountSession.Token t){if(Objects.equals(t.uid(),uid)){app.session().state().removeObserver(this);ready.countDown();}}}));assertTrue(ready.await(15,TimeUnit.SECONDS));return app.session().token();}
    private <T>T local(AccountSession.Token token,edu.xjtlu.csi301.fogmap.data.local.LocalRepository.Work<T> work)throws Exception{CompletableFuture<T> result=new CompletableFuture<>();app.local().run(token,work,result::complete,result::completeExceptionally);return result.get(15,TimeUnit.SECONDS);}
    @Test public void twoAuthenticatedAccountsHaveIndependentLocalDataAndPublishedCopies()throws Exception{
        String suffix=UUID.randomUUID().toString(),emailA="alice-"+suffix+"@example.invalid",emailB="bob-"+suffix+"@example.invalid",password=UUID.randomUUID()+"Aa9!";
        String alice=Tasks.await(app.session().auth().createUserWithEmailAndPassword(emailA,password),20,TimeUnit.SECONDS).getUser().getUid();var a=session(alice);assertTrue(local(a,db->db.dao().documents("can201")).isEmpty());
        PersonalDocument d=new PersonalDocument();d.ownerUid=alice;d.courseId="can201";d.courseVersionId="can201-2025-26-s1";d.title="Emulator test only";d.overallExplanation="Independently copied public text";
        CompletableFuture<PersonalDocument> saved=new CompletableFuture<>();app.local().save(a,d,saved::complete,saved::completeExceptionally);PersonalDocument original=saved.get(15,TimeUnit.SECONDS);
        Publication.Request request=new Publication.Request();request.postId=UUID.randomUUID().toString();request.documentId=original.id;request.snapshot=Publication.snapshot(original,Set.of(),true,"Test Alice","explanation","reference",List.of(),request.postId,0);
        CompletableFuture<String> publish=new CompletableFuture<>();app.community().publish(a,request,publish::complete,publish::completeExceptionally);assertEquals("confirmed",publish.get(20,TimeUnit.SECONDS));
        String bob=Tasks.await(app.session().auth().createUserWithEmailAndPassword(emailB,password),20,TimeUnit.SECONDS).getUser().getUid();var b=session(bob);assertTrue(local(b,db->db.dao().documents("can201")).isEmpty());
        AtomicBoolean staleWork=new AtomicBoolean();app.local().run(a,db->{staleWork.set(true);return true;},ignored->{},ignored->{});app.io().submit(()->{}).get(10,TimeUnit.SECONDS);assertFalse(staleWork.get());
        CompletableFuture<Publication.Post> read=new CompletableFuture<>();app.community().get(b,request.postId,read::complete,read::completeExceptionally);Publication.Post publicPost=read.get(20,TimeUnit.SECONDS);PersonalDocument copy=Publication.copy(publicPost,bob);assertNotEquals(original.id,copy.id);assertEquals(bob,copy.ownerUid);
        CompletableFuture<PersonalDocument> copied=new CompletableFuture<>();app.local().save(b,copy,copied::complete,copied::completeExceptionally);copied.get(15,TimeUnit.SECONDS);assertEquals(1,local(b,db->db.dao().documents("can201")).size());
        Tasks.await(app.session().auth().signInWithEmailAndPassword(emailA,password),20,TimeUnit.SECONDS);var a2=session(alice);assertNotEquals(a.generation(),a2.generation());assertEquals(original.id,local(a2,db->db.dao().documents("can201")).get(0).id);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->app.session().signOut());session(null);
    }
}
