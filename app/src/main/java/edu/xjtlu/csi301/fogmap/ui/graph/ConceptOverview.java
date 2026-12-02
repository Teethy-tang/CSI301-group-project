package edu.xjtlu.csi301.fogmap.ui.graph;

import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.data.model.CourseData;
import edu.xjtlu.csi301.fogmap.logic.graph.GraphRules;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Selects reviewed concepts and preserves their lecture groups in the full course map. */
public final class ConceptOverview {
    private final CourseData course;
    private final boolean fullCourse;
    private final List<CourseData.Node> nodes;
    private final List<GraphRules.Link> links;

    public ConceptOverview(CourseData course) {
        this(course,false);
    }

    public ConceptOverview(CourseData course,boolean fullCourse) {
        this.course=course;
        this.fullCourse=fullCourse;
        Set<String> ids = new LinkedHashSet<>();
        if(fullCourse){
            course.nodes.stream().filter(node->"reviewed".equals(node.verificationStatus))
                    .forEach(node->ids.add(node.id));
        }else if (course.course.overviewNodeIds != null) {
            for (String id : course.course.overviewNodeIds) {
                CourseData.Node node = course.node(id);
                if (node != null && "reviewed".equals(node.verificationStatus)) ids.add(node.id);
                if (ids.size() == 6) break;
            }
        }
        if (ids.isEmpty()) {
            Set<String> representedLectures = new HashSet<>();
            course.nodes.stream().filter(node -> "reviewed".equals(node.verificationStatus))
                    .sorted(Comparator.comparingInt(node -> node.displayOrder))
                    .filter(node -> representedLectures.add(node.lectureId)).limit(6)
                    .forEach(node -> ids.add(node.id));
        }
        nodes = ids.stream().map(course::node).collect(Collectors.toList());
        links = course.edges.stream().filter(edge -> "reviewed".equals(edge.verificationStatus)
                        && ids.contains(edge.fromNodeId) && ids.contains(edge.toNodeId))
                .map(edge -> new GraphRules.Link(edge.fromNodeId, edge.toNodeId, edge.type))
                .collect(Collectors.toList());
    }

    public List<CourseData.Node> nodes() {
        return nodes;
    }

    public List<GraphRules.Link> links() { return links; }

    public List<GraphView.Item> render(GraphView view) {
        List<GraphView.Item> items = new ArrayList<>();
        Map<String,List<GraphView.Item>> groups = new LinkedHashMap<>();
        for (CourseData.Node node : nodes) {
            String initials=Arrays.stream(node.title.split("[^A-Za-z0-9]+"))
                    .filter(word->!word.isEmpty()).map(word->word.substring(0,1))
                    .collect(Collectors.joining()).toUpperCase(Locale.ROOT);
            String shortTitle = node.aliases.stream()
                    .filter(alias -> alias.matches("[A-Z][A-Z0-9]{1,4}")&&alias.equals(initials))
                    .findFirst().orElse(node.title);
            if(fullCourse){
                CourseData.Lecture lecture=course.lecture(node.lectureId);
                String group=view.getContext().getString(R.string.lecture_number_only,lecture.numberLabel());
                String listTitle=view.getContext().getString(R.string.concept_with_lecture,group,node.title);
                GraphView.Item item=new GraphView.Item(node.id,listTitle,null,shortTitle);
                groups.computeIfAbsent(group,ignored->new ArrayList<>()).add(item);
                items.add(item);
            }else{
                items.add(new GraphView.Item(node.id,node.title,null,shortTitle));
            }
        }
        if(fullCourse)view.setCourseKnowledgeGraph(items,links,groups);
        else view.setConceptOverview(items,links);
        return items;
    }
}
