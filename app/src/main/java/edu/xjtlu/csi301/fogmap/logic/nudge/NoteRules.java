package edu.xjtlu.csi301.fogmap.logic.nudge;
import edu.xjtlu.csi301.fogmap.data.model.*;
import java.util.*;
public final class NoteRules {
    private NoteRules(){}
    public static ScheduleData.LearningState choose(CourseData.Event event,List<ScheduleData.LearningState> states,Set<String> ignored){
        return choose(event,null,states,ignored);
    }
    public static ScheduleData.LearningState choose(CourseData.Event event,CourseData course,List<ScheduleData.LearningState> states,Set<String> ignored){
        if(event==null||!"confirmed".equals(event.scopeStatus))return null;
        Set<String> scope=new HashSet<>(event.scopeNodeIds);
        if(course!=null&&Objects.equals(course.course.courseVersionId,event.courseVersionId))for(CourseData.Node node:course.nodes)if(event.scopeLectureIds.contains(node.lectureId))scope.add(node.id);
        return states.stream().filter(s->event.courseVersionId.equals(s.courseVersionId)&&scope.contains(s.targetId)&&!ignored.contains(s.targetId)&&!"completed".equals(s.status))
            .filter(s->rank(s)<3).sorted(Comparator.comparingInt(NoteRules::rank).thenComparing(s->s.targetId)).findFirst().orElse(null);
    }
    private static int rank(ScheduleData.LearningState s){return Set.of("stuck","review_later").contains(s.status)?0:"in_progress".equals(s.status)?1:s.bookmarked?2:3;}
}
