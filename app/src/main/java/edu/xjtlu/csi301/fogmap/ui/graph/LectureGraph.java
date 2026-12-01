package edu.xjtlu.csi301.fogmap.ui.graph;

import android.content.Context;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.data.model.CourseData;
import edu.xjtlu.csi301.fogmap.logic.graph.GraphRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Course-level connections summarise reviewed links between concepts in different lectures. */
public final class LectureGraph {
    private final Context context;
    private final List<CourseData.Lecture> lectures;
    private final Map<String,CourseData.Lecture> lecturesById = new HashMap<>();
    private final Map<GraphRules.Link,List<String>> connections = new LinkedHashMap<>();

    public LectureGraph(Context context, CourseData data) {
        this.context = context;
        lectures = data.lectures;
        for (CourseData.Lecture lecture : lectures) lecturesById.put(lecture.id, lecture);
        Map<String,CourseData.Node> nodes = new HashMap<>();
        for (CourseData.Node node : data.nodes) nodes.put(node.id, node);
        for (CourseData.Edge edge : data.edges) {
            CourseData.Node from = nodes.get(edge.fromNodeId);
            CourseData.Node to = nodes.get(edge.toNodeId);
            if (from == null || to == null || from.lectureId.equals(to.lectureId)
                    || !lecturesById.containsKey(from.lectureId) || !lecturesById.containsKey(to.lectureId)
                    || !"reviewed".equals(edge.verificationStatus)) continue;
            GraphRules.Link pair = from.lectureId.compareTo(to.lectureId) < 0
                    ? new GraphRules.Link(from.lectureId, to.lectureId, "related")
                    : new GraphRules.Link(to.lectureId, from.lectureId, "related");
            connections.computeIfAbsent(pair, ignored -> new ArrayList<>())
                    .add(context.getString(R.string.lecture_connection_reason,
                            lecturesById.get(from.lectureId).lectureNumber, from.title,
                            "prerequisite".equals(edge.type) ? "→" : "↔",
                            lecturesById.get(to.lectureId).lectureNumber, to.title, edge.reason));
        }
    }

    public List<GraphView.Item> items() {
        return lectures.stream().map(lecture -> {
            String badge = String.format(Locale.ROOT, "L%02d", lecture.lectureNumber);
            int separator = lecture.title.indexOf(": ");
            String topic = separator < 0 ? lecture.title : lecture.title.substring(separator + 2);
            return new GraphView.Item(lecture.id,
                    context.getString(R.string.lecture_format, lecture.lectureNumber, lecture.title), badge, topic);
        }).collect(Collectors.toList());
    }

    public void render(GraphView view, List<GraphView.Item> items) {
        view.setLectureGraph(items, List.copyOf(connections.keySet()));
        view.setOnLinkSelect(this::showConnection);
    }

    public boolean hasConnections() {
        return !connections.isEmpty();
    }

    public void browseConnections() {
        List<GraphRules.Link> pairs = List.copyOf(connections.keySet());
        new MaterialAlertDialogBuilder(context).setTitle(R.string.lecture_connections)
                .setItems(pairs.stream().map(this::connectionTitle).toArray(String[]::new),
                        (dialog, index) -> showConnection(pairs.get(index)))
                .setNegativeButton(R.string.cancel, null).show();
    }

    private void showConnection(GraphRules.Link link) {
        new MaterialAlertDialogBuilder(context).setTitle(connectionTitle(link))
                .setMessage(String.join("\n\n", connections.get(link)))
                .setPositiveButton(R.string.close, null).show();
    }

    private String connectionTitle(GraphRules.Link link) {
        return context.getString(R.string.lecture_connection_title,
                lecturesById.get(link.from()).lectureNumber, lecturesById.get(link.to()).lectureNumber);
    }
}
