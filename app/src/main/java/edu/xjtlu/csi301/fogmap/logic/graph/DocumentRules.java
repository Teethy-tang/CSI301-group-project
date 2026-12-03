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
        CourseData.Node selected=data.node(nodeId);if(selected==null)throw new IllegalArgumentException("Missing source node");
        List<GraphRules.Link> links=data.edges.stream().map(e->new GraphRules.Link(e.fromNodeId,e.toNodeId,e.type)).collect(Collectors.toList());
        PersonalDocument d = fromSaved(data, GraphRules.neighbours(nodeId, links, 1), List.of(), selected.title, uid);
        d.linkedNodeIds = new ArrayList<>(List.of(nodeId));
        d.origin = origin("preset", nodeId, data.manifest.datasetVersion, null);
        return d;
    }

    public static PersonalDocument fromSaved(CourseData data, Set<String> nodeIds,
                                             List<PersonalDocument.ReferenceNote> references, String title, String uid) {
        PersonalDocument document = new PersonalDocument();
        document.ownerUid = uid;
        document.courseId = data.course.id;
        document.courseVersionId = data.course.courseVersionId;
        document.title = title;
        document.referenceNotes.addAll(references);
        Map<String, String> ids = new HashMap<>();
        for (CourseData.Node source : data.nodes) {
            if (!nodeIds.contains(source.id)) continue;
            PersonalDocument.Node node = new PersonalDocument.Node();
            node.sourceNodeId = source.id;
            node.title = source.title;
            node.explanation = source.explanation;
            node.examples.addAll(source.examples);
            node.origin = origin("preset", source.id, data.manifest.datasetVersion, null);
            int index = document.nodes.size();
            node.position = new PersonalDocument.Position((index % 2) * 200, (index / 2) * 125);
            ids.put(source.id, node.id);
            document.nodes.add(node);
            document.linkedNodeIds.add(source.id);
        }
        for (CourseData.Edge source : data.edges) {
            if (!ids.containsKey(source.fromNodeId) || !ids.containsKey(source.toNodeId)) continue;
            PersonalDocument.Edge edge = new PersonalDocument.Edge();
            edge.fromNodeId = ids.get(source.fromNodeId);
            edge.toNodeId = ids.get(source.toNodeId);
            edge.type = source.type;
            edge.reason = source.reason;
            document.edges.add(edge);
        }
        return document;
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
