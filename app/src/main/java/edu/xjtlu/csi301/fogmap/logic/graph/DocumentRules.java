package edu.xjtlu.csi301.fogmap.logic.graph;
import com.google.gson.Gson;
import edu.xjtlu.csi301.fogmap.data.model.*;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

public final class DocumentRules {
    private static final Gson GSON=new Gson();private DocumentRules(){}
    public static PersonalDocument clone(PersonalDocument source){return GSON.fromJson(GSON.toJson(source),PersonalDocument.class);}
    public static PersonalDocument copy(PersonalDocument source,String uid,PersonalDocument.Origin origin){
        PersonalDocument d=clone(source);d.id=UUID.randomUUID().toString();d.ownerUid=uid;d.revision=0;d.createdAt=d.updatedAt=System.currentTimeMillis();d.origin=origin;
        Map<String,String> ids=new HashMap<>();for(PersonalDocument.Node n:d.nodes){String old=n.id;n.id=UUID.randomUUID().toString();ids.put(old,n.id);n.origin=origin;}
        for(PersonalDocument.Edge e:d.edges){e.id=UUID.randomUUID().toString();e.fromNodeId=ids.get(e.fromNodeId);e.toNodeId=ids.get(e.toNodeId);}validate(d);return d;
    }
    public static PersonalDocument fromPreset(CourseData data,String nodeId,String uid){
        PersonalDocument d=new PersonalDocument();d.ownerUid=uid;d.courseId=data.course.id;d.courseVersionId=data.course.courseVersionId;
        CourseData.Node selected=data.node(nodeId);if(selected==null)throw new IllegalArgumentException("Missing source node");
        d.title=selected.title;d.linkedNodeIds.add(nodeId);d.origin=origin("preset",nodeId,data.manifest.datasetVersion,null);
        List<GraphRules.Link> links=data.edges.stream().map(e->new GraphRules.Link(e.fromNodeId,e.toNodeId,e.type)).collect(Collectors.toList());
        Set<String> selectedIds=GraphRules.neighbours(nodeId,links,1);Map<String,String> ids=new HashMap<>();
        for(CourseData.Node src:data.nodes)if(selectedIds.contains(src.id)){PersonalDocument.Node n=new PersonalDocument.Node();n.sourceNodeId=src.id;n.title=src.title;n.explanation=src.explanation;n.examples=new ArrayList<>(src.examples);n.origin=origin("preset",src.id,data.manifest.datasetVersion,null);n.position=new PersonalDocument.Position((d.nodes.size()%2)*200,(d.nodes.size()/2)*125);ids.put(src.id,n.id);d.nodes.add(n);}
        for(CourseData.Edge src:data.edges)if(ids.containsKey(src.fromNodeId)&&ids.containsKey(src.toNodeId)){PersonalDocument.Edge e=new PersonalDocument.Edge();e.fromNodeId=ids.get(src.fromNodeId);e.toNodeId=ids.get(src.toNodeId);e.type=src.type;e.reason=src.reason;d.edges.add(e);}
        return d;
    }
    public static PersonalDocument.Origin origin(String kind,String id,int revision,String author){PersonalDocument.Origin o=new PersonalDocument.Origin();o.kind=kind;o.sourceId=id;o.sourceRevision=revision;o.authorName=author;o.copiedAt=Instant.now().toString();return o;}
    public static void validate(PersonalDocument d){
        if(d.schemaVersion!=1||d.id==null||d.ownerUid==null||d.courseId==null||d.courseVersionId==null)throw new IllegalArgumentException("Invalid document identity");
        Set<String> ids=new HashSet<>();for(PersonalDocument.Node n:d.nodes){if(n.id==null||!ids.add(n.id)||n.title==null||n.explanation==null||n.position==null||!Float.isFinite(n.position.x)||!Float.isFinite(n.position.y))throw new IllegalArgumentException("Invalid node");for(String link:n.links)if(!link.matches("https?://[^\\s]+"))throw new IllegalArgumentException("Links must use http or https");}
        Set<String> edgeIds=new HashSet<>();List<GraphRules.Link> links=new ArrayList<>();
        for(PersonalDocument.Edge e:d.edges){if(!edgeIds.add(e.id)||!Set.of("prerequisite","related","learning_order").contains(e.type)||e.fromNodeId.equals(e.toNodeId))throw new IllegalArgumentException("Invalid connection");links.add(new GraphRules.Link(e.fromNodeId,e.toNodeId,e.type));}
        if(!GraphRules.acyclic(ids,links))throw new IllegalArgumentException("Invalid endpoints or prerequisite cycle");
    }
}
