package edu.xjtlu.csi301.fogmap.ui.course;

import android.os.Bundle;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.data.local.LocalRecord;
import edu.xjtlu.csi301.fogmap.data.model.*;
import edu.xjtlu.csi301.fogmap.ui.account.AuthenticatedFragment;
import java.util.*;

public final class ReviewFragment extends AuthenticatedFragment {
    @Override protected void renderAccount(){featureHeader(getString(R.string.review_learning),R.string.style_review_intro,false);
        app().local().run(token,db->{List<LocalRecord> list=new ArrayList<>(db.dao().records("recent"));list.addAll(db.dao().records("learningState"));list.addAll(db.dao().records("bookmark"));list.addAll(db.dao().records("reading"));return list;},records->{if(!alive())return;List<Row> rows=new ArrayList<>();for(LocalRecord record:records){
            if(record.kind.equals("recent")||record.kind.equals("reading")){LearningPosition p=app().local().gson.fromJson(record.payload,LearningPosition.class);CourseData c=app().courses().get(p.courseId);if(c==null||!c.course.courseVersionId.equals(p.courseVersionId))continue;
                if(record.kind.equals("recent")){CourseData.Node n=c.node(p.nodeId);rows.add(new Row(getString(R.string.resume_learning,c.course.code),n==null?c.course.name:n.title,()->go(R.id.study,p.arguments())));}
                else{CourseData.Material m=c.material(p.materialId);if(m!=null)rows.add(new Row(m.title,p.materialRevision==m.revision?getString(R.string.page_format,p.pageNumber,m.pageCount):getString(R.string.pdf_revision_changed),()->{Bundle b=p.arguments();b.putString("materialId",p.materialId);b.putInt("page",p.materialRevision==m.revision?p.pageNumber:1);if(p.materialRevision==m.revision){b.putBundle("viewport",p.viewport());b.putInt("readerOffset",p.scroll);}go(R.id.reader,b);}));}
            }else if(record.kind.equals("learningState")){ScheduleData.LearningState s=app().local().gson.fromJson(record.payload,ScheduleData.LearningState.class);if(!s.bookmarked&&"none".equals(s.status))continue;for(CourseData c:app().courses().state().getValue().courses()){CourseData.Node n=c.node(s.targetId);if(n!=null&&c.course.courseVersionId.equals(s.courseVersionId))rows.add(new Row(n.title,statusLabel(s.status)+(s.bookmarked?" · "+getString(R.string.bookmark):""),()->go(R.id.study,scope(c.course.id,n.lectureId,n.id))));}}
            else{com.google.gson.JsonObject value=app().local().gson.fromJson(record.payload,com.google.gson.JsonObject.class);if(!value.has("targetId"))continue;String target=value.get("targetId").getAsString(),type=value.has("targetType")?value.get("targetType").getAsString():"post",title=value.has("title")?value.get("title").getAsString():target;if(type.equals("document")){for(CourseData c:app().courses().state().getValue().courses())if(c.course.courseVersionId.equals(value.get("courseVersionId").getAsString()))rows.add(new Row(title,getString(R.string.personal),()->{Bundle b=scope(c.course.id,null,null);b.putString("documentId",target);go(R.id.personal,b);}));}else rows.add(new Row(title,getString(R.string.bookmarked_share),()->{Bundle b=new Bundle();b.putString("postId",target);b.putBoolean("mine",true);go(R.id.community,b);}));}
        }if(rows.isEmpty())label(R.string.empty_review);else rows(rows);},this::error);
    }
    private String statusLabel(String status){return getString(switch(status){case "in_progress"->R.string.status_in_progress;case "stuck"->R.string.status_stuck;case "review_later"->R.string.status_review_later;case "completed"->R.string.status_completed;default->R.string.status_none;});}
}
