package edu.xjtlu.csi301.fogmap.logic.schedule;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import androidx.core.app.*;
import androidx.core.content.ContextCompat;
import edu.xjtlu.csi301.fogmap.*;
import edu.xjtlu.csi301.fogmap.data.local.*;
import edu.xjtlu.csi301.fogmap.data.model.*;
import edu.xjtlu.csi301.fogmap.ui.MainActivity;
import java.util.*;

public final class AlarmScheduler {
    public static final String CHANNEL="study-events";
    private final FogMapApp app;private final AlarmManager manager;private final android.content.SharedPreferences index;
    private long scheduleGeneration;
    private record Delivery(ScheduleData.Item item,String note){}
    public AlarmScheduler(FogMapApp app){this.app=app;manager=app.getSystemService(AlarmManager.class);index=app.getSharedPreferences("scheduled-identities",0);NotificationChannel channel=new NotificationChannel(CHANNEL,app.getString(R.string.notification_channel),NotificationManager.IMPORTANCE_DEFAULT);channel.setDescription(app.getString(R.string.notification_description));channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);app.getSystemService(NotificationManager.class).createNotificationChannel(channel);app.session().onCleanup(this::cancelAll);}
    public boolean permitted(){return (Build.VERSION.SDK_INT<33||ContextCompat.checkSelfPermission(app,Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)&&NotificationManagerCompat.from(app).areNotificationsEnabled();}
    private PendingIntent pending(String uri){Intent intent=new Intent(app,ReminderReceiver.class).setAction("edu.xjtlu.csi301.fogmap.REMINDER").setData(Uri.parse(uri));return PendingIntent.getBroadcast(app,0,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    public void cancelAll(){scheduleGeneration++;for(String uri:index.getStringSet("active",Set.of()))manager.cancel(pending(uri));index.edit().remove("active").apply();app.getSystemService(NotificationManager.class).cancelAll();}
    public void reconcile(){reconcile(()->{});}
    public void reconcile(Runnable finished){var token=app.session().token();cancelAll();long generation=scheduleGeneration;if(token.uid()==null){finished.run();return;}var bundles=app.courses().state().getValue().courses();app.local().run(token,db->app.schedule().items(db,token,bundles),items->{try{if(!app.session().current(token)||generation!=scheduleGeneration)return;Set<String> active=new HashSet<>();for(ScheduleData.Item item:items){Long trigger=ScheduleRules.trigger(item,System.currentTimeMillis(),permitted());if(trigger==null)continue;String uri=new Uri.Builder().scheme("fogmap").authority("reminder").appendPath(LocalRepository.accountDigest(token.uid())).appendPath(item.id()).appendPath(String.valueOf(item.revision())).build().toString();manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,trigger,pending(uri));active.add(uri);}index.edit().putStringSet("active",active).apply();}finally{finished.run();}},e->finished.run());}
    public void receive(Uri uri,Runnable finish){var token=app.session().token();if(uri==null||token.uid()==null||uri.getPathSegments().size()!=3||!LocalRepository.accountDigest(token.uid()).equals(uri.getPathSegments().get(0))){finish.run();return;}
        String id=uri.getPathSegments().get(1),revision=uri.getPathSegments().get(2);var bundles=app.courses().state().getValue().courses();
        app.local().run(token,db->{ScheduleData.Item item=app.schedule().items(db,token,bundles).stream().filter(i->i.id().equals(id)&&Integer.toString(i.revision()).equals(revision)).findFirst().orElse(null);if(item==null||!ScheduleRules.active(item,permitted())||item.time()<=System.currentTimeMillis())return null;
            String delivered=id+":"+revision;if(db.dao().record("delivered",delivered)!=null)return null;long trigger=item.time()-item.preference().leadMinutes*60000L;if(trigger>System.currentTimeMillis())return null;
            db.dao().putRecord(new LocalRecord("delivered",delivered,"true"));String note=item.note();
            if(app.local().preferences(token).getBoolean("notes",true)){
                List<ScheduleData.LearningState> states=new ArrayList<>();for(LocalRecord row:db.dao().records("learningState"))states.add(app.local().gson.fromJson(row.payload,ScheduleData.LearningState.class));Set<String> ignored=new HashSet<>();for(LocalRecord row:db.dao().records("ignoredNote"))ignored.add(row.id);
                CourseData course=app.courses().get(item.courseId());ScheduleData.LearningState chosen=edu.xjtlu.csi301.fogmap.logic.nudge.NoteRules.choose(item.source(),course,states,ignored);CourseData.Node node=chosen==null||course==null?null:course.node(chosen.targetId);
                if(node!=null){note=app.getString(R.string.reminder_note,node.title);db.dao().putRecord(new LocalRecord("suggestion",item.id(),app.local().gson.toJson(chosen)));}
            }
            return new Delivery(item,note);
        },delivery->{try{if(delivery==null||!app.session().current(token)||!permitted())return;ScheduleData.Item item=delivery.item();
            Intent open=new Intent(app,MainActivity.class).setData(uri).putExtra("eventId",item.id()).putExtra("accountHash",LocalRepository.accountDigest(token.uid())).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent target=PendingIntent.getActivity(app,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            Notification publicVersion=new NotificationCompat.Builder(app,CHANNEL).setSmallIcon(R.drawable.ic_schedule).setContentTitle(app.getString(R.string.app_name)).setContentText(app.getString(R.string.notification_private)).build();
            String body=delivery.note()==null||delivery.note().isBlank()?app.getString(R.string.notification_private):delivery.note();Notification notification=new NotificationCompat.Builder(app,CHANNEL).setSmallIcon(R.drawable.ic_schedule).setContentTitle(item.title()).setContentText(body).setStyle(new NotificationCompat.BigTextStyle().bigText(body)).setContentIntent(target).setAutoCancel(true).setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(publicVersion).build();
            app.getSystemService(NotificationManager.class).notify(item.id(),1,notification);
        }finally{finish.run();}},e->finish.run());
    }
}
