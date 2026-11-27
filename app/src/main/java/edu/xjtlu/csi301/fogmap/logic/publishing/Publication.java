package edu.xjtlu.csi301.fogmap.logic.publishing;

import com.google.gson.*;
import edu.xjtlu.csi301.fogmap.data.model.PersonalDocument;
import edu.xjtlu.csi301.fogmap.logic.graph.DocumentRules;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Explicit public DTOs prevent private state or future document fields leaking into a post. */
public final class Publication {
    public static final Gson GSON=new Gson();
    public static final class PublicNode {public String id,sourceNodeId,title,explanation;public List<String> examples,links;public PersonalDocument.Position position;}
    public static final class PublicEdge {public String id,fromNodeId,toNodeId,type,reason;}
    public static final class Payload {public String overallExplanation;public List<PublicNode> nodes=new ArrayList<>();public List<PublicEdge> edges=new ArrayList<>();}
    public static final class Post {
        public String id,authorUid,authorDisplayName,courseId,courseVersionId,category,title,publicationStatus="published",moderationStatus="visible",datasetKind;
        public List<String> linkedLectureIds=new ArrayList<>(),linkedNodeIds=new ArrayList<>();
        public Payload payload;public PersonalDocument.Origin origin;public int revision=1,schemaVersion=1;
    }
    public static final class Request {public String documentId,postId,snapshot,status="prepared";public int expectedRevision;}
    private Publication(){}
    /** Moderation is independently maintained; every author-controlled field must match on retry. */
    public static boolean sameAuthorSnapshot(Post a,Post b){
        JsonObject left=GSON.toJsonTree(a).getAsJsonObject(),right=GSON.toJsonTree(b).getAsJsonObject();
        left.remove("moderationStatus");right.remove("moderationStatus");return left.equals(right);
    }
    public static String snapshot(PersonalDocument document,Set<String> selected,boolean overall,String authorName,String category,String kind,List<String> lectures,String postId,int expected){
        DocumentRules.validate(document);Post post=new Post();post.id=postId;post.authorUid=document.ownerUid;post.authorDisplayName=authorName;post.courseId=document.courseId;post.courseVersionId=document.courseVersionId;post.category=category;post.title=document.title;post.datasetKind=kind;post.revision=expected+1;
        post.linkedNodeIds=new ArrayList<>(document.linkedNodeIds);post.linkedLectureIds=new ArrayList<>(lectures);post.origin=document.origin;post.payload=new Payload();post.payload.overallExplanation=overall?document.overallExplanation:"";
        for(PersonalDocument.Node n:document.nodes)if(selected.contains(n.id)){PublicNode pn=new PublicNode();pn.id=n.id;pn.sourceNodeId=n.sourceNodeId;pn.title=n.title;pn.explanation=n.explanation;pn.examples=new ArrayList<>(n.examples);pn.links=new ArrayList<>(n.links);pn.position=new PersonalDocument.Position(n.position.x,n.position.y);post.payload.nodes.add(pn);}
        for(PersonalDocument.Edge e:document.edges)if(selected.contains(e.fromNodeId)&&selected.contains(e.toNodeId)){PublicEdge pe=new PublicEdge();pe.id=e.id;pe.fromNodeId=e.fromNodeId;pe.toNodeId=e.toNodeId;pe.type=e.type;pe.reason=e.reason;post.payload.edges.add(pe);}
        validate(post);return GSON.toJson(post);
    }
    public static void validate(Post p){
        if(p==null||p.schemaVersion!=1||p.revision<1||p.id==null||p.authorUid==null||p.authorDisplayName==null||p.authorDisplayName.isBlank()||p.authorDisplayName.length()>100||p.courseId==null||p.courseVersionId==null||p.title==null||p.title.isBlank()||p.title.length()>200||!Set.of("path","explanation","pitfall","resource").contains(p.category)||!Set.of("reference","demo").contains(p.datasetKind)||!Set.of("published","withdrawn").contains(p.publicationStatus)||!Set.of("visible","hidden").contains(p.moderationStatus))throw new IllegalArgumentException("Invalid public metadata");
        if(p.payload==null||p.payload.overallExplanation==null||p.payload.overallExplanation.length()>20000||p.payload.nodes==null||p.payload.edges==null||p.payload.nodes.size()>100||p.payload.edges.size()>300||p.linkedNodeIds==null||p.linkedLectureIds==null||p.linkedNodeIds.size()>100||p.linkedLectureIds.size()>100)throw new IllegalArgumentException("Public content exceeds limits");
        int links=0;Set<String> ids=new HashSet<>();
        for(PublicNode n:p.payload.nodes){if(n==null||n.id==null||!ids.add(n.id)||n.title==null||n.title.length()>200||n.explanation==null||n.explanation.length()>4000||n.examples==null||n.links==null||n.position==null||!Float.isFinite(n.position.x)||!Float.isFinite(n.position.y))throw new IllegalArgumentException("Invalid public node");links+=n.links.size();for(String s:n.links)if(s==null||!s.matches("https?://[^\\s]+"))throw new IllegalArgumentException("Invalid reference link");for(String s:n.examples)if(s==null||s.length()>4000)throw new IllegalArgumentException("Invalid example");}
        if(links>20)throw new IllegalArgumentException("At most 20 public links");Set<String> edges=new HashSet<>();
        for(PublicEdge e:p.payload.edges)if(e==null||e.id==null||!edges.add(e.id)||!ids.contains(e.fromNodeId)||!ids.contains(e.toNodeId)||e.fromNodeId.equals(e.toNodeId)||!Set.of("prerequisite","related","learning_order").contains(e.type)||e.reason==null||e.reason.length()>4000)throw new IllegalArgumentException("Invalid public connection");
        List<edu.xjtlu.csi301.fogmap.logic.graph.GraphRules.Link> graph=new ArrayList<>();for(PublicEdge e:p.payload.edges)graph.add(new edu.xjtlu.csi301.fogmap.logic.graph.GraphRules.Link(e.fromNodeId,e.toNodeId,e.type));if(!edu.xjtlu.csi301.fogmap.logic.graph.GraphRules.acyclic(ids,graph))throw new IllegalArgumentException("Cyclic public prerequisites");
        if(GSON.toJson(p).getBytes(StandardCharsets.UTF_8).length>512*1024)throw new IllegalArgumentException("Public snapshot exceeds 512 KiB; choose less content");
    }
    public static PersonalDocument copy(Post p,String uid){validate(p);PersonalDocument d=new PersonalDocument();d.ownerUid=uid;d.courseId=p.courseId;d.courseVersionId=p.courseVersionId;d.title=p.title;d.overallExplanation=p.payload.overallExplanation;d.linkedNodeIds=new ArrayList<>(p.linkedNodeIds);
        for(PublicNode n:p.payload.nodes){PersonalDocument.Node v=new PersonalDocument.Node();v.id=n.id;v.title=n.title;v.sourceNodeId=n.sourceNodeId;v.explanation=n.explanation;v.examples=new ArrayList<>(n.examples);v.links=new ArrayList<>(n.links);v.position=new PersonalDocument.Position(n.position.x,n.position.y);d.nodes.add(v);}
        for(PublicEdge e:p.payload.edges){PersonalDocument.Edge v=new PersonalDocument.Edge();v.id=e.id;v.fromNodeId=e.fromNodeId;v.toNodeId=e.toNodeId;v.type=e.type;v.reason=e.reason;d.edges.add(v);}
        return DocumentRules.copy(d,uid,DocumentRules.origin("shared",p.id,p.revision,p.authorDisplayName));
    }
}
