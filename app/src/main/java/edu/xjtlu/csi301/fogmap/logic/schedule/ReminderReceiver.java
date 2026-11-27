package edu.xjtlu.csi301.fogmap.logic.schedule;
import android.content.*;
import edu.xjtlu.csi301.fogmap.FogMapApp;
public final class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){PendingResult pending=goAsync();FogMapApp app=(FogMapApp)context.getApplicationContext();
        java.util.concurrent.atomic.AtomicBoolean finished=new java.util.concurrent.atomic.AtomicBoolean();Runnable finish=()->{if(finished.compareAndSet(false,true))pending.finish();};new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(finish,8000);
        // Course assets are loaded on the same serial executor before this task.
        app.io().execute(()->new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{if("edu.xjtlu.csi301.fogmap.REMINDER".equals(intent.getAction()))app.alarms().receive(intent.getData(),finish);else app.alarms().reconcile(finish);}));
    }
}
