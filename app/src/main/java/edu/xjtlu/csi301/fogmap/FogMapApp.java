package edu.xjtlu.csi301.fogmap;

import android.app.Application;
import java.util.concurrent.*;
import edu.xjtlu.csi301.fogmap.data.preset.CourseRepository;
import edu.xjtlu.csi301.fogmap.data.remote.AccountSession;
import edu.xjtlu.csi301.fogmap.data.local.LocalRepository;

public final class FogMapApp extends Application {
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private CourseRepository courses;
    private AccountSession session;private LocalRepository local;private edu.xjtlu.csi301.fogmap.data.remote.CommunityRepository community;
    private edu.xjtlu.csi301.fogmap.data.repository.ScheduleRepository schedule;
    private edu.xjtlu.csi301.fogmap.logic.schedule.AlarmScheduler alarms;
    @Override public void onCreate(){super.onCreate();courses=new CourseRepository(this,io);session=new AccountSession(this);local=new LocalRepository(this,io,session);community=new edu.xjtlu.csi301.fogmap.data.remote.CommunityRepository(this,session);schedule=new edu.xjtlu.csi301.fogmap.data.repository.ScheduleRepository(this);alarms=new edu.xjtlu.csi301.fogmap.logic.schedule.AlarmScheduler(this);}
    public CourseRepository courses(){return courses;}
    public ExecutorService io(){return io;}
    public AccountSession session(){return session;}
    public LocalRepository local(){return local;}
    public edu.xjtlu.csi301.fogmap.data.remote.CommunityRepository community(){return community;}
    public edu.xjtlu.csi301.fogmap.data.repository.ScheduleRepository schedule(){return schedule;}
    public edu.xjtlu.csi301.fogmap.logic.schedule.AlarmScheduler alarms(){return alarms;}
}
