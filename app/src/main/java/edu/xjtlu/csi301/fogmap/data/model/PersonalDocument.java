package edu.xjtlu.csi301.fogmap.data.model;
import java.util.*;

public final class PersonalDocument {
    public String id=UUID.randomUUID().toString(),ownerUid,courseId,courseVersionId,title="",overallExplanation="";
    public List<Node> nodes=new ArrayList<>();public List<Edge> edges=new ArrayList<>();
    public List<String> linkedNodeIds=new ArrayList<>();public Origin origin;
    public List<ReferenceNote> referenceNotes = new ArrayList<>();
    public int revision=0,schemaVersion=1;
    public long createdAt=System.currentTimeMillis(),updatedAt=createdAt;
    public static final class Position {public float x,y;public Position(){}public Position(float x,float y){this.x=x;this.y=y;}}
    public static final class Node {public String id=UUID.randomUUID().toString(),sourceNodeId,title="",explanation="";public List<String> examples=new ArrayList<>(),links=new ArrayList<>();public Position position=new Position();public Origin origin;}
    public static final class Edge {public String id=UUID.randomUUID().toString(),fromNodeId,toNodeId,type,reason="";}
    public static final class Origin {public String kind,sourceId,authorName,copiedAt;public int sourceRevision;}
    public record ReferenceNote(String postId, String title, String authorName, int revision) {}
}
