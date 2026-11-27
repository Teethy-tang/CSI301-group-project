package edu.xjtlu.csi301.fogmap;

import android.app.NotificationManager;
import android.os.Build;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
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
        ScheduleData.PersonalEvent event=new ScheduleData.PersonalEvent();event.ownerUid=uid;event.title="Disposable emulator reminder test";event.startAt=System.currentTimeMillis()+15*60000+7000;ScheduleData.Preference preference=new ScheduleData.Preference();preference.ownerUid=uid;preference.eventId=event.id;preference.reminderEnabled=true;preference.leadMinutes=15;
        CompletableFuture<Boolean> saved=new CompletableFuture<>();app.local().run(token,db->{db.dao().putRecord(new LocalRecord("personalEvent",event.id,app.local().gson.toJson(event)));db.dao().putRecord(new LocalRecord("eventPreference",event.id,app.local().gson.toJson(preference)));return true;},saved::complete,saved::completeExceptionally);saved.get(10,TimeUnit.SECONDS);inst.runOnMainSync(()->app.alarms().reconcile());
        NotificationManager notifications=app.getSystemService(NotificationManager.class);long deadline=SystemClock.elapsedRealtime()+90000;boolean found=false;while(SystemClock.elapsedRealtime()<deadline){if(Arrays.stream(notifications.getActiveNotifications()).anyMatch(n->event.id.equals(n.getTag()))){found=true;break;}SystemClock.sleep(100);}assertTrue("Scheduled background reminder was not delivered within 90 seconds",found);
        CompletableFuture<Boolean> completed=new CompletableFuture<>();app.local().run(token,db->{event.status="completed";event.revision++;db.dao().putRecord(new LocalRecord("personalEvent",event.id,app.local().gson.toJson(event)));return true;},completed::complete,completed::completeExceptionally);completed.get(10,TimeUnit.SECONDS);inst.runOnMainSync(()->app.alarms().reconcile());assertEquals(0,notifications.getActiveNotifications().length);
        inst.runOnMainSync(()->app.session().signOut());
    }
}
