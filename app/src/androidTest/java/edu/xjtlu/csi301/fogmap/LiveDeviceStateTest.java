package edu.xjtlu.csi301.fogmap;

import android.app.NotificationManager;
import android.os.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.firebase.FirebaseApp;
import edu.xjtlu.csi301.fogmap.data.local.*;
import edu.xjtlu.csi301.fogmap.data.model.*;
import edu.xjtlu.csi301.fogmap.ui.MainActivity;
import org.junit.*;
import org.junit.runner.RunWith;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;

/** Split phases allow an actual adb reboot and permission revocation between assertions. */
@RunWith(AndroidJUnit4.class)
public final class LiveDeviceStateTest {
    private FogMapApp app;private String run;
    public static class State {public String document,event;}
    private <T>T local(edu.xjtlu.csi301.fogmap.data.local.LocalRepository.Work<T> work)throws Exception{
        CompletableFuture<T> f=new CompletableFuture<>();app.local().run(app.session().token(),work,f::complete,f::completeExceptionally);return f.get(30,TimeUnit.SECONDS);
    }
    private State state()throws Exception{return local(db->app.local().gson.fromJson(db.dao().record("liveVerification",run+"device").payload,State.class));}
    private Set<String> scheduled(){return app.getSharedPreferences("scheduled-identities",0).getStringSet("active",Set.of());}
    private void settleScheduling()throws Exception{
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->app.alarms().reconcile());app.io().submit(()->{}).get(20,TimeUnit.SECONDS);InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }
    private void awaitUi(java.util.function.BooleanSupplier condition,String message)throws Exception{
        long end=SystemClock.elapsedRealtime()+15000;while(SystemClock.elapsedRealtime()<end){AtomicBoolean ready=new AtomicBoolean();InstrumentationRegistry.getInstrumentation().runOnMainSync(()->ready.set(condition.getAsBoolean()));if(ready.get())return;SystemClock.sleep(50);}fail(message);
    }
    @Test public void deviceLifecyclePhase()throws Exception{
        var args=InstrumentationRegistry.getArguments();Assume.assumeTrue("true".equals(args.getString("cloudBackend")));app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();assertEquals("fogmap-7f21f",FirebaseApp.getInstance().getOptions().getProjectId());run=args.getString("runId");assertTrue(run!=null&&run.startsWith("verification-"));
        assertNotNull("Use the signed-in verification account",app.session().token().uid());assertNotNull(local(db->db.dao().record("liveVerification",run+args.getString("deviceRole","author"))));
        var inst=InstrumentationRegistry.getInstrumentation();
        switch(args.getString("devicePhase","")){
            case "prepare_reboot" -> {
                if(Build.VERSION.SDK_INT>=33)inst.getUiAutomation().grantRuntimePermission(app.getPackageName(),android.Manifest.permission.POST_NOTIFICATIONS);
                PersonalDocument d=new PersonalDocument();d.ownerUid=app.session().token().uid();d.courseId="can201";d.courseVersionId="can201-2025-26-s1";d.title="Saved before device restart";CompletableFuture<PersonalDocument> saved=new CompletableFuture<>();app.local().save(app.session().token(),d,saved::complete,saved::completeExceptionally);d=saved.get(15,TimeUnit.SECONDS);d.title="Recovered unsaved restart draft";d.overallExplanation="This private draft must survive a real device reboot.";CompletableFuture<Boolean> draft=new CompletableFuture<>();app.local().draft(app.session().token(),d,draft::complete,draft::completeExceptionally);draft.get(15,TimeUnit.SECONDS);
                ScheduleData.PersonalEvent event=new ScheduleData.PersonalEvent();event.ownerUid=d.ownerUid;event.title="Verification reboot reminder";event.startAt=System.currentTimeMillis()+15*60000+90000;
                ScheduleData.Preference preference=new ScheduleData.Preference();preference.eventId=event.id;preference.ownerUid=d.ownerUid;preference.reminderEnabled=true;preference.leadMinutes=15;
                State state=new State();state.document=d.id;state.event=event.id;local(db->{db.dao().putRecord(new LocalRecord("personalEvent",event.id,app.local().gson.toJson(event)));db.dao().putRecord(new LocalRecord("eventPreference",event.id,app.local().gson.toJson(preference)));db.dao().putRecord(new LocalRecord("liveVerification",run+"device",app.local().gson.toJson(state)));return true;});settleScheduling();assertTrue(scheduled().stream().anyMatch(s->s.contains(event.id)));
            }
            case "after_reboot" -> {
                State state=state();assertEquals("Saved before device restart",local(db->db.dao().document(state.document)).title);assertTrue(local(db->db.dao().draft(state.document)).payload.contains("Recovered unsaved restart draft"));
                assertNotNull("Independent observer must verify notification delivery first",local(db->db.dao().record("delivered",state.event+":1")));
                try(var activity=ActivityScenario.launch(MainActivity.class)){activity.onActivity(a->{Bundle b=new Bundle();b.putString("courseId","can201");b.putString("documentId",state.document);a.navigate(R.id.personal,b);});
                    awaitUi(()->{var resumed=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED);for(var a:resumed)if(a instanceof MainActivity){var host=(androidx.navigation.fragment.NavHostFragment)((MainActivity)a).getSupportFragmentManager().findFragmentById(R.id.nav_host);var f=host.getChildFragmentManager().getPrimaryNavigationFragment();return f instanceof edu.xjtlu.csi301.fogmap.ui.personal.PersonalFragment&&new androidx.lifecycle.ViewModelProvider(f).get(edu.xjtlu.csi301.fogmap.ui.personal.EditorViewModel.class).loaded;}return false;},"Personal editor did not open");
                    onView(withText(R.string.restore)).inRoot(isDialog()).perform(click());onView(withHint(R.string.title)).check(matches(withText("Recovered unsaved restart draft")));
                }
            }
            case "permission_denied" -> {assertFalse(app.alarms().permitted());settleScheduling();assertTrue(scheduled().isEmpty());assertNotNull(state());try(var activity=ActivityScenario.launch(MainActivity.class)){activity.onActivity(a->a.navigate(R.id.schedule,null));}}
            case "reschedule_cancel_signout" -> {
                State state=state();local(db->{ScheduleData.PersonalEvent event=app.local().gson.fromJson(db.dao().record("personalEvent",state.event).payload,ScheduleData.PersonalEvent.class);event.startAt=System.currentTimeMillis()+3600000;event.revision++;db.dao().putRecord(new LocalRecord("personalEvent",state.event,app.local().gson.toJson(event)));return true;});settleScheduling();assertTrue(scheduled().stream().anyMatch(s->s.endsWith(state.event+"/2")));assertTrue(scheduled().stream().noneMatch(s->s.endsWith(state.event+"/1")));
                local(db->{ScheduleData.PersonalEvent event=app.local().gson.fromJson(db.dao().record("personalEvent",state.event).payload,ScheduleData.PersonalEvent.class);event.status="cancelled";event.revision++;db.dao().putRecord(new LocalRecord("personalEvent",state.event,app.local().gson.toJson(event)));return true;});settleScheduling();assertTrue(scheduled().isEmpty());
                var old=app.session().token();inst.runOnMainSync(()->app.session().signOut());assertTrue(scheduled().isEmpty());assertEquals(0,app.getSystemService(NotificationManager.class).getActiveNotifications().length);AtomicBoolean stale=new AtomicBoolean();app.local().run(old,db->{stale.set(true);return true;},v->{},e->{});app.io().submit(()->{}).get(15,TimeUnit.SECONDS);assertFalse(stale.get());
            }
            default -> fail("Unknown device lifecycle phase");
        }
    }
}
