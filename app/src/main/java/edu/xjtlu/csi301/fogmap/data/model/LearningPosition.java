package edu.xjtlu.csi301.fogmap.data.model;

import android.os.Bundle;

/** Small local state only. Never included in a public snapshot. */
public final class LearningPosition {
    public String ownerUid,courseId,courseVersionId,lectureId,nodeId,mode,query="",materialId;
    public int scroll,depth=1,pageNumber=1,materialRevision;
    public long updatedAt=System.currentTimeMillis();
    public float zoom=1,x,y;
    public boolean hasViewport;
    public void viewport(Bundle b){if(b!=null){hasViewport=true;zoom=b.getFloat("zoom",1);x=b.getFloat("x");y=b.getFloat("y");}}
    public Bundle viewport(){if(!hasViewport)return null;Bundle b=new Bundle();b.putFloat("zoom",zoom);b.putFloat("x",x);b.putFloat("y",y);return b;}
    public Bundle arguments(){Bundle b=new Bundle();b.putString("courseId",courseId);b.putString("lectureId",lectureId);b.putString("nodeId",nodeId);b.putString("mode",mode);b.putBoolean("restoreLocal",true);return b;}
}
