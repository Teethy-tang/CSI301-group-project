package edu.xjtlu.csi301.fogmap.ui.graph;

import android.content.Context;
import android.view.View;
import android.widget.TextView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.data.model.CourseData;
import edu.xjtlu.csi301.fogmap.logic.graph.GraphRules;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** The same focus action and relationship details are available in embedded and full-screen graphs. */
public final class GraphExploration {
    private GraphExploration() {}

    public static void configure(GraphView graph, TextView action, Consumer<String> open, boolean embedded) {
        graph.explore(open, item -> {
            action.setVisibility(item == null ? (embedded ? View.GONE : View.INVISIBLE) : View.VISIBLE);
            action.setText(item == null ? "" : graph.getContext().getString(R.string.graph_open_focused, item.title));
            action.setOnClickListener(item == null ? null : view -> open.accept(item.id));
        }, embedded);
    }

    public static void connectConcepts(GraphView graph, CourseData data) {
        graph.setOnLinkSelect(link -> show(graph.getContext(), data, link));
    }

    public static void browseConnections(Context context, CourseData data, List<GraphRules.Link> links) {
        GraphItemPicker.show(context, R.string.relations,
                links.stream().map(link -> endpoints(context, data, link)).toArray(String[]::new),
                index -> show(context, data, links.get(index)));
    }

    private static void show(Context context, CourseData data, GraphRules.Link link) {
        String reasons = data.edges.stream().filter(edge -> edge.fromNodeId.equals(link.from())
                && edge.toNodeId.equals(link.to()) && edge.type.equals(link.type()))
                .map(edge -> edge.reason).filter(reason -> reason != null && !reason.isBlank())
                .distinct().collect(Collectors.joining("\n\n"));
        int type = switch (link.type()) {
            case "prerequisite" -> R.string.prerequisite;
            case "learning_order" -> R.string.learning_order;
            default -> R.string.related;
        };
        String body = endpoints(context, data, link);
        if (!reasons.isEmpty()) body += "\n\n" + reasons;
        new MaterialAlertDialogBuilder(context).setTitle(type).setMessage(body)
                .setPositiveButton(R.string.close, null).show();
    }

    private static String endpoints(Context context, CourseData data, GraphRules.Link link) {
        return context.getString("related".equals(link.type()) ? R.string.graph_endpoints_related
                : R.string.graph_endpoints_directed, data.node(link.from()).title, data.node(link.to()).title);
    }
}
