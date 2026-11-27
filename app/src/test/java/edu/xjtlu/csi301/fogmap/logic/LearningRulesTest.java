package edu.xjtlu.csi301.fogmap.logic;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import edu.xjtlu.csi301.fogmap.data.model.*;
import edu.xjtlu.csi301.fogmap.logic.search.SearchEngine;
import edu.xjtlu.csi301.fogmap.logic.graph.*;

public class LearningRulesTest {
    private CourseData.Node node(String id,String title,String alias,String body,int order){CourseData.Node n=new CourseData.Node();n.id=id;n.courseVersionId="course";n.lectureId="lecture";n.title=title;n.aliases=List.of(alias);n.summary=body;n.explanation="";n.displayOrder=order;return n;}
    @Test public void searchNormalizesWidthAndOrdersAliasesBeforeBody(){
        var title=node("title","UDP","","",4);var alias=node("alias","User Datagram Protocol","udp","",3);var partial=node("partial","UDP header","","",2);var body=node("body","Sockets","","uses UDP",1);var foreign=node("foreign","UDP","","",0);foreign.courseVersionId="other";
        assertEquals(List.of(title,alias,partial,body),SearchEngine.search(List.of(body,foreign,partial,alias,title),"course","lecture","　ＵＤＰ  "));
        assertTrue(SearchEngine.search(List.of(title),"course","other","UDP").isEmpty());
        assertEquals(1,SearchEngine.rank(node("cn","Sockets","套接字","",0),"套接字"));
    }
    @Test public void graphTraversalTerminatesWithLearningCycles(){var links=List.of(new GraphRules.Link("a","b","learning_order"),new GraphRules.Link("b","a","learning_order"));assertEquals(Set.of("a","b"),GraphRules.neighbours("a",links,100));assertTrue(GraphRules.acyclic(List.of("a","b"),links));assertFalse(GraphRules.acyclic(List.of("a","b"),List.of(new GraphRules.Link("a","b","prerequisite"),new GraphRules.Link("b","a","prerequisite"))));}
    @Test public void copyingRekeysAllInternalReferencesAndIsIndependent(){PersonalDocument d=new PersonalDocument();d.ownerUid="a";d.courseId="c";d.courseVersionId="v";PersonalDocument.Node a=new PersonalDocument.Node(),b=new PersonalDocument.Node();a.title="Original";d.nodes.addAll(List.of(a,b));PersonalDocument.Edge e=new PersonalDocument.Edge();e.fromNodeId=a.id;e.toNodeId=b.id;e.type="related";d.edges.add(e);PersonalDocument copy=DocumentRules.copy(d,"b",DocumentRules.origin("shared","post",1,"Author"));assertNotEquals(d.id,copy.id);assertNotEquals(a.id,copy.nodes.get(0).id);assertEquals(copy.nodes.get(0).id,copy.edges.get(0).fromNodeId);copy.nodes.get(0).title="Changed";assertEquals("Original",a.title);assertEquals("b",copy.ownerUid);}
}
