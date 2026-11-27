package edu.xjtlu.csi301.fogmap.logic;

import org.junit.Test;
import static org.junit.Assert.*;
import edu.xjtlu.csi301.fogmap.data.model.*;
import edu.xjtlu.csi301.fogmap.logic.publishing.Publication;
import edu.xjtlu.csi301.fogmap.logic.schedule.ScheduleRules;
import edu.xjtlu.csi301.fogmap.logic.nudge.*;
import java.util.*;

public class SharingScheduleTest {
    @Test public void publicSnapshotIsSelectedImmutableAndHasNoPrivateOwnerField(){
        PersonalDocument d=new PersonalDocument();d.ownerUid="alice";d.courseId="c";d.courseVersionId="v";d.title="Understanding";d.overallExplanation="My explanation";
        PersonalDocument.Node a=new PersonalDocument.Node(),b=new PersonalDocument.Node();a.title="A";b.title="PRIVATE B";d.nodes.add(a);d.nodes.add(b);PersonalDocument.Edge e=new PersonalDocument.Edge();e.fromNodeId=a.id;e.toNodeId=b.id;e.type="related";e.reason="reason";d.edges.add(e);
        assertThrows(IllegalArgumentException.class,()->Publication.snapshot(d,Set.of(a.id),true,"","path","reference",List.of(),"p",0));
        String snapshot=Publication.snapshot(d,Set.of(a.id),true,"Learner","path","reference",List.of(),"p",0);d.overallExplanation="Changed later";a.title="Changed later";
        Publication.Post p=Publication.GSON.fromJson(snapshot,Publication.Post.class);assertEquals("My explanation",p.payload.overallExplanation);assertEquals("A",p.payload.nodes.get(0).title);assertTrue(p.payload.edges.isEmpty());assertFalse(snapshot.contains("ownerUid"));assertFalse(snapshot.contains("PRIVATE B"));
        PersonalDocument copy=Publication.copy(p,"bob");assertNotEquals(a.id,copy.nodes.get(0).id);assertEquals("bob",copy.ownerUid);assertEquals("p",copy.origin.sourceId);
    }
    @Test public void malformedPublicEventIsRejectedBeforeCaching(){
        var e=event(1,"2027-01-01T10:00:00+08:00");e.courseId="c";e.title="Exam";e.type="final_exam";e.zoneId="Asia/Shanghai";e.datasetKind="reference";ScheduleRules.validateSource(e);
        e.scopeNodeIds=null;assertThrows(IllegalArgumentException.class,()->ScheduleRules.validateSource(e));e.scopeNodeIds=List.of("n");e.dateOnly="not-a-date";assertThrows(java.time.DateTimeException.class,()->ScheduleRules.validateSource(e));
    }
    private CourseData.Event event(int revision,String time){CourseData.Event e=new CourseData.Event();e.id="e";e.courseVersionId="v";e.startAt=time;e.timeStatus=time==null?"unknown":"confirmed";e.sourceRevision=revision;e.sourceStatus="active";e.scopeStatus="confirmed";e.scopeNodeIds=List.of("n");return e;}
    @Test public void accountBaselineDetectsChangeAfterAnotherAccountRefreshedCache(){
        var old=event(1,"2027-01-01T10:00:00+08:00");var next=event(2,"2027-01-02T10:00:00+08:00");var p=new ScheduleData.Preference();p.personalStatus="completed";p.hasTimeOverride=true;p.overrideStartAt=100L;ScheduleRules.acceptSource(old,p);
        ScheduleRules.reconcilePreference(next,p);assertTrue(p.conflict);assertEquals(Long.valueOf(100),p.overrideStartAt);assertEquals("completed",p.personalStatus);assertSame(next,ScheduleRules.newest(next,old));
        p.conflict=false;ScheduleRules.acceptSource(next,p);ScheduleRules.reconcilePreference(next,p);assertFalse(p.conflict);
    }
    @Test public void automaticUpdatesDoNotResurrectCancelledOrHistoricalReminders(){
        var p=new ScheduleData.Preference();p.reminderEnabled=true;p.personalStatus="cancelled";p.leadMinutes=15;var e=event(2,"2027-01-02T10:00:00+08:00");ScheduleRules.reconcilePreference(e,p);
        ScheduleData.Item i=new ScheduleData.Item("e","event","c","v",10000000L,null,"confirmed","active",2,true,false,false,"",e,p);assertNull(ScheduleRules.trigger(i,0,true));p.personalStatus="active";assertNotNull(ScheduleRules.trigger(i,0,true));assertNull(ScheduleRules.trigger(i,10000000L,true));assertNull(ScheduleRules.trigger(i,0,false));
        var historical=new ScheduleData.Item("e","event","c","v",10000000L,null,"confirmed","active",2,false,false,false,"",e,p);assertNull(ScheduleRules.trigger(historical,0,true));
        p.conflict=true;assertNull(ScheduleRules.trigger(i,0,true));
    }
    @Test public void suggestionsUseExplicitScopeAndIgnoreDismissedTargets(){
        var e=event(1,null);var s=new ScheduleData.LearningState();s.courseVersionId="v";s.targetId="n";s.status="stuck";assertSame(s,NoteRules.choose(e,List.of(s),Set.of()));assertNull(NoteRules.choose(e,List.of(s),Set.of("n")));e.scopeStatus="unknown";assertNull(NoteRules.choose(e,List.of(s),Set.of()));e.scopeStatus="confirmed";s.courseVersionId="other";assertNull(NoteRules.choose(e,List.of(s),Set.of()));
    }
    @Test public void confirmedLectureScopeIncludesOnlyThatLectureAndVersion(){var e=event(1,null);e.scopeNodeIds=List.of();e.scopeLectureIds=List.of("lecture");CourseData c=new CourseData();c.course=new CourseData.Course();c.course.courseVersionId="v";var n=new CourseData.Node();n.id="n";n.lectureId="lecture";c.nodes.add(n);var state=new ScheduleData.LearningState();state.courseVersionId="v";state.targetId="n";state.bookmarked=true;assertSame(state,NoteRules.choose(e,c,List.of(state),Set.of()));n.lectureId="other";assertNull(NoteRules.choose(e,c,List.of(state),Set.of()));n.lectureId="lecture";c.course.courseVersionId="other";assertNull(NoteRules.choose(e,c,List.of(state),Set.of()));}
    @Test public void sameRevisionRetryMustMatchCategoryAndScope(){Publication.Post a=new Publication.Post();a.category="path";a.linkedNodeIds.add("n");Publication.Post b=Publication.GSON.fromJson(Publication.GSON.toJson(a),Publication.Post.class);b.moderationStatus="hidden";assertTrue(Publication.sameAuthorSnapshot(a,b));b.category="pitfall";assertFalse(Publication.sameAuthorSnapshot(a,b));b.category=a.category;b.linkedNodeIds.add("other");assertFalse(Publication.sameAuthorSnapshot(a,b));}
    @Test public void nudgeCountsOnlyForegroundAndDismissalLastsForSession(){NudgeClock c=new NudgeClock();c.resume(0);c.pause(90000);assertFalse(c.eligible(900000,true,false,true));c.resume(900000);assertFalse(c.eligible(989999,true,false,true));assertTrue(c.eligible(990000,true,false,true));assertFalse(c.eligible(990000,true,true,true));assertFalse(c.eligible(990000,false,false,true));c.dismiss();assertFalse(c.eligible(999999,true,false,true));}
}
