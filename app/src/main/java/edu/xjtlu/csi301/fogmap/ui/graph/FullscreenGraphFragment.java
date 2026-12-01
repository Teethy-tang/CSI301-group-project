package edu.xjtlu.csi301.fogmap.ui.graph;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.*;
import androidx.navigation.fragment.NavHostFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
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
    private List<GraphView.Item> items=List.of();
    public FullscreenGraphFragment(){super(R.layout.fragment_fullscreen_graph);}
    private String arg(String key){return requireArguments().getString(key);}
    @Override public void onViewCreated(@NonNull View view,Bundle saved){
        model=new ViewModelProvider(this).get(State.class);
        graph=view.findViewById(R.id.fullscreen_graph_view);graph.setMinimumHeight(0);
        view.findViewById(R.id.graph_focus).setOnClickListener(v->graph.animateFocus());
        view.findViewById(R.id.graph_zoom_in).setOnClickListener(v->graph.zoomIn());
        view.findViewById(R.id.graph_zoom_out).setOnClickListener(v->graph.zoomOut());
        view.findViewById(R.id.graph_exit).setOnClickListener(v->NavHostFragment.findNavController(this).popBackStack());
        view.findViewById(R.id.graph_list).setOnClickListener(v->new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.graph_items).setItems(items.stream().map(i->i.title).toArray(String[]::new),(d,index)->open(items.get(index).id)).setNegativeButton(R.string.cancel,null).show());
        FogMapApp app=(FogMapApp)requireActivity().getApplication();
        app.courses().state().observe(getViewLifecycleOwner(),state->{
            if(state.loading())return;
            data=app.courses().get(arg("courseId"));
            if(data==null){((TextView)view.findViewById(R.id.graph_scope)).setText(R.string.missing_content);return;}
            CourseData.Lecture lecture=data.lecture(arg("lectureId"));CourseData.Node node=data.node(arg("nodeId"));
            CourseData.Lecture selected=data.lecture(arg("selectedLectureId"));
            boolean conceptOverview=requireArguments().getBoolean("conceptOverview");
            TextView scopeLabel=view.findViewById(R.id.graph_scope);
            scopeLabel.setText(selected==null?data.course.code+(node!=null?" · "+node.title:lecture!=null?" · "+lecture.title:"")
                    :getString(R.string.lecture_switch_scope,data.course.code,selected.lectureNumber));
            List<GraphRules.Link> links=data.edges.stream().map(e->new GraphRules.Link(e.fromNodeId,e.toNodeId,e.type)).collect(Collectors.toList());
            if(conceptOverview){
                scopeLabel.setText(getString(R.string.concept_map_scope,data.course.code));
                items=new ConceptOverview(data,true).render(graph);
                ((TextView)view.findViewById(R.id.graph_focus)).setText(R.string.fit_full_map);
            }else if(lecture==null&&node==null){
                LectureGraph lectures=new LectureGraph(requireContext(),data);
                items=lectures.items();
                lectures.render(graph,items);
                graph.setSelected(arg("selectedLectureId"));
                View connections=view.findViewById(R.id.graph_connections);
                connections.setVisibility(lectures.hasConnections()?View.VISIBLE:View.GONE);
                connections.setOnClickListener(v->lectures.browseConnections());
            }else{
                Set<String> scope=node==null?data.nodes.stream().filter(n->n.lectureId.equals(lecture.id)).map(n->n.id).collect(Collectors.toSet()):GraphRules.neighbours(node.id,links,requireArguments().getInt("depth",1));
                items=data.nodes.stream().filter(n->scope.contains(n.id)).map(n->new GraphView.Item(n.id,n.title,0,0)).collect(Collectors.toList());
                links=links.stream().filter(l->scope.contains(l.from())&&scope.contains(l.to())).collect(Collectors.toList());
                graph.setGraph(items,links,false);
                graph.setSelected(arg("nodeId"));
            }
            view.findViewById(R.id.graph_zoom_controls).setVisibility(
                    conceptOverview||(lecture==null&&node==null)?View.VISIBLE:View.GONE);
            graph.setOnSelect(this::open);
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
    private void open(String id){
        if(data==null)return;
        MainActivity activity=(MainActivity)requireActivity();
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
