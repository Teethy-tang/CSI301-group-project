package edu.xjtlu.csi301.fogmap.data.model;
import java.util.*;

public final class ScheduleData {
    public static final class PersonalEvent {
        public String id=UUID.randomUUID().toString(),ownerUid,title="",courseId,courseVersionId,zoneId="Asia/Shanghai",note="",status="active";
        public Long startAt;public int revision=1;public long updatedAt=System.currentTimeMillis();
    }
    public static final class Preference {
        public String ownerUid,eventId,personalStatus="active",note="";
        public boolean reminderEnabled,hasTimeOverride,conflict;
        public Long overrideStartAt;
        public int leadMinutes=1440,baseSourceRevision;
        public String baseSourceStartAt,baseSourceTimeStatus;
        public boolean sourceBaselineKnown;
    }
    public static final class LearningState {
        public String ownerUid,courseVersionId,targetType="node",targetId,status="none";
        public String annotation;
        public boolean bookmarked;public long updatedAt=System.currentTimeMillis();
    }
    public record Item(String id,String title,String courseId,String courseVersionId,Long time,String dateOnly,String timeStatus,String sourceStatus,int revision,boolean enabledCourse,boolean demo,boolean personal,String note,CourseData.Event source,Preference preference){}
}
