package edu.xjtlu.csi301.fogmap;

import android.os.*;
import android.view.*;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.firebase.FirebaseApp;
import edu.xjtlu.csi301.fogmap.data.model.PersonalDocument;
import edu.xjtlu.csi301.fogmap.logic.publishing.Publication;
import edu.xjtlu.csi301.fogmap.ui.MainActivity;
import org.junit.*;
import org.junit.runner.RunWith;
import org.hamcrest.Matcher;
import java.util.concurrent.*;
import static org.junit.Assert.*;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static org.hamcrest.Matchers.allOf;

@RunWith(AndroidJUnit4.class)
public final class LiveCommunityUiTest {
    private static boolean contains(View v,String text){if(v instanceof TextView t&&t.getText().toString().contains(text))return true;if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)if(contains(g.getChildAt(i),text))return true;return false;}
    private static String texts(View v){String s=v instanceof TextView t?t.getText().toString()+"\n":"";if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)s+=texts(g.getChildAt(i));return s;}
    private void waitText(String text){onView(isRoot()).perform(new ViewAction(){public Matcher<View> getConstraints(){return isRoot();}public String getDescription(){return "wait for "+text;}public void perform(UiController ui,View root){long end=SystemClock.uptimeMillis()+45000;while(SystemClock.uptimeMillis()<end){if(contains(root,text))return;ui.loopMainThreadForAtLeast(50);}throw new AssertionError("Missing UI result: "+text+"\nActual screen: "+texts(root));}});}
    private void network(boolean enabled)throws Exception{var ui=InstrumentationRegistry.getInstrumentation().getUiAutomation();for(String kind:new String[]{"wifi","data"})try(var fd=ui.executeShellCommand("svc "+kind+(enabled?" enable":" disable"));var in=new java.io.FileInputStream(fd.getFileDescriptor())){while(in.read()!=-1){}}}
    @Test public void previewPublishBookmarkCopyWithdrawThroughScreens()throws Exception{
        var args=InstrumentationRegistry.getArguments();Assume.assumeTrue("true".equals(args.getString("cloudBackend")));assertEquals("fogmap-7f21f",FirebaseApp.getInstance().getOptions().getProjectId());var inst=InstrumentationRegistry.getInstrumentation();FogMapApp app=(FogMapApp)inst.getTargetContext().getApplicationContext();var token=app.session().token();assertNotNull(token.uid());
        PersonalDocument d=new PersonalDocument();d.ownerUid=token.uid();d.courseId="can201";d.courseVersionId="can201-2025-26-s1";d.title="[UI verification] "+args.getString("runId");d.overallExplanation="Explicitly selected test text; withdrawn after verification.";CompletableFuture<PersonalDocument> saved=new CompletableFuture<>();app.local().save(token,d,saved::complete,saved::completeExceptionally);String original=saved.get(20,TimeUnit.SECONDS).id;
        try(var activity=ActivityScenario.launch(MainActivity.class)){
            waitText("CAN201");activity.onActivity(a->{Bundle b=new Bundle();b.putString("courseId","can201");b.putString("documentId",original);a.navigate(R.id.personal,b);});waitText(app.getString(R.string.saved));
            onView(withContentDescription(androidx.appcompat.R.string.abc_action_menu_overflow_description)).perform(click());onView(withText(R.string.share_map_community)).perform(click());waitText(app.getString(R.string.publication_scope));onView(allOf(withText(R.string.preview),isAssignableFrom(android.widget.Button.class))).perform(scrollTo(),click());waitText(app.getString(R.string.public_notice));activity.recreate();waitText(app.getString(R.string.public_notice));boolean disconnect="true".equals(args.getString("transportOffline"));
            CountDownLatch release=new CountDownLatch(1);
            try{
                if(disconnect){CountDownLatch queued=new CountDownLatch(1);app.io().execute(()->{queued.countDown();try{release.await(20,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}});assertTrue(queued.await(10,TimeUnit.SECONDS));}
                onView(withText(R.string.publish)).perform(scrollTo(),click());
                if(disconnect){network(false);long end=SystemClock.elapsedRealtime()+10000;while(app.community().online()&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(50);assertFalse(app.community().online());release.countDown();waitText(app.getString(R.string.retry));activity.recreate();waitText(app.getString(R.string.publication_pending));network(true);end=SystemClock.elapsedRealtime()+20000;while(!app.community().online()&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(100);assertTrue(app.community().online());onView(withText(R.string.refresh)).perform(scrollTo(),click());}
                waitText(app.getString(R.string.publication_confirmed));
            }finally{release.countDown();if(disconnect)network(true);}
            CompletableFuture<String> requestId=new CompletableFuture<>();app.local().run(token,db->{long count=db.dao().records("publication").stream().map(row->Publication.GSON.fromJson(row.payload,Publication.Request.class)).filter(r->original.equals(r.documentId)).count();assertEquals(1,count);for(var row:db.dao().records("publication")){Publication.Request r=Publication.GSON.fromJson(row.payload,Publication.Request.class);if(original.equals(r.documentId))return r.postId;}throw new AssertionError("Publication request was not persisted");},requestId::complete,requestId::completeExceptionally);String postId=requestId.get(20,TimeUnit.SECONDS);
            activity.onActivity(a->{Bundle b=new Bundle();b.putString("courseId","can201");b.putString("postId",postId);a.navigate(R.id.community,b);});waitText(d.title);onView(withContentDescription(R.string.bookmark)).perform(scrollTo(),click());
            onView(withContentDescription(R.string.shared_note_actions)).perform(scrollTo(),click());
            onView(withText(R.string.copy_post)).perform(click());waitText(app.getString(R.string.local_short));waitText(app.getString(R.string.saved));Espresso.pressBack();waitText(d.title);
            onView(withContentDescription(R.string.remove_bookmark)).perform(scrollTo(),click());
            onView(withContentDescription(R.string.shared_note_actions)).perform(scrollTo(),click());
            onView(withText(R.string.withdraw)).perform(click());onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());waitText(app.getString(R.string.publication_confirmed));
            CompletableFuture<Publication.Post> publicPost=new CompletableFuture<>();app.community().get(token,postId,publicPost::complete,publicPost::completeExceptionally);assertEquals("withdrawn",publicPost.get(45,TimeUnit.SECONDS).publicationStatus);
            CompletableFuture<Boolean> localCheck=new CompletableFuture<>();app.local().run(token,db->db.dao().record("bookmark",postId)==null&&db.dao().documents("can201").stream().anyMatch(x->!original.equals(x.id)&&x.title.equals(d.title)),localCheck::complete,localCheck::completeExceptionally);assertTrue(localCheck.get(20,TimeUnit.SECONDS));
        }
    }
}
