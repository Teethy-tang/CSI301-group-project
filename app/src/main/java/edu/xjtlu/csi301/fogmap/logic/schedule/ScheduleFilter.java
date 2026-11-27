package edu.xjtlu.csi301.fogmap.logic.schedule;

import edu.xjtlu.csi301.fogmap.data.model.ScheduleData;
import java.util.*;

/** View-only filtering never changes events, reminder preferences or their ordering. */
public final class ScheduleFilter {
    private static final Set<String> ASSESSMENTS=Set.of("quiz","in_class_test","coursework_deadline","final_exam");
    private ScheduleFilter(){}
    public static boolean matches(ScheduleData.Item item,String course,String category){
        if(!"all".equals(course)&&!("none".equals(course)?item.courseId()==null:course.equals(item.courseId())))return false;
        return switch(category){
            case "personal" -> item.personal();
            case "assessment" -> !item.personal()&&item.source()!=null&&ASSESSMENTS.contains(item.source().type);
            case "teaching" -> !item.personal()&&item.source()!=null&&!ASSESSMENTS.contains(item.source().type);
            default -> true;
        };
    }
}
