package edu.xjtlu.csi301.fogmap.data.repository;

import android.os.*;
import androidx.room.Room;
import com.google.firebase.firestore.*;
import edu.xjtlu.csi301.fogmap.FogMapApp;
import edu.xjtlu.csi301.fogmap.data.local.*;
import edu.xjtlu.csi301.fogmap.data.model.*;
import edu.xjtlu.csi301.fogmap.data.remote.AccountSession;
import edu.xjtlu.csi301.fogmap.logic.schedule.ScheduleRules;
import java.util.*;
import java.util.function.Consumer;

public final class ScheduleRepository {
    private final FogMapApp app;private final PublicDatabase publicDb;private final Handler main=new Handler(Looper.getMainLooper());
    public long lastChecked(){return app.getSharedPreferences("public-source-status",0).getLong("checkedAt",0);}
    public ScheduleRepository(FogMapApp app){this.app=app;publicDb=Room.databaseBuilder(app,PublicDatabase.class,"public-course-cache.db").build();}
    private CourseData.Event read(LocalRecord r){return r==null?null:app.local().gson.fromJson(r.payload,CourseData.Event.class);}
    private void seed(List<CourseData> bundles){for(CourseData c:bundles)for(CourseData.Event e:c.events){CourseData.Event old=read(publicDb.dao().record("courseEvent",e.id));if(ScheduleRules.newest(old,e)==e)publicDb.dao().put(new LocalRecord("courseEvent",e.id,app.local().gson.toJson(e)));}}
    public List<ScheduleData.Item> items(PrivateDatabase privateDb,AccountSession.Token token,List<CourseData> bundles){
        seed(bundles);List<ScheduleData.Item> items=new ArrayList<>();
        for(LocalRecord row:publicDb.dao().records("courseEvent")){
            CourseData.Event e=read(row);CourseData course=bundles.stream().filter(c->c.course.courseVersionId.equals(e.courseVersionId)).findFirst().orElse(null);if(course==null)continue;
            ScheduleData.Preference p=preference(privateDb,e.id,token==null?null:token.uid());
            if(p.baseSourceRevision==0)p.reminderEnabled=Set.of("quiz","in_class_test","coursework_deadline","final_exam").contains(e.type)&&course.course.scheduleEnabled;
            ScheduleRules.reconcilePreference(e,p);
            if(privateDb!=null)privateDb.dao().putRecord(new LocalRecord("eventPreference",e.id,app.local().gson.toJson(p)));
            Long time=p.hasTimeOverride?p.overrideStartAt:ScheduleRules.millis(e.startAt);String status=p.hasTimeOverride?(time==null?"unknown":"confirmed"):e.timeStatus;
            items.add(new ScheduleData.Item(e.id,e.title,e.courseId,e.courseVersionId,time,e.dateOnly,status,e.sourceStatus,e.sourceRevision,course.course.scheduleEnabled,"demo".equals(e.datasetKind),false,p.note,e,p));
        }
        if(privateDb!=null)for(LocalRecord row:privateDb.dao().records("personalEvent")){
            ScheduleData.PersonalEvent e=app.local().gson.fromJson(row.payload,ScheduleData.PersonalEvent.class);if(!token.uid().equals(e.ownerUid))continue;
            ScheduleData.Preference p=preference(privateDb,e.id,token.uid());p.personalStatus=e.status;
            boolean enabled=e.courseVersionId==null||bundles.stream().anyMatch(c->c.course.courseVersionId.equals(e.courseVersionId)&&c.course.scheduleEnabled);
            items.add(new ScheduleData.Item(e.id,e.title,e.courseId,e.courseVersionId,e.startAt,null,e.startAt==null?"unknown":"confirmed","active",e.revision,enabled,false,true,e.note,null,p));
        }
        items.sort(Comparator.comparing((ScheduleData.Item i)->i.time()==null?Long.MAX_VALUE:i.time()).thenComparing(ScheduleData.Item::id));return items;
    }
    public ScheduleData.Preference preference(PrivateDatabase db,String id,String uid){LocalRecord r=db==null?null:db.dao().record("eventPreference",id);ScheduleData.Preference p=r==null?new ScheduleData.Preference():app.local().gson.fromJson(r.payload,ScheduleData.Preference.class);p.eventId=id;p.ownerUid=uid;return p;}
    public void load(Consumer<List<ScheduleData.Item>> done,Consumer<Throwable> fail){AccountSession.Token t=app.session().token();List<CourseData> bundles=app.courses().state().getValue().courses();
        if(t.uid()!=null)app.local().run(t,db->items(db,t,bundles),done,fail);else app.io().execute(()->{try{List<ScheduleData.Item> list=items(null,null,bundles);main.post(()->{if(app.session().current(t))done.accept(list);});}catch(Exception e){main.post(()->fail.accept(e));}});
    }
    public void refresh(Consumer<Boolean> done,Consumer<Throwable> fail){if(!app.session().configured()){done.accept(false);return;}AccountSession.Token t=app.session().token();
        app.community().store().collection("courseEvents").get(Source.SERVER).addOnCompleteListener(task->{if(!app.session().current(t))return;if(!task.isSuccessful()){fail.accept(task.getException());return;}
            List<CourseData.Event> incoming=new ArrayList<>();for(DocumentSnapshot doc:task.getResult())try{CourseData.Event e=app.local().gson.fromJson(app.local().gson.toJson(doc.getData()),CourseData.Event.class);validate(e);if(doc.getId().equals(e.id))incoming.add(e);}catch(Exception ignored){}
            if(t.uid()==null){app.io().execute(()->{try{merge(incoming,null,null);main.post(()->{if(app.session().current(t))done.accept(true);});}catch(Exception e){main.post(()->{if(app.session().current(t))fail.accept(e);});}});}
            else app.local().run(t,db->{merge(incoming,db,t.uid());return true;},result->{app.alarms().reconcile();done.accept(result);},fail);
        });
    }
    private void merge(List<CourseData.Event> incoming,PrivateDatabase db,String uid){for(CourseData.Event e:incoming){CourseData.Event old=read(publicDb.dao().record("courseEvent",e.id));if(old!=null&&e.sourceRevision<=old.sourceRevision)continue;
        if(db!=null){ScheduleData.Preference p=preference(db,e.id,uid);ScheduleRules.mergePreference(old,e,p);db.dao().putRecord(new LocalRecord("eventPreference",e.id,app.local().gson.toJson(p)));}
        publicDb.dao().put(new LocalRecord("courseEvent",e.id,app.local().gson.toJson(e)));
    }app.getSharedPreferences("public-source-status",0).edit().putLong("checkedAt",System.currentTimeMillis()).apply();}
    public static void validate(CourseData.Event e){ScheduleRules.validateSource(e);}
    public void savePreference(AccountSession.Token t,ScheduleData.Preference p,Runnable done,Consumer<Throwable> fail){app.local().run(t,db->{db.dao().putRecord(new LocalRecord("eventPreference",p.eventId,app.local().gson.toJson(p)));return true;},v->{app.alarms().reconcile();done.run();},fail);}
}
