package edu.xjtlu.csi301.fogmap.logic.schedule;
import edu.xjtlu.csi301.fogmap.data.model.ScheduleData;
import java.time.*;
/** Display grouping only: never changes completion, source dates or notification eligibility. */
public final class SchedulePresentation {
    private SchedulePresentation(){}
    public static boolean past(ScheduleData.Item item,long now){
        if(item.time()!=null)return item.time()<now;
        if(item.dateOnly()==null)return false;
        ZoneId zone=ZoneId.of(item.source()==null?"Asia/Shanghai":item.source().zoneId);
        return LocalDate.parse(item.dateOnly()).isBefore(Instant.ofEpochMilli(now).atZone(zone).toLocalDate());
    }
    public static boolean reference(ScheduleData.Item item,long now){return !item.personal()&&!item.enabledCourse()||past(item,now);}
}
