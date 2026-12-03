package edu.xjtlu.csi301.fogmap.ui.personal;

import android.os.*;
import android.view.View;
import android.widget.*;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;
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
    private LinearLayout workspacePane;
    private int workspaceGeneration;
    private boolean creatingMap;
    private final Runnable clearSession=()->{handler.removeCallbacksAndMessages(null);workspaceGeneration++;creatingMap=false;if(model!=null){model.document=null;model.dirty=false;model.saving=false;model.loaded=false;model.uid=null;model.bindWorkspace(null);}if(backCallback!=null)backCallback.setEnabled(false);};
    @Override public void onCreate(Bundle state){super.onCreate(state);model=new ViewModelProvider(this).get(EditorViewModel.class);app().session().onCleanup(clearSession);}
    @Override public void onDestroy(){app().session().removeCleanup(clearSession);super.onDestroy();}
    @Override public void onViewCreated(@NonNull View view,Bundle saved){model=new ViewModelProvider(this).get(EditorViewModel.class);super.onViewCreated(view,saved);
        backCallback=new OnBackPressedCallback(false){@Override public void handleOnBackPressed(){leave(()->{setEnabled(false);back();});}};
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),backCallback);
        model.savedRevision.observe(getViewLifecycleOwner(),revision->{if(status!=null&&!model.dirty)status.setText(R.string.saved);if(backCallback!=null)backCallback.setEnabled(model.dirty);});
        app().courses().state().observe(getViewLifecycleOwner(), state -> {
            if (!state.loading() && data == null && arg("courseId") != null && token != null
                    && token.uid() != null && alive()) renderAccount();
        });
        if(model.document!=null)backCallback.setEnabled(model.dirty);
    }
    @Override protected void renderAccount(){
        model.bindWorkspace(token.uid());
        if(!Objects.equals(model.uid,token.uid())){model.document=null;model.loaded=false;model.dirty=false;model.uid=token.uid();}
        if(arg("courseId")==null){featureHeader(getString(R.string.personal),R.string.style_personal_intro,false);button(R.string.review_short,()->go(R.id.review,null)).setIconResource(R.drawable.ic_duo_arrow_counter_clockwise);section(R.string.choose_course);courseChoices(R.id.personal);return;}
        data=app().courses().get(arg("courseId"));if(data==null){label(R.string.loading);return;}
        if(arg("documentId")!=null){if(model.loaded){editor();return;}loadDocument();return;}
        renderWorkspace();
    }

    private void renderWorkspace() {
        clear();
        featureHeader(data.course.code + " · " + getString(R.string.personal), 0, false);
        TabLayout tabs = new TabLayout(requireContext());
        tabs.setTabMode(TabLayout.MODE_FIXED);
        tabs.addTab(tabs.newTab().setText(R.string.my_maps), !model.savedTab());
        tabs.addTab(tabs.newTab().setText(R.string.saved_materials), model.savedTab());
        content.addView(tabs);
        workspacePane = new LinearLayout(requireContext());
        workspacePane.setOrientation(LinearLayout.VERTICAL);
        content.addView(workspacePane);
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                model.savedTab(tab.getPosition() == 1);
                renderWorkspacePane();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        renderWorkspacePane();
    }

    private void renderWorkspacePane() {
        int request = ++workspaceGeneration;
        workspacePane.removeAllViews();
        inWorkspace(() -> {
            if (model.savedTab()) loadSavedMaterials(request);
            else showMyMaps(request);
        });
    }

    private void inWorkspace(Runnable render) {
        LinearLayout page = content;
        content = workspacePane;
        try { render.run(); } finally { content = page; }
    }

    private boolean currentWorkspace(int request) {
        return alive() && workspacePane != null && workspaceGeneration == request;
    }

    private void showMyMaps(int request) {
        if(arg("nodeId")!=null){CourseData.Node n=data.node(arg("nodeId"));if(n!=null){text(n.title,18);button(R.string.copy_preset,()->{PersonalDocument d=DocumentRules.fromPreset(data,n.id,token.uid());openNew(d);});}}
        button(R.string.new_document,()->{PersonalDocument d=new PersonalDocument();d.ownerUid=token.uid();d.courseId=data.course.id;d.courseVersionId=data.course.courseVersionId;if(arg("nodeId")!=null)d.linkedNodeIds.add(arg("nodeId"));openNew(d);});
        var course = data;
        var local = app().local();
        app().local().run(token, db -> {
            List<PersonalDocument> documents = new ArrayList<>();
            Set<String> ids = new HashSet<>();
            for (DocumentEntity entry : db.dao().documents(course.course.id)) {
                documents.add(local.gson.fromJson(entry.payload, PersonalDocument.class));
                ids.add(entry.id);
            }
            for (DraftEntity draft : db.dao().drafts(course.course.id)) {
                if (!ids.contains(draft.documentId)) documents.add(local.gson.fromJson(draft.payload, PersonalDocument.class));
            }
            return documents;
        }, documents -> {
            if (!currentWorkspace(request)) return;
            List<Row> maps = documents.stream()
                    .filter(d -> arg("nodeId") == null || d.linkedNodeIds.contains(arg("nodeId")))
                    .map(d -> new Row(d.title.isBlank() ? getString(R.string.new_document) : d.title,
                            d.overallExplanation, () -> openId(d.id))).toList();
            inWorkspace(() -> { if (maps.isEmpty()) label(R.string.empty_personal); else rows(maps); });
        }, e -> { if (currentWorkspace(request)) inWorkspace(() -> error(e)); });
    }

    private record SavedMaterial(String key, String title, String detail, CourseData.Node node,
                                 Bookmark bookmark, Runnable open) {
        boolean selectable() { return node != null || bookmark.sharedPost(); }
    }

    private void loadSavedMaterials(int request) {
        var course = data;
        var local = app().local();
        var loading = label(R.string.loading);
        app().local().run(token, db -> {
            List<SavedMaterial> items = new ArrayList<>();
            String version = course.course.courseVersionId;
            for (LocalRecord row : db.dao().records("learningState")) {
                var state = local.gson.fromJson(row.payload, ScheduleData.LearningState.class);
                if (!state.bookmarked || !version.equals(state.courseVersionId)) continue;
                var node = course.node(state.targetId);
                if (node == null) continue;
                var lecture = course.lecture(node.lectureId);
                items.add(new SavedMaterial("concept:" + node.id, node.title, lecture == null ? "" : lecture.title,
                        node, null, () -> go(R.id.study, scope(course.course.id, node.lectureId, node.id))));
            }
            for (LocalRecord row : db.dao().records("bookmark")) {
                var bookmark = local.gson.fromJson(row.payload, Bookmark.class);
                if (!version.equals(bookmark.courseVersionId()) || bookmark.targetId() == null) continue;
                if (!bookmark.sharedPost() && (!"document".equals(bookmark.targetType())
                        || db.dao().document(bookmark.targetId()) == null && db.dao().draft(bookmark.targetId()) == null)) continue;
                String title = bookmark.title() == null || bookmark.title().isBlank() ? bookmark.targetId() : bookmark.title();
                items.add(new SavedMaterial("bookmark:" + row.id, title, bookmark.authorName(), null, bookmark,
                        bookmark.sharedPost() ? () -> openSharedNote(bookmark.targetId()) : () -> openId(bookmark.targetId())));
            }
            return items;
        }, items -> {
            if (!currentWorkspace(request)) return;
            workspacePane.removeView(loading);
            inWorkspace(() -> showSavedMaterials(items));
        }, error -> {
            if (!currentWorkspace(request)) return;
            workspacePane.removeView(loading);
            inWorkspace(() -> {
                error(error);
                button(R.string.retry, this::renderWorkspacePane);
            });
        });
    }

    private void showSavedMaterials(List<SavedMaterial> items) {
        if (items.isEmpty()) {
            label(R.string.empty_saved_materials);
            return;
        }
        var selected = model.selectedMaterials();
        var concepts = items.stream().filter(item -> item.node() != null).toList();
        var notes = items.stream().filter(item -> item.bookmark() != null && item.bookmark().sharedPost()).toList();
        if (selected == null) {
            if (!concepts.isEmpty() || !notes.isEmpty()) button(R.string.choose_map_materials, () -> {
                model.selectedMaterials(new ArrayList<>());
                renderWorkspacePane();
            });
            savedRows(R.string.saved_course_concepts, concepts);
            savedRows(R.string.saved_community_notes, notes);
            savedRows(R.string.saved_personal_maps, items.stream().filter(item -> !item.selectable()).toList());
            return;
        }
        Set<String> available = items.stream().filter(SavedMaterial::selectable).map(SavedMaterial::key).collect(Collectors.toSet());
        selected.retainAll(available);
        model.selectedMaterials(selected);
        label(R.string.map_material_hint);
        var create = button(R.string.create_map_from_saved, () -> {});
        create.setEnabled(!creatingMap && !selected.isEmpty());
        create.setOnClickListener(v -> {
            if (creatingMap) return;
            creatingMap = true;
            create.setEnabled(false);
            createMap(items, selected, workspaceGeneration, () -> create.setEnabled(!selected.isEmpty()));
        });
        savedChoices(R.string.saved_course_concepts, concepts, selected, create);
        savedChoices(R.string.saved_community_notes, notes, selected, create);
        button(R.string.cancel, () -> {
            model.selectedMaterials(null);
            renderWorkspacePane();
        });
    }

    private void savedRows(int title, List<SavedMaterial> items) {
        if (items.isEmpty()) return;
        section(title);
        rows(items.stream().map(item -> new Row(item.title(), item.detail(), item.open())).toList());
    }

    private void savedChoices(int title, List<SavedMaterial> items, ArrayList<String> selected, View create) {
        if (items.isEmpty()) return;
        section(title);
        for (SavedMaterial item : items) {
            CheckBox check = new CheckBox(requireContext());
            check.setText(item.title());
            check.setMinHeight(dp(48));
            check.setChecked(selected.contains(item.key()));
            check.setOnCheckedChangeListener((view, checked) -> {
                if (checked) selected.add(item.key());
                else selected.remove(item.key());
                model.selectedMaterials(new ArrayList<>(selected));
                create.setEnabled(!creatingMap && !selected.isEmpty());
            });
            content.addView(check);
        }
    }

    private void createMap(List<SavedMaterial> items, List<String> selected, int request, Runnable retry) {
        Set<String> nodes = new HashSet<>();
        List<PersonalDocument.ReferenceNote> references = new ArrayList<>();
        for (SavedMaterial item : items) {
            if (!selected.contains(item.key())) continue;
            if (item.node() != null) nodes.add(item.node().id);
            else {
                var bookmark = item.bookmark();
                references.add(new PersonalDocument.ReferenceNote(bookmark.targetId(), item.title(), bookmark.authorName(), bookmark.revision()));
            }
        }
        String title = getString(R.string.map_from_saved_title, data.course.code);
        var draft = DocumentRules.fromSaved(data, nodes, references, title, token.uid());
        app().local().draft(token, draft, ok -> {
            creatingMap = false;
            if (!currentWorkspace(request)) return;
            model.selectedMaterials(null);
            model.savedTab(false);
            openId(draft.id);
        }, e -> {
            creatingMap = false;
            if (!currentWorkspace(request)) return;
            retry.run();
            inWorkspace(() -> error(e));
        });
    }

    private void openSharedNote(String postId) {
        Bundle args = scope(data.course.id, null, null);
        args.putString("postId", postId);
        go(R.id.community, args);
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
        if (d.origin != null && "shared".equals(d.origin.kind) && d.origin.sourceId != null
                && !d.origin.sourceId.isBlank() && !d.origin.sourceId.contains("/")) {
            caption(d.origin.authorName == null ? getString(R.string.remix_source)
                    : getString(R.string.remix_source_author, d.origin.authorName, d.origin.sourceRevision));
            button(R.string.open_original_note, () -> openSharedNote(d.origin.sourceId));
        }
        TextInputEditText title=input(R.string.title,d.title,false),overall=input(R.string.overall,d.overallExplanation,true);
        watch(title,s->{d.title=s;changed();});watch(overall,s->{d.overallExplanation=s;changed();});
        status=label(model.dirty?R.string.draft_saved:R.string.saved);
        button(R.string.save,()->save(null));disclosure(R.string.graph_guide,()->caption(getString(R.string.edit_hint)));graph=new GraphView(requireContext());
        graph.setGraph(d.nodes.stream().map(n->new GraphView.Item(n.id,n.title,n.position.x,n.position.y)).collect(Collectors.toList()),d.edges.stream().map(e->new GraphRules.Link(e.fromNodeId,e.toNodeId,e.type)).collect(Collectors.toList()),true);
        graph.setEditing(true,(id,x,y)->{for(PersonalDocument.Node n:d.nodes)if(n.id.equals(id)){n.position.x=x;n.position.y=y;changed();break;}});graph.setOnSelect(id->d.nodes.stream().filter(n->n.id.equals(id)).findFirst().ifPresent(this::editNode));content.addView(graph,new LinearLayout.LayoutParams(-1,dp(280)));graph.post(graph::focus);
        button(R.string.fit_full_map,graph::focus);button(R.string.add_node,()->editNode(null));button(R.string.add_edge,this::addEdge);
        showReferenceNotes(d);
        disclosure(R.string.local_storage_details,()->caption(getString(R.string.local_only)));
        section(R.string.directory);rows(d.nodes.stream().map(n->new Row(n.title,n.explanation,()->editNode(n))).collect(Collectors.toList()));
        section(R.string.relations);for(PersonalDocument.Edge e:d.edges)card(()->{caption(typeLabel(e.type));text(nodeTitle(e.fromNodeId)+" → "+nodeTitle(e.toNodeId),16);text(e.reason,15);button(R.string.edit,()->editEdge(e));});
        button(R.string.share_map_community,()->{if(model.dirty){save(()->publish());}else publish();});
        bookmarkButton("document",d.id,d.courseVersionId,d.title);
        button(R.string.delete,()->new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.delete).setMessage(R.string.delete_document_body).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.delete,(a,b)->{
            handler.removeCallbacksAndMessages(null);app().local().run(token,db->{db.runInTransaction(()->{db.dao().deleteDocument(d.id);db.dao().deleteDraft(d.id);});return true;},ok->{model.dirty=false;if(backCallback!=null)backCallback.setEnabled(false);back();},this::error);
        }).show());if(backCallback!=null)backCallback.setEnabled(model.dirty);
    }

    private void showReferenceNotes(PersonalDocument document) {
        if (document.referenceNotes == null || document.referenceNotes.isEmpty()) return;
        section(R.string.map_reference_notes);
        caption(getString(R.string.map_reference_private));
        for (var reference : document.referenceNotes) card(() -> {
            button(reference.title(), () -> previewReference(reference));
            if (reference.authorName() != null && reference.revision() > 0) {
                caption(getString(R.string.map_reference_author, reference.authorName(), reference.revision()));
            }
            button(R.string.start_node_from_note, () -> editNode(null, reference.title()));
            button(R.string.remove_map_reference, () -> {
                document.referenceNotes.remove(reference);
                changed();
                editor();
            });
        });
    }

    private void previewReference(PersonalDocument.ReferenceNote reference) {
        var account = token;
        var dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(reference.title())
                .setMessage(R.string.loading)
                .setPositiveButton(R.string.close, null)
                .show();
        app().community().get(account, reference.postId(), post -> {
            if (!dialog.isShowing() || !alive() || !app().session().current(account)) return;
            if (post == null || !"published".equals(post.publicationStatus) || !"visible".equals(post.moderationStatus)) {
                dialog.setMessage(getString(R.string.missing_content));
                return;
            }
            dialog.setTitle(post.title);
            StringBuilder explanation = new StringBuilder(post.payload.overallExplanation);
            for (var node : post.payload.nodes) {
                if (explanation.length() > 0) explanation.append("\n\n");
                explanation.append(node.title);
                if (!node.explanation.isBlank()) explanation.append('\n').append(node.explanation);
            }
            dialog.setMessage(explanation);
        }, error -> {
            if (!dialog.isShowing() || !alive() || !app().session().current(account)) return;
            int message = !app().community().online() ? R.string.offline
                    : error instanceof com.google.firebase.firestore.FirebaseFirestoreException service
                    && service.getCode() == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
                    ? R.string.missing_content : R.string.community_list_unavailable;
            dialog.setMessage(getString(message));
        });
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
    private void editNode(PersonalDocument.Node original){ editNode(original, ""); }
    private void editNode(PersonalDocument.Node original, String initialTitle){
        PersonalDocument.Node node=original==null?new PersonalDocument.Node():app().local().gson.fromJson(app().local().gson.toJson(original),PersonalDocument.Node.class);
        if (original == null) node.title = initialTitle;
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
    @Override public void onDestroyView(){handler.removeCallbacksAndMessages(null);workspacePane=null;workspaceGeneration++;creatingMap=false;status=null;graph=null;super.onDestroyView();}
}
