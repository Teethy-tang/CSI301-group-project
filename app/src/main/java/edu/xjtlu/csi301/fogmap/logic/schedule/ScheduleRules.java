package edu.xjtlu.csi301.fogmap.logic.schedule;
import edu.xjtlu.csi301.fogmap.data.model.*;
import java.time.*;
import java.util.Objects;

public final class ScheduleRules {
    private ScheduleRules(){}
    public static void validateSource(CourseData.Event e){
        if(e==null||e.id==null||e.id.isBlank()||e.courseId==null||e.courseVersionId==null||e.title==null||e.title.isBlank()||e.title.length()>500||e.sourceRevision<1)throw new IllegalArgumentException("Invalid event identity");
        if(!java.util.Set.of("active","cancelled").contains(e.sourceStatus)||!java.util.Set.of("confirmed","date_only","unknown","conflict").contains(e.timeStatus)||!java.util.Set.of("reference","demo").contains(e.datasetKind)||!java.util.Set.of("confirmed","unknown").contains(e.scopeStatus)||!java.util.Set.of("lecture","lab","tutorial","office_hour","quiz","in_class_test","coursework_deadline","final_exam").contains(e.type))throw new IllegalArgumentException("Invalid event status");
        ZoneId.of(e.zoneId);Long start=millis(e.startAt),end=millis(e.endAt);
        if("confirmed".equals(e.timeStatus)&&start==null||start!=null&&end!=null&&end<start)throw new IllegalArgumentException("Invalid event time");
        if(e.dateOnly!=null)LocalDate.parse(e.dateOnly);if("date_only".equals(e.timeStatus)&&e.dateOnly==null)throw new IllegalArgumentException("Missing event date");
        if(e.scopeNodeIds==null||e.scopeLectureIds==null||e.sourceRefs==null||e.scopeNodeIds.size()>1000||e.scopeLectureIds.size()>1000||e.sourceRefs.size()>100)throw new IllegalArgumentException("Invalid event scope");
        for(String id:e.scopeNodeIds)if(id==null||id.isBlank())throw new IllegalArgumentException("Invalid node scope");for(String id:e.scopeLectureIds)if(id==null||id.isBlank())throw new IllegalArgumentException("Invalid lecture scope");
        if("unknown".equals(e.scopeStatus)&&(!e.scopeNodeIds.isEmpty()||!e.scopeLectureIds.isEmpty()))throw new IllegalArgumentException("Unconfirmed event scope");
        for(CourseData.Source source:e.sourceRefs)if(source==null||source.pageNumber!=null&&source.pageNumber<1)throw new IllegalArgumentException("Invalid event source");
    }
    public static Long millis(String time){return time==null?null:OffsetDateTime.parse(time).toInstant().toEpochMilli();}
    public static CourseData.Event newest(CourseData.Event cached,CourseData.Event incoming){return cached==null||incoming.sourceRevision>cached.sourceRevision?incoming:cached;}
    public static void mergePreference(CourseData.Event old,CourseData.Event incoming,ScheduleData.Preference p){
        if(!p.sourceBaselineKnown&&old!=null&&p.baseSourceRevision==old.sourceRevision)acceptSource(old,p);
        reconcilePreference(incoming,p);
    }
    public static void reconcilePreference(CourseData.Event incoming,ScheduleData.Preference p){
        if(p.sourceBaselineKnown&&incoming.sourceRevision<=p.baseSourceRevision)return;
        if(p.hasTimeOverride&&(!p.sourceBaselineKnown||!Objects.equals(p.baseSourceStartAt,incoming.startAt)||!Objects.equals(p.baseSourceTimeStatus,incoming.timeStatus)))p.conflict=true;
        if(!p.conflict)acceptSource(incoming,p);
    }
    public static void acceptSource(CourseData.Event source,ScheduleData.Preference p){
        p.baseSourceRevision=source.sourceRevision;p.baseSourceStartAt=source.startAt;p.baseSourceTimeStatus=source.timeStatus;p.sourceBaselineKnown=true;
    }
    public static boolean active(ScheduleData.Item item,boolean notifications){
        ScheduleData.Preference p=item.preference();
        return notifications&&p!=null&&p.reminderEnabled&&"active".equals(p.personalStatus)&&"active".equals(item.sourceStatus())&&!p.conflict&&!item.demo()&&item.enabledCourse()&&"confirmed".equals(item.timeStatus())&&item.time()!=null;
    }
    public static Long trigger(ScheduleData.Item item,long now,boolean notifications){if(!active(item,notifications))return null;long time=item.time()-item.preference().leadMinutes*60000L;return time>now&&item.time()>now?time:null;}
}
