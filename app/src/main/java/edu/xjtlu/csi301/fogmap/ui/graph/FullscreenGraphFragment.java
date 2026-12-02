package edu.xjtlu.csi301.fogmap.ui.graph;

import android.os.Bundle;
import android.view.View;
import androidx.core.view.ViewCompat;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.*;
import androidx.navigation.fragment.NavHostFragment;
import edu.xjtlu.csi301.fogmap.*;
import edu.xjtlu.csi301.fogmap.data.model.CourseData;
import edu.xjtlu.csi301.fogmap.logic.graph.GraphRules;
import edu.xjtlu.csi301.fogmap.ui.MainActivity;
import java.util.*;
import java.util.stream.Collectors;

/** Rebuilds the same preset scope from IDs; only the small viewport travels between pages. */
public final class FullscreenGraphFragment extends Fragment {
    public static final class State extends ViewModel {
        final SavedStateHandle saved;
        public State(SavedStateHandle saved){this.saved=saved;}
    }
    private GraphView graph;
    private State model;
    private CourseData data;
    private CharSequence graphTitle;
    private List<GraphView.Item> items=List.of();
    public FullscreenGraphFragment(){super(R.layout.fragment_fullscreen_graph);}
    private String arg(String key){return requireArguments().getString(key);}
    @Override public void onViewCreated(@NonNull View view,Bundle saved){
        model=new ViewModelProvider(this).get(State.class);
        graph=view.findViewById(R.id.fullscreen_graph_view);graph.setMinimumHeight(0);
        view.findViewById(R.id.graph_focus).setOnClickListener(v->graph.animateFocus());
        graph.setBackgroundColor(requireContext().getColor(R.color.fogmap_graph_canvas_translucent));
        ViewCompat.addAccessibilityAction(graph, getString(R.string.zoom_in), (v, args) -> {
            graph.zoomIn();
            return true;
        });
        ViewCompat.addAccessibilityAction(graph, getString(R.string.zoom_out), (v, args) -> {
            graph.zoomOut();
            return true;
        });
        View listButton = view.findViewById(R.id.graph_list);
        View connections = view.findViewById(R.id.graph_connections);
        listButton.setOnClickListener(v -> {
            List<GraphView.Item> choices = items;
            int title = requireArguments().getBoolean("conceptOverview")
                    ? R.string.browse_concepts : R.string.graph_items;
            GraphItemPicker.show(requireContext(), title,
                    choices.stream().map(item -> item.title).toArray(String[]::new),
                    index -> open(choices.get(index).id));
        });
        FogMapApp app=(FogMapApp)requireActivity().getApplication();
        app.courses().state().observe(getViewLifecycleOwner(),state->{
            if(state.loading())return;
            data=app.courses().get(arg("courseId"));
            if(data==null){
                graphTitle = getString(R.string.missing_content);
                updateTitle();
                return;
            }
            CourseData.Lecture lecture=data.lecture(arg("lectureId"));CourseData.Node node=data.node(arg("nodeId"));
            CourseData.Lecture selected=data.lecture(arg("selectedLectureId"));
            boolean conceptOverview=requireArguments().getBoolean("conceptOverview");
            if (conceptOverview) {
                graphTitle = getString(R.string.concept_map_scope, data.course.code);
            } else if (selected != null) {
                graphTitle = getString(R.string.lecture_switch_scope, data.course.code, selected.numberLabel());
            } else if (node != null || lecture != null) {
                graphTitle = getString(R.string.graph_detail_scope, data.course.code,
                        node != null ? node.title : lecture.title);
            } else {
                graphTitle = getString(R.string.lecture_map_scope, data.course.code);
            }
            updateTitle();
            List<GraphRules.Link> links=data.edges.stream().map(e->new GraphRules.Link(e.fromNodeId,e.toNodeId,e.type)).collect(Collectors.toList());
            if(conceptOverview){
                ConceptOverview overview = new ConceptOverview(data, true);
                items = overview.render(graph);
                configureConnections(connections, overview.links());
            }else if(lecture==null&&node==null){
                LectureGraph lectures=new LectureGraph(requireContext(),data);
                items=lectures.items();
                lectures.render(graph,items);
                graph.setSelected(arg("selectedLectureId"));
                connections.setContentDescription(getString(R.string.lecture_connections));
                connections.setTooltipText(getString(R.string.lecture_connections));
                connections.setVisibility(lectures.hasConnections()?View.VISIBLE:View.GONE);
                connections.setOnClickListener(v->lectures.browseConnections());
            }else{
                Set<String> scope=node==null?data.nodes.stream().filter(n->n.lectureId.equals(lecture.id)).map(n->n.id).collect(Collectors.toSet()):GraphRules.neighbours(node.id,links,requireArguments().getInt("depth",1));
                items=data.nodes.stream().filter(n->scope.contains(n.id)).map(n->new GraphView.Item(n.id,n.title,0,0)).collect(Collectors.toList());
                links=links.stream().filter(l->scope.contains(l.from())&&scope.contains(l.to())).collect(Collectors.toList());
                graph.setGraph(items,links,false);
                graph.setSelected(arg("nodeId"));
                configureConnections(connections, links);
            }
            listButton.setEnabled(!items.isEmpty());
            GraphExploration.configure(graph, view.findViewById(R.id.graph_open_focused), this::open, false);
            Bundle viewport=model.saved.get("viewport");if(viewport==null)viewport=requireArguments().getBundle("viewport");
            GraphView current=graph;
            Bundle initial=viewport;
            current.post(()->{
                if(initial!=null)current.viewport(initial);
                else if(conceptOverview)current.focusCourseForReading();
                else current.focus();
            });
        });
    }
    private void configureConnections(View button, List<GraphRules.Link> links) {
        GraphExploration.connectConcepts(graph, data);
        button.setVisibility(links.isEmpty() ? View.GONE : View.VISIBLE);
        button.setContentDescription(getString(R.string.relations));
        button.setTooltipText(getString(R.string.relations));
        button.setOnClickListener(view -> GraphExploration.browseConnections(requireContext(), data, links));
    }
    @Override public void onResume() {
        super.onResume();
        updateTitle();
    }
    private void updateTitle() {
        if (graphTitle != null) ((MainActivity) requireActivity()).setFullscreenGraphTitle(graphTitle);
    }
    private void open(String id){
        if(data==null)return;
        MainActivity activity=(MainActivity)requireActivity();
        if (id.equals(arg("nodeId"))) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        String previousLecture=arg("selectedLectureId");
        if(previousLecture!=null){
            NavHostFragment.findNavController(this).popBackStack();
            if(previousLecture.equals(id))return;
        }else{
            capture();
        }
        Bundle next=new Bundle();
        next.putString("courseId",data.course.id);
        CourseData.Node node=data.node(id);
        next.putString("lectureId",node==null?id:node.lectureId);
        if(node!=null)next.putString("nodeId",node.id);
        activity.navigate(R.id.study,next);
    }
    private void capture(){if(graph==null||model==null)return;Bundle viewport=graph.viewport();model.saved.set("viewport",viewport);String key=arg("resultKey");if(key!=null){Bundle result=new Bundle();result.putBundle("viewport",viewport);getParentFragmentManager().setFragmentResult(key,result);}}
    @Override public void onPause(){capture();super.onPause();}
    @Override public void onSaveInstanceState(@NonNull Bundle out){capture();super.onSaveInstanceState(out);}
    @Override public void onDestroyView(){graph=null;super.onDestroyView();}
}
