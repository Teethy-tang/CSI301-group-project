package edu.xjtlu.csi301.fogmap;

import android.os.*;
import androidx.lifecycle.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import edu.xjtlu.csi301.fogmap.data.model.PersonalDocument;
import edu.xjtlu.csi301.fogmap.ui.MainActivity;
import edu.xjtlu.csi301.fogmap.ui.personal.*;
import org.junit.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static androidx.test.espresso.action.ViewActions.*;

public final class RecoveryUiTest {
    private final android.app.Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private void await(java.util.function.BooleanSupplier check)throws Exception{long end=SystemClock.elapsedRealtime()+15000;while(SystemClock.elapsedRealtime()<end){AtomicBoolean result=new AtomicBoolean();inst.runOnMainSync(()->result.set(check.getAsBoolean()));if(result.get())return;SystemClock.sleep(50);}fail("Recovery condition was not reached");}
    private EditorViewModel editor(MainActivity a){var host=(androidx.navigation.fragment.NavHostFragment)a.getSupportFragmentManager().findFragmentById(R.id.nav_host);var fragment=host.getChildFragmentManager().getPrimaryNavigationFragment();return fragment instanceof PersonalFragment?new ViewModelProvider(fragment).get(EditorViewModel.class):null;}
    @Test public void rotationDuringQueuedSaveKeepsRevisionAndLaterEdits()throws Exception{
        Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("cloudBackend")));FogMapApp app=(FogMapApp)inst.getTargetContext().getApplicationContext();var token=app.session().token();assertNotNull(token.uid());
        PersonalDocument d=new PersonalDocument();d.ownerUid=token.uid();d.courseId="can201";d.courseVersionId="can201-2025-26-s1";d.title="Rotation save verification";CompletableFuture<PersonalDocument> saved=new CompletableFuture<>();app.local().save(token,d,saved::complete,saved::completeExceptionally);String id=saved.get(15,TimeUnit.SECONDS).id;
        CountDownLatch release=new CountDownLatch(1);
        try(var activity=ActivityScenario.launch(MainActivity.class)){
            await(()->!app.courses().state().getValue().loading());AtomicReference<MainActivity> current=new AtomicReference<>();activity.onActivity(a->{current.set(a);Bundle b=new Bundle();b.putString("courseId","can201");b.putString("documentId",id);a.navigate(R.id.personal,b);});await(()->editor(current.get())!=null&&editor(current.get()).loaded);
            onView(withHint(R.string.title)).perform(scrollTo(),replaceText("First queued save"),closeSoftKeyboard());CountDownLatch blocked=new CountDownLatch(1);app.io().execute(()->{blocked.countDown();try{release.await(20,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}});assertTrue(blocked.await(10,TimeUnit.SECONDS));
            onView(withText(R.string.save)).perform(scrollTo(),click());activity.recreate();activity.onActivity(current::set);release.countDown();await(()->editor(current.get())!=null&&!editor(current.get()).saving&&!editor(current.get()).dirty&&editor(current.get()).document.revision==2);
            onView(withHint(R.string.title)).perform(scrollTo(),replaceText("Edited after rotation"),closeSoftKeyboard());onView(withText(R.string.save)).perform(scrollTo(),click());await(()->!editor(current.get()).dirty&&editor(current.get()).document.revision==3);
            CompletableFuture<String> title=new CompletableFuture<>();app.local().run(token,db->db.dao().document(id).title,title::complete,title::completeExceptionally);assertEquals("Edited after rotation",title.get(15,TimeUnit.SECONDS));
        }finally{release.countDown();}
    }
    @Test public void corruptPdfCacheReportsFailureThenRetryRebuildsFromBundledSource()throws Exception{
        FogMapApp app=(FogMapApp)inst.getTargetContext().getApplicationContext();await(()->!app.courses().state().getValue().loading());var course=app.courses().get("can201");var material=course.materials.stream().filter(m->m.pdfPath!=null).findFirst().orElseThrow();File dir=new File(app.getCacheDir(),"pdf");dir.mkdirs();File cached=new File(dir,material.sha256+".pdf");try(var out=new FileOutputStream(cached)){out.write("invalid cached PDF".getBytes(java.nio.charset.StandardCharsets.UTF_8));}
        try (var activity = ActivityScenario.launch(MainActivity.class)) {
            activity.onActivity(screen -> {
                Bundle args = new Bundle();
                args.putString("courseId", course.course.id);
                args.putString("materialId", material.id);
                args.putInt("page", 2);
                screen.navigate(R.id.reader, args);
            });
            AtomicReference<MainActivity> screen = new AtomicReference<>();
            activity.onActivity(screen::set);
            await(() -> screen.get().findViewById(R.id.reader_retry) != null
                    && screen.get().findViewById(R.id.reader_retry).isShown());
            assertFalse(cached.exists());
            onView(withId(R.id.reader_retry)).perform(click());
            String page = app.getString(R.string.reader_page_indicator, 2, material.pageCount);
            await(() -> screen.get().findViewById(R.id.page_label) instanceof android.widget.TextView indicator
                    && indicator.getText().toString().equals(page));
            assertTrue(cached.length() > 512);
        }
    }
}
