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
import edu.xjtlu.csi301.fogmap.ui.MainActivity;
import edu.xjtlu.csi301.fogmap.ui.graph.GraphView;
import edu.xjtlu.csi301.fogmap.ui.graph.GraphExploration;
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
        getChildFragmentManager().setFragmentResultListener(ConceptNoteDialog.SAVED, getViewLifecycleOwner(),
                (key, result) -> { if (workspacePane != null && model.savedTab()) renderWorkspacePane(); });
        getChildFragmentManager().setFragmentResultListener(ConceptNoteDialog.SHARE, getViewLifecycleOwner(),
                (key, result) -> {
                    if (!alive() || data == null) return;
                    var node = data.node(result.getString("concept"));
                    String note = result.getString("note");
                    if (node != null && note != null && !note.isBlank()) shareAnnotation(node, note);
                });
        if(model.document!=null)backCallback.setEnabled(model.dirty);
    }
    @Override protected void renderAccount(){
        model.bindWorkspace(token.uid());
        if(!Objects.equals(model.uid,token.uid())){model.document=null;model.loaded=false;model.dirty=false;model.uid=token.uid();}
        if(arg("courseId")==null){button(R.string.review_short,()->go(R.id.review,null)).setIconResource(R.drawable.ic_duo_arrow_counter_clockwise);section(R.string.choose_course);courseChoices(R.id.personal);return;}
        data=app().courses().get(arg("courseId"));if(data==null){label(R.string.loading);return;}
        if(arg("documentId")!=null){if(model.loaded){editor();return;}loadDocument();return;}
        renderWorkspace();
    }

    private void renderWorkspace() {
        clear();
        featureHeader(data.course.code + " · " + getString(R.string.personal), 0, false);
        TabLayout tabs = new TabLayout(requireContext());
        tabs.setTabMode(TabLayout.MODE_FIXED);
        tabs.addTab(tabs.newTab().setText(R.string.saved_materials), model.savedTab());
        tabs.addTab(tabs.newTab().setText(R.string.my_maps), !model.savedTab());
        content.addView(tabs);
        workspacePane = new LinearLayout(requireContext());
        workspacePane.setOrientation(LinearLayout.VERTICAL);
        content.addView(workspacePane);
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                model.savedTab(tab.getPosition() == 0);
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
        var create = createButton(getString(R.string.new_map), true, () -> {
            PersonalDocument draft = new PersonalDocument();
            draft.ownerUid = token.uid();
            draft.courseId = data.course.id;
            draft.courseVersionId = data.course.courseVersionId;
            if (arg("nodeId") != null) draft.linkedNodeIds.add(arg("nodeId"));
            openNew(draft);
        });
        create.setIconResource(R.drawable.ic_learning_add);
        create.setIconGravity(com.google.android.material.button.MaterialButton.ICON_GRAVITY_TEXT_START);
        content.addView(create, new LinearLayout.LayoutParams(-2, -2));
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
                    .map(d -> new Row(d.title.isBlank() ? getString(R.string.untitled_map) : d.title,
                            d.overallExplanation, () -> openId(d.id))).toList();
            inWorkspace(() -> { if (maps.isEmpty()) label(R.string.empty_maps_workspace); else rows(maps); });
        }, e -> { if (currentWorkspace(request)) inWorkspace(() -> error(e)); });
    }

    private record SavedMaterial(String key, String title, String detail, CourseData.Node node,
                                 Bookmark bookmark, String annotation, Runnable open) {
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
                boolean hasNote = state.annotation != null && !state.annotation.isBlank();
                if ((!state.bookmarked && !hasNote) || !version.equals(state.courseVersionId)) continue;
                var node = course.node(state.targetId);
                if (node == null) continue;
                var lecture = course.lecture(node.lectureId);
                items.add(new SavedMaterial("concept:" + node.id, node.title, lecture == null ? "" : lecture.title,
                        node, null, state.annotation, () -> go(R.id.study, scope(course.course.id, node.lectureId, node.id))));
            }
            for (LocalRecord row : db.dao().records("bookmark")) {
                var bookmark = local.gson.fromJson(row.payload, Bookmark.class);
                if (!version.equals(bookmark.courseVersionId()) || bookmark.targetId() == null) continue;
                if (!bookmark.sharedPost() && (!"document".equals(bookmark.targetType())
                        || db.dao().document(bookmark.targetId()) == null && db.dao().draft(bookmark.targetId()) == null)) continue;
                String title = bookmark.title() == null || bookmark.title().isBlank() ? bookmark.targetId() : bookmark.title();
                items.add(new SavedMaterial("bookmark:" + row.id, title, bookmark.authorName(), null, bookmark, null,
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
            button(R.string.open_courses_to_save, () -> go(R.id.study, scope(data.course.id, null, null)));
            return;
        }
        var selected = model.selectedMaterials();
        var concepts = items.stream().filter(item -> item.node() != null).toList();
        var notes = items.stream().filter(item -> item.bookmark() != null && item.bookmark().sharedPost()).toList();
        if (selected == null) {
            if (!concepts.isEmpty() || !notes.isEmpty()) content.addView(textAction(R.string.choose_map_materials, () -> {
                model.selectedMaterials(new ArrayList<>());
                renderWorkspacePane();
            }), new LinearLayout.LayoutParams(-2, -2));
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
        if (title != R.string.saved_course_concepts) {
            rows(items.stream().map(item -> new Row(item.title(), item.detail(), item.open())).toList());
            return;
        }
        for (SavedMaterial item : items) card(() -> {
            boolean hasNote = item.annotation() != null && !item.annotation().isBlank();
            var row = actionRow(item.title(), 16);
            TextView titleView = (TextView) row.getChildAt(0);
            titleView.setMinHeight(dp(48));
            titleView.setGravity(android.view.Gravity.CENTER_VERTICAL);
            titleView.setOnClickListener(view -> item.open().run());
            androidx.core.view.ViewCompat.setAccessibilityHeading(titleView, false);
            row.addView(toolIcon(R.drawable.ic_learning_edit, hasNote ? R.string.edit_annotation : R.string.add_annotation,
                    () -> ConceptNoteDialog.show(getChildFragmentManager(), token.uid(), data, item.node(), true)));
            if (item.detail() != null && !item.detail().isBlank()) caption(item.detail());
            if (hasNote) text(item.annotation(), 15).setMaxLines(4);
        });
    }

    private void shareAnnotation(CourseData.Node node, String note) {
        new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.annotation_share)
                .setMessage(R.string.annotation_share_notice).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.preview, (dialog, which) -> {
                    if (creatingMap) return;
                    creatingMap = true;
                    var copy = DocumentRules.fromSaved(data, Set.of(node.id), List.of(), node.title, token.uid());
                    copy.overallExplanation = note;
                    app().local().save(token, copy, saved -> {
                        creatingMap = false;
                        if (alive()) publish(saved.id);
                    }, error -> {
                        creatingMap = false;
                        if (alive()) error(error);
                    });
                }).show();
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
    private void openNew(PersonalDocument draft) {
        if (creatingMap) return;
        creatingMap = true;
        var page = binding;
        app().local().draft(token, draft, saved -> {
            if (!alive() || binding != page) return;
            creatingMap = false;
            if (isResumed()) openId(draft.id);
        }, error -> {
            if (!alive() || binding != page) return;
            creatingMap = false;
            error(error);
        });
    }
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
    private void editor() {
        clear();
        PersonalDocument document = model.document;
        if (document == null) return;
        TextView mapTitle = heading(document.title);
        mapTitle.setTextIsSelectable(false);
        caption(getString(R.string.local_short));
        if (document.origin != null && "shared".equals(document.origin.kind) && document.origin.sourceId != null
                && !document.origin.sourceId.isBlank() && !document.origin.sourceId.contains("/")) {
            caption(document.origin.authorName == null ? getString(R.string.remix_source)
                    : getString(R.string.remix_source_author, document.origin.authorName, document.origin.sourceRevision));
            button(R.string.open_original_note, () -> openSharedNote(document.origin.sourceId));
        }

        graph = graphFor(document);
        LinearLayout header = actionRow(R.string.concept_graph_heading);
        if (!document.nodes.isEmpty()) {
            addGraphList(header, graph, R.string.graph_items, this::openMapNode);
        }
        if (model.editingGraph()) {
            menuIcon(header, R.drawable.ic_learning_add, R.string.graph_add_items, menu -> {
                menuAction(menu, R.string.add_node, () -> editNode(null));
                if (document.nodes.size() > 1) menuAction(menu, R.string.add_edge, this::addEdge);
            });
            header.addView(toolIcon(R.drawable.ic_learning_check, R.string.done_editing_map,
                    this::toggleGraphEditing));
        } else {
            header.addView(toolIcon(R.drawable.ic_learning_edit, R.string.edit_map, this::toggleGraphEditing));
        }
        menuIcon(header, R.string.map_actions, menu -> {
            if (!document.nodes.isEmpty()) menuAction(menu, R.string.fit_full_map, graph::animateFocus);
            menuAction(menu, R.string.graph_legend, () -> GraphExploration.showLegend(requireContext()));
        });
        renderMapCanvas(document);
        disclosure(R.string.map_details, !document.overallExplanation.isBlank(), () -> {
            TextInputEditText title = input(R.string.title, document.title, false);
            TextInputEditText overall = input(R.string.overall, document.overallExplanation, true);
            watch(title, value -> { document.title = value; mapTitle.setText(value); changed(); });
            watch(overall, value -> { document.overallExplanation = value; changed(); });
        });
        status = label(model.dirty ? R.string.draft_saved : R.string.saved);
        content.addView(createButton(getString(R.string.save), true, () -> save(null)),
                new LinearLayout.LayoutParams(-2, -2));

        if (!document.nodes.isEmpty()) {
            disclosure(R.string.directory, () -> rows(document.nodes.stream().map(node -> new Row(node.title,
                    node.explanation, () -> { if (model.editingGraph()) editNode(node); else previewNode(node); })).toList()));
        }
        if (!document.edges.isEmpty()) {
            disclosure(R.string.relations, () -> rows(document.edges.stream().map(edge -> new Row(
                    nodeTitle(edge.fromNodeId) + " → " + nodeTitle(edge.toNodeId),
                    edge.reason, typeLabel(edge.type), () -> {
                        if (model.editingGraph()) editEdge(edge);
                        else new MaterialAlertDialogBuilder(requireContext()).setTitle(typeLabel(edge.type))
                                .setMessage(edge.reason).setPositiveButton(R.string.close, null).show();
                    })).toList()));
        }
        showReferenceNotes(document);
        updateEditorToolbar();
        if (backCallback != null) backCallback.setEnabled(model.dirty);
    }

    private void openMapNode(String id) {
        model.document.nodes.stream().filter(node -> node.id.equals(id)).findFirst()
                .ifPresent(node -> { if (model.editingGraph()) editNode(node); else previewNode(node); });
    }

    private GraphView graphFor(PersonalDocument document) {
        GraphView canvas = new GraphView(requireContext());
        canvas.setGraph(document.nodes.stream().map(node -> new GraphView.Item(node.id, node.title,
                node.position.x, node.position.y)).toList(), document.edges.stream()
                .map(edge -> new GraphRules.Link(edge.fromNodeId, edge.toNodeId, edge.type)).toList(), true);
        canvas.setEditing(model.editingGraph(), (id, x, y) -> {
            for (PersonalDocument.Node node : document.nodes) if (node.id.equals(id)) {
                node.position.x = x;
                node.position.y = y;
                changed();
                break;
            }
        });
        canvas.setOnLinkSelect(link -> document.edges.stream()
                .filter(edge -> edge.fromNodeId.equals(link.from()) && edge.toNodeId.equals(link.to())
                        && edge.type.equals(link.type()))
                .findFirst().ifPresent(edge -> {
                    if (model.editingGraph()) editEdge(edge);
                    else GraphExploration.showRelationship(requireContext(), link,
                            nodeTitle(link.from()), nodeTitle(link.to()), edge.reason);
                }));
        return canvas;
    }

    private void renderMapCanvas(PersonalDocument document) {
        GraphView canvas = graph;
        FrameLayout panel = new FrameLayout(requireContext());
        panel.addView(canvas, new FrameLayout.LayoutParams(-1, -1));
        content.addView(panel, new LinearLayout.LayoutParams(-1, dp(250)));
        if (document.nodes.isEmpty()) {
            canvas.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            TextView hint = new TextView(requireContext());
            hint.setText(model.editingGraph() ? R.string.map_canvas_empty : R.string.map_canvas_view_empty);
            hint.setTextColor(requireContext().getColor(R.color.course_info_title));
            hint.setTextSize(15);
            hint.setGravity(android.view.Gravity.CENTER);
            hint.setPadding(dp(24), dp(12), dp(24), dp(12));
            panel.addView(hint, new FrameLayout.LayoutParams(-1, -1));
        } else {
            graphSelection(canvas, this::openMapNode);
            Bundle viewport = model.viewport();
            canvas.post(() -> {
                if (viewport == null) canvas.focus();
                else canvas.viewport(viewport);
            });
        }
    }

    private void shareMap() {
        if (model.dirty) save(() -> publish(model.document.id));
        else publish(model.document.id);
    }

    private void previewNode(PersonalDocument.Node node) {
        String details = String.join("\n\n", node.explanation, String.join("\n", node.examples),
                String.join("\n", node.links)).trim();
        new MaterialAlertDialogBuilder(requireContext()).setTitle(node.title).setMessage(details)
                .setPositiveButton(R.string.close, null).show();
    }

    private void toggleGraphEditing() {
        model.editingGraph(!model.editingGraph());
        refreshEditor();
    }

    @Override public void onResume() {
        super.onResume();
        if (workspacePane != null && model.savedTab()) renderWorkspacePane();
        updateEditorToolbar();
    }

    private void updateEditorToolbar() {
        if (!isResumed() || !alive() || arg("documentId") == null || model.document == null) return;
        ((MainActivity)requireActivity()).setPageToolbar(this, null, List.of(
                new MainActivity.ToolbarAction(R.string.share_map_community, getString(R.string.share_map_community), 0,
                        false, this::shareMap),
                new MainActivity.ToolbarAction(R.string.graph_legend, getString(R.string.graph_legend), 0,
                        false, () -> new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.graph_legend)
                                .setMessage(R.string.edit_hint).setPositiveButton(R.string.close, null).show()),
                new MainActivity.ToolbarAction(R.string.local_storage_details, getString(R.string.local_storage_details), 0,
                        false, () -> new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.local_storage_details)
                                .setMessage(R.string.local_only).setPositiveButton(R.string.close, null).show()),
                new MainActivity.ToolbarAction(R.string.bookmark, getString(R.string.bookmark), 0,
                        false, this::showMapBookmark),
                new MainActivity.ToolbarAction(R.string.delete, getString(R.string.delete), 0, false, this::deleteMap)));
    }

    private void showMapBookmark() {
        PersonalDocument document = model.document;
        LinearLayout previous = content;
        var panel = new LinearLayout(requireContext());
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), 0, dp(16), 0);
        content = panel;
        try { bookmarkButton("document", document.id, document.courseVersionId, document.title); }
        finally { content = previous; }
        new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.saved_materials).setView(panel)
                .setPositiveButton(R.string.close, null).show();
    }

    private void deleteMap() {
        PersonalDocument document = model.document;
        new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.delete).setMessage(R.string.delete_document_body)
                .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.delete, (dialog, which) -> {
                    handler.removeCallbacksAndMessages(null);
                    app().local().run(token, db -> {
                        db.runInTransaction(() -> { db.dao().deleteDocument(document.id); db.dao().deleteDraft(document.id); });
                        return true;
                    }, saved -> {
                        if (!alive()) return;
                        model.dirty = false;
                        if (backCallback != null) backCallback.setEnabled(false);
                        back();
                    }, this::error);
                }).show();
    }

    private void showReferenceNotes(PersonalDocument document) {
        if (document.referenceNotes == null || document.referenceNotes.isEmpty()) return;
        disclosure(R.string.map_reference_notes, () -> {
            caption(getString(R.string.map_reference_private));
            for (var reference : document.referenceNotes) card(() -> {
                LinearLayout row = actionRow(reference.title(), 16);
                View title = row.getChildAt(0);
                title.setMinimumHeight(dp(48));
                title.setOnClickListener(view -> previewReference(reference));
                androidx.core.view.ViewCompat.setAccessibilityHeading(title, false);
                if (model.editingGraph()) menuIcon(row, R.string.reference_note_tools, menu -> {
                    menuAction(menu, R.string.start_node_from_note, () -> editNode(null, reference.title()));
                    menuAction(menu, R.string.remove_map_reference, () -> {
                        document.referenceNotes.remove(reference);
                        changed();
                        refreshEditor();
                    });
                });
                if (reference.authorName() != null && reference.revision() > 0) {
                    caption(getString(R.string.map_reference_author, reference.authorName(), reference.revision()));
                }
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
    private void publish(String documentId){Bundle b=scope(data.course.id,null,null);b.putString("documentId",documentId);b.putBoolean("publish",true);go(R.id.community,b);}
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
    private void editNode(PersonalDocument.Node original, String initialTitle) {
        PersonalDocument.Node node = original == null ? new PersonalDocument.Node()
                : app().local().gson.fromJson(app().local().gson.toJson(original), PersonalDocument.Node.class);
        if (original == null) node.title = initialTitle;
        LinearLayout form = dialogForm();
        LinearLayout parent = content;
        content = form;
        TextInputEditText title;
        TextInputEditText explanation;
        TextInputEditText[] references = new TextInputEditText[2];
        try {
            title = input(R.string.node_title, node.title, false);
            explanation = input(R.string.node_explanation, node.explanation, true);
            disclosure(R.string.node_more_details, !node.examples.isEmpty() || !node.links.isEmpty(), () -> {
                references[0] = input(R.string.node_examples, String.join("\n", node.examples), true);
                references[1] = input(R.string.node_links, String.join("\n", node.links), true);
            });
        } finally {
            content = parent;
        }

        ScrollView scroll = new ScrollView(requireContext());
        scroll.addView(form);
        var builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(original == null ? R.string.add_node : R.string.edit)
                .setView(scroll).setPositiveButton(R.string.save, null).setNegativeButton(R.string.cancel, null);
        if (original != null) builder.setNeutralButton(R.string.delete, (window, which) -> deleteNode(original));
        var dialog = builder.create();
        dialog.setOnShowListener(view -> dialog.getButton(-1).setOnClickListener(clicked -> {
            node.title = title.getText().toString().trim();
            node.explanation = explanation.getText().toString();
            node.examples = lines(references[0]);
            node.links = lines(references[1]);
            if (node.title.isBlank()) {
                title.setError(getString(R.string.required_title));
                return;
            }
            if (node.links.stream().anyMatch(link -> !link.matches("https?://[^\\s]+"))) {
                references[1].setError(getString(R.string.node_links));
                return;
            }
            List<PersonalDocument.Node> nodes = model.document.nodes;
            if (original == null) {
                node.position = new PersonalDocument.Position((nodes.size() % 2) * 200, (nodes.size() / 2) * 125);
                nodes.add(node);
            } else {
                nodes.set(nodes.indexOf(original), node);
            }
            changed();
            dialog.dismiss();
            refreshEditor();
        }));
        dialog.show();
    }
    private void deleteNode(PersonalDocument.Node node){int count=(int)model.document.edges.stream().filter(e->e.fromNodeId.equals(node.id)||e.toNodeId.equals(node.id)).count();new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.delete).setMessage(getString(R.string.delete_node_body,count)).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.delete,(a,b)->{model.document.edges.removeIf(e->e.fromNodeId.equals(node.id)||e.toNodeId.equals(node.id));model.document.nodes.remove(node);changed();editor();}).show();}
    private void addEdge() {
        if (model.document.nodes.size() < 2) { message(R.string.no_map_connections); return; }
        editEdge(null);
    }

    private void editEdge(PersonalDocument.Edge original) {
        boolean existing = original != null;
        var edge = existing ? app().local().gson.fromJson(app().local().gson.toJson(original), PersonalDocument.Edge.class)
                : new PersonalDocument.Edge();
        List<PersonalDocument.Node> nodes = model.document.nodes;
        String[] names = nodes.stream().map(node -> node.title).toArray(String[]::new);
        String[] types = {"prerequisite", "related", "learning_order"};
        LinearLayout parent = content;
        LinearLayout form = new LinearLayout(requireContext());
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(6), dp(20), dp(8));
        content = form;
        Spinner from, to, type;
        EditText reason;
        try {
            from = edgeChoice(R.string.select_start, names, nodeIndex(edge.fromNodeId, 0));
            to = edgeChoice(R.string.select_end, names, nodeIndex(edge.toNodeId, 1));
            type = edgeChoice(R.string.connection_type, Arrays.stream(types).map(this::typeLabel).toArray(String[]::new),
                    existing ? Math.max(0, Arrays.asList(types).indexOf(edge.type)) : 1);
            button(R.string.reverse_edge, () -> {
                int start = from.getSelectedItemPosition();
                from.setSelection(to.getSelectedItemPosition());
                to.setSelection(start);
            });
            reason = input(R.string.connection_reason, edge.reason, true);
        } finally { content = parent; }
        ScrollView scroll = new ScrollView(requireContext());
        scroll.addView(form);
        var builder = new MaterialAlertDialogBuilder(requireContext()).setTitle(existing ? R.string.edit : R.string.add_edge)
                .setView(scroll).setPositiveButton(R.string.save, null).setNegativeButton(R.string.cancel, null);
        if (existing) builder.setNeutralButton(R.string.delete, (dialog, which) -> {
            model.document.edges.remove(original);
            changed();
            refreshEditor();
        });
        var dialog = builder.create();
        dialog.setOnShowListener(view -> dialog.getButton(-1).setOnClickListener(clicked -> {
            edge.fromNodeId = nodes.get(from.getSelectedItemPosition()).id;
            edge.toNodeId = nodes.get(to.getSelectedItemPosition()).id;
            edge.type = types[type.getSelectedItemPosition()];
            edge.reason = reason.getText().toString();
            PersonalDocument copy = DocumentRules.clone(model.document);
            copy.edges.removeIf(item -> item.id.equals(edge.id));
            copy.edges.add(edge);
            try {
                DocumentRules.validate(copy);
                model.document = copy;
                changed();
                dialog.dismiss();
                refreshEditor();
            } catch (IllegalArgumentException error) {
                reason.setError(getString(R.string.invalid_graph));
            }
        }));
        dialog.show();
    }

    private Spinner edgeChoice(int label, String[] options, int selection) {
        caption(getString(label)).setTextIsSelectable(false);
        Spinner spinner = new Spinner(requireContext());
        spinner.setMinimumHeight(dp(48));
        spinner.setContentDescription(getString(label));
        spinner.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, options));
        spinner.setSelection(selection);
        content.addView(spinner, new LinearLayout.LayoutParams(-1, -2));
        return spinner;
    }

    private int nodeIndex(String id, int fallback) {
        for (int i = 0; i < model.document.nodes.size(); i++) {
            if (model.document.nodes.get(i).id.equals(id)) return i;
        }
        return fallback;
    }

    private void refreshEditor() {
        int scroll = binding.scroll.getScrollY();
        if (graph != null && graph.hasItems() && graph.getWidth() > 0) {
            model.viewport(graph.viewport());
        }
        editor();
        binding.scroll.post(() -> { if (binding != null) binding.scroll.scrollTo(0, scroll); });
    }

    @Override public void onStop(){persistDraft();super.onStop();}
    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        if (graph != null && graph.hasItems() && graph.getWidth() > 0) {
            model.viewport(graph.viewport());
        }
        persistDraft();
        super.onSaveInstanceState(out);
    }
    @Override public void onDestroyView(){handler.removeCallbacksAndMessages(null);workspacePane=null;workspaceGeneration++;creatingMap=false;status=null;graph=null;super.onDestroyView();}
}
