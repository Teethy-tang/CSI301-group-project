package edu.xjtlu.csi301.fogmap.ui.personal;

import android.os.*;
import android.view.View;
import android.widget.*;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.data.local.*;
import edu.xjtlu.csi301.fogmap.data.model.*;
import edu.xjtlu.csi301.fogmap.logic.graph.*;
import edu.xjtlu.csi301.fogmap.ui.account.AuthenticatedFragment;
import edu.xjtlu.csi301.fogmap.ui.graph.GraphView;
import java.util.*;
import java.util.stream.Collectors;

public final class PersonalFragment extends AuthenticatedFragment {
    private EditorViewModel model;private CourseData data;private TextView status;private GraphView graph;
    private final Handler handler=new Handler(Looper.getMainLooper());private Runnable saveDraft;
    private OnBackPressedCallback backCallback;
    private final Runnable clearSession=()->{handler.removeCallbacksAndMessages(null);if(model!=null){model.document=null;model.dirty=false;model.saving=false;model.loaded=false;model.uid=null;}if(backCallback!=null)backCallback.setEnabled(false);};
    @Override public void onCreate(Bundle state){super.onCreate(state);model=new ViewModelProvider(this).get(EditorViewModel.class);app().session().onCleanup(clearSession);}
    @Override public void onDestroy(){app().session().removeCleanup(clearSession);super.onDestroy();}
    @Override public void onViewCreated(@NonNull View view,Bundle saved){model=new ViewModelProvider(this).get(EditorViewModel.class);super.onViewCreated(view,saved);
        backCallback=new OnBackPressedCallback(false){@Override public void handleOnBackPressed(){leave(()->{setEnabled(false);back();});}};
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),backCallback);
        model.savedRevision.observe(getViewLifecycleOwner(),revision->{if(status!=null&&!model.dirty)status.setText(R.string.saved);if(backCallback!=null)backCallback.setEnabled(model.dirty);});
        if(model.document!=null)backCallback.setEnabled(model.dirty);
    }
    @Override protected void renderAccount(){
        if(!Objects.equals(model.uid,token.uid())){model.document=null;model.loaded=false;model.dirty=false;model.uid=token.uid();}
        if(arg("courseId")==null){featureHeader(getString(R.string.personal),R.string.style_personal_intro,false);button(R.string.review_short,()->go(R.id.review,null)).setIconResource(R.drawable.ic_duo_arrow_counter_clockwise);section(R.string.choose_course);courseChoices(R.id.personal);return;}
        data=app().courses().get(arg("courseId"));if(data==null){label(R.string.loading);return;}
        if(arg("documentId")!=null){if(model.loaded){editor();return;}loadDocument();return;}
        clear();featureHeader(data.course.code+" · "+getString(R.string.personal),R.string.notes_course_intro,false);caption(getString(R.string.local_short));
        if(arg("nodeId")!=null){CourseData.Node n=data.node(arg("nodeId"));if(n!=null){text(n.title,18);button(R.string.copy_preset,()->{PersonalDocument d=DocumentRules.fromPreset(data,n.id,token.uid());openNew(d);});}}
        button(R.string.new_document,()->{PersonalDocument d=new PersonalDocument();d.ownerUid=token.uid();d.courseId=data.course.id;d.courseVersionId=data.course.courseVersionId;if(arg("nodeId")!=null)d.linkedNodeIds.add(arg("nodeId"));openNew(d);});
        app().local().run(token,db->{List<PersonalDocument> docs=new ArrayList<>();Set<String> ids=new HashSet<>();for(DocumentEntity e:db.dao().documents(data.course.id)){docs.add(app().local().gson.fromJson(e.payload,PersonalDocument.class));ids.add(e.id);}for(DraftEntity draft:db.dao().drafts(data.course.id))if(!ids.contains(draft.documentId))docs.add(app().local().gson.fromJson(draft.payload,PersonalDocument.class));return docs;},docs->{if(!alive())return;List<Row> rows=new ArrayList<>();for(PersonalDocument d:docs)if(arg("nodeId")==null||d.linkedNodeIds.contains(arg("nodeId")))rows.add(new Row(d.title.isBlank()?getString(R.string.new_document):d.title,d.overallExplanation,()->openId(d.id)));if(rows.isEmpty())label(R.string.empty_personal);else rows(rows);},this::error);
    }
    private void openNew(PersonalDocument d){app().local().draft(token,d,ok->{if(alive())openId(d.id);},this::error);}
    private void openId(String id){Bundle b=scope(data.course.id,arg("lectureId"),arg("nodeId"));b.putString("documentId",id);go(R.id.personal,b);}
    private record Loaded(DocumentEntity document,DraftEntity draft){}
    private void loadDocument(){label(R.string.loading);app().local().run(token,db->new Loaded(db.dao().document(arg("documentId")),db.dao().draft(arg("documentId"))),loaded->{
        if(!alive())return;
        if(loaded.document==null&&loaded.draft==null){clear();label(R.string.missing_content);return;}
        if(loaded.document!=null)model.document=app().local().gson.fromJson(loaded.document.payload,PersonalDocument.class);
        if(loaded.draft!=null){
            if(loaded.document==null){model.document=app().local().gson.fromJson(loaded.draft.payload,PersonalDocument.class);model.dirty=true;model.loaded=true;editor();return;}
            if(loaded.draft.baseRevision==loaded.document.revision){model.loaded=true;editor();new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.recover_draft).setPositiveButton(R.string.restore,(a,b)->{model.document=app().local().gson.fromJson(loaded.draft.payload,PersonalDocument.class);model.dirty=true;editor();}).setNegativeButton(R.string.discard,(a,b)->discardDraft(()->{model.loaded=true;editor();})).show();return;}
            // A stale draft is retained and may be recovered as a new independent document.
            new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.revision_conflict).setPositiveButton(R.string.restore,(a,b)->{PersonalDocument stale=app().local().gson.fromJson(loaded.draft.payload,PersonalDocument.class);PersonalDocument copy=DocumentRules.copy(stale,token.uid(),stale.origin);openNew(copy);}).setNegativeButton(R.string.close,null).show();
        }
        model.loaded=true;editor();
    },this::error);}
    private void editor(){
        clear();PersonalDocument d=model.document;if(d==null)return;caption(getString(R.string.local_short));
        TextInputEditText title=input(R.string.title,d.title,false),overall=input(R.string.overall,d.overallExplanation,true);
        watch(title,s->{d.title=s;changed();});watch(overall,s->{d.overallExplanation=s;changed();});
        status=label(model.dirty?R.string.draft_saved:R.string.saved);
        button(R.string.save,()->save(null));disclosure(R.string.graph_guide,()->caption(getString(R.string.edit_hint)));graph=new GraphView(requireContext());
        graph.setGraph(d.nodes.stream().map(n->new GraphView.Item(n.id,n.title,n.position.x,n.position.y)).collect(Collectors.toList()),d.edges.stream().map(e->new GraphRules.Link(e.fromNodeId,e.toNodeId,e.type)).collect(Collectors.toList()),true);
        graph.setEditing(true,(id,x,y)->{for(PersonalDocument.Node n:d.nodes)if(n.id.equals(id)){n.position.x=x;n.position.y=y;changed();break;}});graph.setOnSelect(id->d.nodes.stream().filter(n->n.id.equals(id)).findFirst().ifPresent(this::editNode));content.addView(graph,new LinearLayout.LayoutParams(-1,dp(280)));graph.post(graph::focus);
        button(R.string.fit_full_map,graph::focus);button(R.string.add_node,()->editNode(null));button(R.string.add_edge,this::addEdge);
        disclosure(R.string.local_storage_details,()->caption(getString(R.string.local_only)));
        section(R.string.directory);rows(d.nodes.stream().map(n->new Row(n.title,n.explanation,()->editNode(n))).collect(Collectors.toList()));
        section(R.string.relations);for(PersonalDocument.Edge e:d.edges)card(()->{caption(typeLabel(e.type));text(nodeTitle(e.fromNodeId)+" → "+nodeTitle(e.toNodeId),16);text(e.reason,15);button(R.string.edit,()->editEdge(e));});
        button(R.string.preview,()->{if(model.dirty){save(()->publish());}else publish();});
        bookmarkButton("document",d.id,d.courseVersionId,d.title);
        button(R.string.delete,()->new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.delete).setMessage(R.string.delete_document_body).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.delete,(a,b)->{
            handler.removeCallbacksAndMessages(null);app().local().run(token,db->{db.runInTransaction(()->{db.dao().deleteDocument(d.id);db.dao().deleteDraft(d.id);});return true;},ok->{model.dirty=false;if(backCallback!=null)backCallback.setEnabled(false);back();},this::error);
        }).show());if(backCallback!=null)backCallback.setEnabled(model.dirty);
    }
    private void publish(){Bundle b=scope(data.course.id,null,null);b.putString("documentId",model.document.id);b.putBoolean("publish",true);go(R.id.community,b);}
    private String nodeTitle(String id){return model.document.nodes.stream().filter(n->n.id.equals(id)).map(n->n.title).findFirst().orElse(id);}
    private String typeLabel(String type){return getString(type.equals("prerequisite")?R.string.prerequisite:type.equals("related")?R.string.related:R.string.learning_order);}
    private void changed(){model.dirty=true;if(backCallback!=null)backCallback.setEnabled(true);if(status!=null)status.setText(R.string.unsaved_title);if(saveDraft!=null)handler.removeCallbacks(saveDraft);saveDraft=this::persistDraft;handler.postDelayed(saveDraft,250);}
    private void persistDraft(){if(!model.dirty||model.saving||model.document==null||token==null)return;app().local().draft(token,model.document,ok->{if(alive()&&status!=null&&model.dirty)status.setText(R.string.draft_saved);},e->{if(alive())error(e);});}
    private void save(Runnable after){if(model.saving)return;if(model.document.title.isBlank()){message(R.string.required_title);return;}handler.removeCallbacksAndMessages(null);model.saving=true;
        String snapshot=app().local().gson.toJson(model.document);app().local().save(token,model.document,saved->{model.saving=false;if(model.document==null||!model.document.id.equals(saved.id))return;boolean unchanged=snapshot.equals(app().local().gson.toJson(model.document));model.document.revision=saved.revision;model.document.updatedAt=saved.updatedAt;if(unchanged){model.dirty=false;model.savedRevision.setValue(saved.revision);if(alive()&&after!=null)after.run();}else{persistDraft();}},e->{model.saving=false;if(alive())error(e);});}
    public void leave(Runnable action){if(model==null||!model.dirty){action.run();return;}new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.unsaved_title).setMessage(R.string.unsaved_body).setPositiveButton(R.string.save,(d,w)->save(action)).setNegativeButton(R.string.discard,(d,w)->discardDraft(action)).setNeutralButton(R.string.keep_editing,null).show();}
    private void discardDraft(Runnable after){handler.removeCallbacksAndMessages(null);app().local().run(token,db->{db.dao().deleteDraft(model.document.id);return db.dao().document(model.document.id);},v->{model.document=v==null?null:app().local().gson.fromJson(v.payload,PersonalDocument.class);model.loaded=false;model.dirty=false;if(backCallback!=null)backCallback.setEnabled(false);after.run();},this::error);}
    private List<String> lines(EditText e){return Arrays.stream(e.getText().toString().split("\\R")).map(String::trim).filter(s->!s.isEmpty()).collect(Collectors.toCollection(ArrayList::new));}
    private void editNode(PersonalDocument.Node original){
        PersonalDocument.Node node=original==null?new PersonalDocument.Node():app().local().gson.fromJson(app().local().gson.toJson(original),PersonalDocument.Node.class);
        LinearLayout old=content,form=new LinearLayout(requireContext());form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(20),0,dp(20),0);content=form;
        TextInputEditText title=input(R.string.node_title,node.title,false),explanation=input(R.string.node_explanation,node.explanation,true),examples=input(R.string.node_examples,String.join("\n",node.examples),true),links=input(R.string.node_links,String.join("\n",node.links),true);content=old;
        ScrollView scroll=new ScrollView(requireContext());scroll.addView(form);
        var builder=new MaterialAlertDialogBuilder(requireContext()).setTitle(original==null?R.string.add_node:R.string.edit).setView(scroll).setPositiveButton(R.string.save,null).setNegativeButton(R.string.cancel,null);
        if(original!=null)builder.setNeutralButton(R.string.delete,(a,b)->deleteNode(original));
        var dialog=builder.create();dialog.setOnShowListener(v->dialog.getButton(-1).setOnClickListener(w->{node.title=title.getText().toString().trim();node.explanation=explanation.getText().toString();node.examples=lines(examples);node.links=lines(links);if(node.title.isBlank()){title.setError(getString(R.string.required_title));return;}if(node.links.stream().anyMatch(s->!s.matches("https?://[^\\s]+"))){links.setError(getString(R.string.node_links));return;}
            if(original!=null)model.document.nodes.set(model.document.nodes.indexOf(original),node);else{node.position=new PersonalDocument.Position((model.document.nodes.size()%2)*200,(model.document.nodes.size()/2)*125);model.document.nodes.add(node);}changed();dialog.dismiss();editor();}));dialog.show();
    }
    private void deleteNode(PersonalDocument.Node node){int count=(int)model.document.edges.stream().filter(e->e.fromNodeId.equals(node.id)||e.toNodeId.equals(node.id)).count();new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.delete).setMessage(getString(R.string.delete_node_body,count)).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.delete,(a,b)->{model.document.edges.removeIf(e->e.fromNodeId.equals(node.id)||e.toNodeId.equals(node.id));model.document.nodes.remove(node);changed();editor();}).show();}
    private void addEdge(){List<PersonalDocument.Node> nodes=model.document.nodes;if(nodes.size()<2){message(R.string.add_node);return;}String[] titles=nodes.stream().map(n->n.title).toArray(String[]::new);new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.select_start).setItems(titles,(a,start)->new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.select_end).setItems(titles,(b,end)->{PersonalDocument.Edge e=new PersonalDocument.Edge();e.fromNodeId=nodes.get(start).id;e.toNodeId=nodes.get(end).id;e.type="related";editEdge(e);}).show()).show();}
    private void editEdge(PersonalDocument.Edge original){boolean existing=model.document.edges.contains(original);PersonalDocument.Edge e=app().local().gson.fromJson(app().local().gson.toJson(original),PersonalDocument.Edge.class);
        LinearLayout form=new LinearLayout(requireContext());form.setOrientation(LinearLayout.VERTICAL);Spinner type=new Spinner(requireContext());String[] types={"prerequisite","related","learning_order"};type.setAdapter(new ArrayAdapter<>(requireContext(),android.R.layout.simple_spinner_dropdown_item,Arrays.stream(types).map(this::typeLabel).toArray(String[]::new)));type.setSelection(Arrays.asList(types).indexOf(e.type));form.addView(type);EditText reason=new EditText(requireContext());reason.setHint(R.string.connection_reason);reason.setText(e.reason);form.addView(reason);android.widget.Button reverse=new android.widget.Button(requireContext());reverse.setText(R.string.reverse_edge);reverse.setOnClickListener(v->{String start=e.fromNodeId;e.fromNodeId=e.toNodeId;e.toNodeId=start;reverse.setText(getString(R.string.reverse_edge)+"\n"+nodeTitle(e.fromNodeId)+" → "+nodeTitle(e.toNodeId));});form.addView(reverse);
        var builder=new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.add_edge).setView(form).setPositiveButton(R.string.save,null).setNegativeButton(R.string.cancel,null);if(existing)builder.setNeutralButton(R.string.delete,(a,b)->{model.document.edges.remove(original);changed();editor();});var dialog=builder.create();dialog.setOnShowListener(v->dialog.getButton(-1).setOnClickListener(w->{e.type=types[type.getSelectedItemPosition()];e.reason=reason.getText().toString();PersonalDocument copy=DocumentRules.clone(model.document);copy.edges.removeIf(i->i.id.equals(e.id));copy.edges.add(e);try{DocumentRules.validate(copy);model.document=copy;changed();dialog.dismiss();editor();}catch(IllegalArgumentException ex){reason.setError(getString(R.string.invalid_graph));}}));dialog.show();
    }
    @Override public void onStop(){persistDraft();super.onStop();}
    @Override public void onSaveInstanceState(@NonNull Bundle out){persistDraft();super.onSaveInstanceState(out);}
    @Override public void onDestroyView(){handler.removeCallbacksAndMessages(null);status=null;graph=null;super.onDestroyView();}
}
