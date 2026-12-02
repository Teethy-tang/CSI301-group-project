package edu.xjtlu.csi301.fogmap.logic;
import edu.xjtlu.csi301.fogmap.logic.schedule.SchedulePresentation;
import edu.xjtlu.csi301.fogmap.data.model.ScheduleData;
import org.junit.Test;
import static org.junit.Assert.*;
public final class SchedulePresentationTest {
    private ScheduleData.Item item(boolean personal,boolean enabled,Long time,String date){return new ScheduleData.Item("id","title",null,null,time,date,"unknown","active",1,enabled,false,personal,"",null,new ScheduleData.Preference());}
    @Test public void untimedPersonalPlanStaysInMainList(){assertFalse(SchedulePresentation.reference(item(true,true,null,null),1000));}
    @Test public void futureReferenceCourseIsNotAUserPlan(){assertTrue(SchedulePresentation.reference(item(false,false,2000L,null),1000));}
    @Test public void pastAndFutureAppointmentsAreSeparated(){assertTrue(SchedulePresentation.reference(item(true,true,999L,null),1000));assertFalse(SchedulePresentation.reference(item(true,true,2000L,null),1000));}
    @Test public void dateOnlyUsesLocalDayNotMidnightUtc(){long now=java.time.Instant.parse("2026-12-02T00:30:00Z").toEpochMilli();assertFalse(SchedulePresentation.past(item(true,true,null,"2026-12-02"),now));assertTrue(SchedulePresentation.past(item(true,true,null,"2026-12-01"),now));}
}
