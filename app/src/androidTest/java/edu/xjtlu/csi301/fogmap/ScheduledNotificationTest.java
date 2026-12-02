package edu.xjtlu.csi301.fogmap;

import android.app.NotificationManager;
import android.os.Build;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.NoMatchingViewException;
import edu.xjtlu.csi301.fogmap.logic.schedule.SchedulePresentation;
import edu.xjtlu.csi301.fogmap.ui.MainActivity;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.util.*;
import java.util.concurrent.*;
import edu.xjtlu.csi301.fogmap.data.model.ScheduleData;
import edu.xjtlu.csi301.fogmap.data.local.LocalRecord;

@RunWith(AndroidJUnit4.class)
public class ScheduledNotificationTest {
    @Test public void oneShotAlarmFiresInBackgroundAndCompletionCancelsIt()throws Exception{
        Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("emulatorBackend")));
        var inst=InstrumentationRegistry.getInstrumentation();FogMapApp app=(FogMapApp)inst.getTargetContext().getApplicationContext();
        if(Build.VERSION.SDK_INT>=33)inst.getUiAutomation().grantRuntimePermission(app.getPackageName(),android.Manifest.permission.POST_NOTIFICATIONS);
        String uid=Tasks.await(app.session().auth().createUserWithEmailAndPassword("alarm-"+UUID.randomUUID()+"@example.invalid",UUID.randomUUID()+"Aa9!"),20,TimeUnit.SECONDS).getUser().getUid();
        CountDownLatch signedIn=new CountDownLatch(1);inst.runOnMainSync(()->app.session().state().observeForever(new androidx.lifecycle.Observer<edu.xjtlu.csi301.fogmap.data.remote.AccountSession.Token>(){public void onChanged(edu.xjtlu.csi301.fogmap.data.remote.AccountSession.Token t){if(uid.equals(t.uid())){app.session().state().removeObserver(this);signedIn.countDown();}}}));assertTrue(signedIn.await(10,TimeUnit.SECONDS));var token=app.session().token();
        ScheduleData.PersonalEvent event=new ScheduleData.PersonalEvent();event.ownerUid=uid;event.title="Disposable emulator reminder test";ScheduleData.Preference preference=new ScheduleData.Preference();preference.ownerUid=uid;preference.eventId=event.id;preference.reminderEnabled=true;preference.leadMinutes=15;
        var course = app.courses().get("can201");
        if (course == null) {
            CountDownLatch loaded = new CountDownLatch(1);
            inst.runOnMainSync(() -> app.courses().state().observeForever(new androidx.lifecycle.Observer<>() {
                @Override public void onChanged(edu.xjtlu.csi301.fogmap.data.preset.CourseRepository.State state) {
                    if (!state.loading()) {
                        app.courses().state().removeObserver(this);
                        loaded.countDown();
                    }
                }
            }));
            assertTrue(loaded.await(10, TimeUnit.SECONDS));
            course = app.courses().get("can201");
        }
        assertNotNull(course);
        assertFalse(course.course.scheduleEnabled);
        event.courseId = course.course.id;
        event.courseVersionId = course.course.courseVersionId;
        event.startAt = System.currentTimeMillis() + 15 * 60_000 + 7_000;
        CompletableFuture<Boolean> saved=new CompletableFuture<>();app.local().run(token,db->{db.dao().putRecord(new LocalRecord("personalEvent",event.id,app.local().gson.toJson(event)));db.dao().putRecord(new LocalRecord("eventPreference",event.id,app.local().gson.toJson(preference)));return true;},saved::complete,saved::completeExceptionally);saved.get(10,TimeUnit.SECONDS);inst.runOnMainSync(()->app.alarms().reconcile());
        NotificationManager notifications=app.getSystemService(NotificationManager.class);long deadline=SystemClock.elapsedRealtime()+90000;boolean found=false;while(SystemClock.elapsedRealtime()<deadline){if(Arrays.stream(notifications.getActiveNotifications()).anyMatch(n->event.id.equals(n.getTag()))){found=true;break;}SystemClock.sleep(100);}assertTrue("Scheduled background reminder was not delivered within 90 seconds",found);
        LocalDate today = LocalDate.now(SchedulePresentation.CALENDAR_ZONE);
        LocalDate date = Instant.ofEpochMilli(event.startAt).atZone(SchedulePresentation.CALENDAR_ZONE).toLocalDate();
        String dateDescription = date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH));
        String activeDay = app.getString(R.string.calendar_active_day, dateDescription);
        try (var activity = ActivityScenario.launch(MainActivity.class)) {
            activity.onActivity(screen -> screen.navigate(R.id.schedule, null));
            boolean otherMonth = !YearMonth.from(date).equals(YearMonth.from(today));
            awaitDescription(otherMonth ? app.getString(R.string.calendar_next) : activeDay);
            if (otherMonth) onView(withContentDescription(R.string.calendar_next)).perform(click());
            awaitDescription(activeDay);
            onView(withContentDescription(activeDay)).perform(scrollTo(), click());
            onView(withText(event.title)).perform(scrollTo()).check(matches(isDisplayed()));
        }
        CompletableFuture<Boolean> completed=new CompletableFuture<>();app.local().run(token,db->{event.status="completed";event.revision++;db.dao().putRecord(new LocalRecord("personalEvent",event.id,app.local().gson.toJson(event)));return true;},completed::complete,completed::completeExceptionally);completed.get(10,TimeUnit.SECONDS);inst.runOnMainSync(()->app.alarms().reconcile());assertEquals(0,notifications.getActiveNotifications().length);
        inst.runOnMainSync(()->app.session().signOut());
    }
    private void awaitDescription(String description) {
        long deadline = SystemClock.elapsedRealtime() + 10_000;
        while (true) {
            try {
                onView(withContentDescription(description)).check(matches(isDisplayed()));
                return;
            } catch (NoMatchingViewException pending) {
                if (SystemClock.elapsedRealtime() >= deadline) throw pending;
                SystemClock.sleep(100);
            }
        }
    }
}
