package edu.xjtlu.csi301.fogmap.logic;
import edu.xjtlu.csi301.fogmap.data.model.*;
import edu.xjtlu.csi301.fogmap.logic.schedule.ScheduleFilter;
import org.junit.Test;
import static org.junit.Assert.*;

public class ScheduleFilterTest {
    private ScheduleData.Item item(String course,String type,boolean personal){CourseData.Event source=new CourseData.Event();source.type=type;return new ScheduleData.Item("id","title",course,"version",null,null,"unknown","active",1,false,false,personal,"",source,new ScheduleData.Preference());}
    @Test public void courseAndCategoryFiltersIntersectWithoutDroppingUntimedItems(){
        var exam=item("can201","final_exam",false);assertTrue(ScheduleFilter.matches(exam,"all","assessment"));assertFalse(ScheduleFilter.matches(exam,"aip304","assessment"));assertFalse(ScheduleFilter.matches(exam,"can201","teaching"));
        var lecture=item("aip304","lecture",false);assertTrue(ScheduleFilter.matches(lecture,"aip304","teaching"));assertFalse(ScheduleFilter.matches(lecture,"all","personal"));
    }
    @Test public void freePersonalEventsAreIncludedOnlyInMatchingScopes(){
        var free=item(null,"final_exam",true);assertTrue(ScheduleFilter.matches(free,"all","personal"));assertTrue(ScheduleFilter.matches(free,"none","all"));assertFalse(ScheduleFilter.matches(free,"can201","personal"));assertFalse(ScheduleFilter.matches(free,"all","assessment"));
        var linked=item("can201","lecture",true);assertTrue(ScheduleFilter.matches(linked,"can201","personal"));assertFalse(ScheduleFilter.matches(linked,"none","all"));assertFalse(ScheduleFilter.matches(linked,"all","teaching"));
    }
}
