package edu.xjtlu.csi301.fogmap;

import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.hamcrest.Matcher;
import edu.xjtlu.csi301.fogmap.ui.MainActivity;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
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
    @Test public void learnersCanStartAndReplyToACourseDiscussion() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String password = suffix + "Aa9!";
        String firstEmail = "discussion-a-" + suffix + "@example.invalid";
        String secondEmail = "discussion-b-" + suffix + "@example.invalid";
        String title = "DNS cache question " + suffix;
        String question = "What happens when the cache entry expires?";
        String reply = "The resolver requests a fresh record.";

        try (var activity = ActivityScenario.launch(MainActivity.class)) {
            createLearner(firstEmail, password);
            openDiscussions(activity);
            onView(withText(R.string.discussion_new)).perform(click());
            onView(withHint(R.string.discussion_title)).perform(scrollTo(), replaceText(title), closeSoftKeyboard());
            onView(withHint(R.string.discussion_body)).perform(scrollTo(), replaceText(question), closeSoftKeyboard());
            onView(withText(R.string.discussion_publish_topic)).perform(scrollTo(), click());
            awaitText(question);

            createLearner(secondEmail, password);
            openDiscussions(activity);
            awaitText(title);
            onView(withText(title)).perform(scrollTo(), click());
            awaitText(question);
            onView(withText(R.string.discussion_reply)).perform(scrollTo(), click());
            onView(withHint(R.string.discussion_reply_body)).perform(scrollTo(), replaceText(reply), closeSoftKeyboard());
            onView(withText(R.string.discussion_publish_reply)).perform(scrollTo(), click());
            awaitText(reply);

            var first = Tasks.await(app.session().auth().signInWithEmailAndPassword(firstEmail, password),
                    20, TimeUnit.SECONDS).getUser();
            session(first.getUid());
            openDiscussions(activity);
            awaitText(title);
            onView(withText(title)).perform(scrollTo(), click());
            awaitText(reply);
            var instrumentation = InstrumentationRegistry.getInstrumentation();
            var image = instrumentation.getUiAutomation().takeScreenshot();
            var screenshot = new java.io.File(instrumentation.getTargetContext()
                    .getExternalFilesDir(null), "discussion-preview.png");
            try (var output = new java.io.FileOutputStream(screenshot)) {
                assertTrue(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output));
            } finally {
                image.recycle();
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> app.session().signOut());
            session(null);
        }
    }

    private void createLearner(String email, String password) throws Exception {
        var user = Tasks.await(app.session().auth().createUserWithEmailAndPassword(email, password),
                20, TimeUnit.SECONDS).getUser();
        session(user.getUid());
    }

    private void openDiscussions(ActivityScenario<MainActivity> activity) {
        activity.onActivity(main -> {
            Bundle args = new Bundle();
            args.putString("courseId", "can201");
            main.navigate(R.id.community, args);
        });
        awaitText(app.getString(R.string.discussions));
        onView(withText(R.string.discussions)).perform(scrollTo(), click());
    }

    private void awaitText(String value) {
        onView(isRoot()).perform(new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isRoot(); }
            @Override public String getDescription() { return "wait for confirmed discussion content"; }
            @Override public void perform(UiController ui, View root) {
                long end = SystemClock.uptimeMillis() + 15_000;
                while (SystemClock.uptimeMillis() < end) {
                    if (containsText(root, value)) return;
                    ui.loopMainThreadForAtLeast(50);
                }
                fail("Discussion text did not arrive: " + value);
            }
        });
    }

    private static boolean containsText(View view, String value) {
        if (view instanceof TextView text && value.contentEquals(text.getText().toString())) return true;
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                if (containsText(group.getChildAt(i), value)) return true;
            }
        }
        return false;
    }

}
