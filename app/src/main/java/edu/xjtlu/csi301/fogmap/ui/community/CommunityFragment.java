package edu.xjtlu.csi301.fogmap.ui.community;

import android.os.*;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import edu.xjtlu.csi301.fogmap.ui.MainActivity;
import android.widget.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.*;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.data.local.*;
import edu.xjtlu.csi301.fogmap.data.model.*;
import edu.xjtlu.csi301.fogmap.data.remote.AccountSession;
import edu.xjtlu.csi301.fogmap.data.remote.PostCommentRepository;
import edu.xjtlu.csi301.fogmap.data.remote.PostCommentRepository.Entry;
import edu.xjtlu.csi301.fogmap.logic.publishing.Publication;
import edu.xjtlu.csi301.fogmap.logic.graph.GraphRules;
import edu.xjtlu.csi301.fogmap.ui.account.AuthenticatedFragment;
import edu.xjtlu.csi301.fogmap.ui.graph.GraphView;
import java.util.*;
import java.util.stream.Collectors;

public final class CommunityFragment extends AuthenticatedFragment {
    private SwipeRefreshLayout pull;
    private LinearLayout posts;
    private View failure;
    private boolean listing;
    private CommentDraft commentDraft;
    private PostComments comments;
    private CourseData data;private DocumentSnapshot cursor;private String category;private final Handler handler=new Handler(Looper.getMainLooper());private boolean sending,loading;private int listGeneration;private android.view.View more;
    private final Runnable clearSession=()->{
        sending=false;loading=false;cursor=null;listGeneration++;more=null;failure=null;listing=false;
        comments = null;
        if (commentDraft != null) commentDraft.bind(null);
        if(pull!=null){pull.setRefreshing(false);pull.setEnabled(false);}
        updateToolbar();
        handler.removeCallbacksAndMessages(null);
    };
    public CommunityFragment() { super(R.layout.fragment_community); }

    @Override public void onViewCreated(@NonNull View view, Bundle saved) {
        commentDraft = new ViewModelProvider(this).get(CommentDraft.class);
        pull = (SwipeRefreshLayout)view;
        pull.setEnabled(false);
        pull.setColorSchemeResources(R.color.fogmap_primary);
        pull.setOnRefreshListener(this::refreshPosts);
        super.onViewCreated(view, saved);
        commentDraft.result.observe(getViewLifecycleOwner(), result -> {
            if (result != null && comments != null && alive()) comments.onSubmission(result);
        });
    }

    @Override public void onResume() { super.onResume(); updateToolbar(); }

    private void updateToolbar() {
        if (!isResumed()) return;
        var actions = listing ? List.of(new MainActivity.ToolbarAction(R.string.refresh,
                getString(R.string.refresh), R.drawable.ic_learning_refresh, true, this::refreshPosts))
                : List.<MainActivity.ToolbarAction>of();
        ((MainActivity)requireActivity()).setPageToolbar(this, null, actions);
    }

    @Override public void onCreate(Bundle state){super.onCreate(state);app().session().onCleanup(clearSession);}
    @Override public void onDestroy(){app().session().removeCleanup(clearSession);super.onDestroy();}
    private static final String[] CATEGORIES={"path","explanation","pitfall","resource"};
    @Override protected void renderAccount(){
        comments = null;
        commentDraft.bind(token.uid());
        listing = false;
        pull.setEnabled(false);
        updateToolbar();
        data=app().courses().get(arg("courseId"));boolean mine=getArguments()!=null&&getArguments().getBoolean("mine");
        if(data==null&&!mine){featureHeader(getString(R.string.community),R.string.style_community_intro,true);section(R.string.choose_course);courseChoices(R.id.community);return;}
        if(arg("postId")!=null){app().community().get(token,arg("postId"),p->{if(alive()){clear();if(p==null)label(R.string.missing_content);else detail(p);}},this::showError);return;}
        if(arg("documentId")!=null){choosePublication();return;}
        listing = true;
        pull.setEnabled(true);
        updateToolbar();
        featureHeader(data == null ? getString(R.string.my_posts) : data.course.code + " · " + getString(R.string.community),
                0, true);
        if (arg("nodeId") != null && data.node(arg("nodeId")) != null) text(data.node(arg("nodeId")).title, 16);
        Spinner filter = new Spinner(requireContext());
        filter.setMinimumHeight(dp(48));
        filter.setContentDescription(getString(R.string.all_categories));
        filter.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item,
                new String[]{getString(R.string.all_categories), getString(R.string.category_path),
                        getString(R.string.category_explanation), getString(R.string.category_pitfall), getString(R.string.category_resource)}));
        filter.setSelection(category == null ? 0 : Arrays.asList(CATEGORIES).indexOf(category) + 1);
        content.addView(filter);
        posts = new LinearLayout(requireContext());
        posts.setOrientation(LinearLayout.VERTICAL);
        content.addView(posts);
        filter.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onNothingSelected(android.widget.AdapterView<?> parent) {}
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                String next = position == 0 ? null : CATEGORIES[position - 1];
                if (!Objects.equals(category, next)) {
                    category = next;
                    resetPosts();
                }
            }
        });
        resetPosts();
        pendingRequests();
    }

    private boolean mine() { return getArguments() != null && getArguments().getBoolean("mine"); }

    private void refreshPosts() {
        if (!listing || !alive()) {
            if (pull != null) pull.setRefreshing(false);
            return;
        }
        if (loading && cursor == null) return;
        resetPosts();
    }

    private void resetPosts() {
        cursor = null;
        loading = false;
        listGeneration++;
        more = failure = null;
        posts.removeAllViews();
        pull.setRefreshing(true);
        load();
    }
    @Override protected void bindAuthor(Row row,TextView target){if(row.authorUid()==null)return;showAuthor(target,row.authorUid(),row.metadata());}
    private void showAuthor(TextView target,String uid,String fallback){
        target.setVisibility(android.view.View.VISIBLE);target.setText(fallback);target.setTag(uid);var request=token;
        edu.xjtlu.csi301.fogmap.data.remote.PublicProfiles.load(app().community(),app().session(),request,uid,value->{if(alive()&&uid.equals(target.getTag())&&value!=null)target.setText(edu.xjtlu.csi301.fogmap.logic.ProfileRules.symbol(value.avatar())+"  "+value.name());},e->{});
    }
    private void load() {
        if (loading) return;
        loading = true;
        int generation = listGeneration;
        boolean first = cursor == null;
        if (more != null) more.setEnabled(false);
        if (failure != null) { posts.removeView(failure); failure = null; }
        app().community().list(token, data == null ? null : data.course.courseVersionId, arg("nodeId"),
                category, mine(), cursor, result -> {
            if (!alive() || generation != listGeneration) return;
            loading = false;
            pull.setRefreshing(false);
            if (more != null) { posts.removeView(more); more = null; }
            cursor = result.cursor();
            LinearLayout previous = content;
            content = posts;
            try {
                if (first && result.posts().isEmpty()) label(R.string.empty_community);
                else rows(result.posts().stream().map(post -> new Row(post.title,
                        getString(R.string.post_metadata, "", post.revision, post.publicationStatus + " / " + post.moderationStatus),
                        post.authorDisplayName, () -> {
                            Bundle args = scope(post.courseId, null, null);
                            args.putString("postId", post.id);
                            go(R.id.community, args);
                        }, post.authorUid)).collect(Collectors.toList()));
                if (result.skipped() > 0) label(R.string.invalid_post);
                if (result.hasMore()) more = button(R.string.load_more, this::load);
            } finally { content = previous; }
        }, error -> {
            if (!alive() || generation != listGeneration) return;
            loading = false;
            pull.setRefreshing(false);
            if (more != null) { posts.removeView(more); more = null; }
            LinearLayout previous = content;
            content = posts;
            try {
                card(() -> {
                    if (error instanceof FirebaseFirestoreException service
                            && service.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED) label(R.string.permission_denied);
                    else if (!app().community().online()) label(R.string.offline);
                    else label(R.string.community_list_unavailable);
                    button(R.string.retry, () -> {
                        if (cursor == null) refreshPosts();
                        else load();
                    });
                });
                failure = posts.getChildAt(posts.getChildCount() - 1);
            } finally { content = previous; }
        });
    }
    private void detail(Publication.Post p){heading(p.title);showAuthor(caption(p.authorDisplayName),p.authorUid,p.authorDisplayName);caption(getString(R.string.post_metadata,"",p.revision,p.courseVersionId));remixSource(p, true);if(!p.payload.overallExplanation.isBlank())card(()->{section(R.string.overall);text(p.payload.overallExplanation,16);});
        if(!p.payload.nodes.isEmpty()){GraphView graph=new GraphView(requireContext());graph.setGraph(p.payload.nodes.stream().map(n->new GraphView.Item(n.id,n.title,n.position.x,n.position.y)).collect(Collectors.toList()),p.payload.edges.stream().map(e->new GraphRules.Link(e.fromNodeId,e.toNodeId,e.type)).collect(Collectors.toList()),true);content.addView(graph,new LinearLayout.LayoutParams(-1,dp(270)));graph.post(graph::focus);button(R.string.fit_full_map,graph::focus);}
        rows(p.payload.nodes.stream().map(n->new Row(n.title,n.explanation+"\n"+String.join("\n",n.examples),()->new MaterialAlertDialogBuilder(requireContext()).setTitle(n.title).setMessage(n.explanation+"\n"+String.join("\n",n.links)).setPositiveButton(R.string.close,null).show())).collect(Collectors.toList()));
        bookmarkButton(new Bookmark("post", p.id, p.courseVersionId, p.title, p.authorDisplayName, p.revision));
        for(Publication.PublicNode n:p.payload.nodes)for(String url:n.links)button(url,()->{try{startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(url)));}catch(android.content.ActivityNotFoundException e){showError(e);}});
        button(R.string.copy_post,()->{try{PersonalDocument d=Publication.copy(p,token.uid());app().local().save(token,d,saved->{if(!alive())return;Bundle b=scope(saved.courseId,null,null);b.putString("documentId",saved.id);go(R.id.personal,b);},this::showError);}catch(Exception e){showError(e);}});
        button(R.string.feedback,()->{Bundle b=new Bundle();b.putString("targetKind","post");b.putString("targetId",p.id);b.putString("courseVersionId",p.courseVersionId);go(R.id.feedback,b);});
        if(p.authorUid.equals(token.uid())){
            button(R.string.withdraw,()->new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.withdraw).setMessage(R.string.delete_document_body).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.withdraw,(a,b)->{Publication.Post copy=Publication.GSON.fromJson(Publication.GSON.toJson(p),Publication.Post.class);copy.publicationStatus="withdrawn";copy.revision++;Publication.Request r=new Publication.Request();r.postId=p.id;r.expectedRevision=p.revision;r.snapshot=Publication.GSON.toJson(copy);persistAndSend(r);}).show());
            app().local().run(token,db->db.dao().record("publication",p.id),record->{if(!alive()||record==null)return;Publication.Request old=Publication.GSON.fromJson(record.payload,Publication.Request.class);if(old.documentId!=null)button(R.string.update_post,()->{Bundle b=scope(p.courseId,null,null);b.putString("documentId",old.documentId);b.putString("updatePostId",p.id);b.putInt("expectedRevision",p.revision);go(R.id.community,b);});},this::showError);
        }
        if ("published".equals(p.publicationStatus) && "visible".equals(p.moderationStatus)) {
            comments = new PostComments(p);
            comments.show();
        }
    }

    private void remixSource(Publication.Post post, boolean link) {
        var source = post.origin;
        if (source == null || !"shared".equals(source.kind) || source.sourceId == null
                || source.sourceId.isBlank() || source.sourceId.contains("/") || source.sourceId.equals(post.id)) return;
        caption(source.authorName == null ? getString(R.string.remix_source)
                : getString(R.string.remix_source_author, source.authorName, source.sourceRevision));
        if (link) button(R.string.open_original_note, () -> {
            Bundle args = scope(post.courseId, null, null);
            args.putString("postId", source.sourceId);
            go(R.id.community, args);
        });
    }

    private record CommentSubmission(String parentId, boolean confirmed) {}

    public static final class CommentDraft extends ViewModel {
        private final SavedStateHandle state;
        private final MutableLiveData<CommentSubmission> result = new MutableLiveData<>();
        private boolean sending;

        public CommentDraft(SavedStateHandle state) { this.state = state; }

        private void bind(String uid) {
            if (Objects.equals(uid, state.get("owner"))) return;
            discard();
            state.set("owner", uid);
            sending = false;
            result.setValue(null);
        }

        private void discard() {
            for (String key : new String[]{"body", "id", "open", "parentId", "parentName", "failed"}) state.remove(key);
        }
    }

    private final class PostComments {
        private final Publication.Post post;
        private final AccountSession.Token account = token;
        private final PostCommentRepository repository = new PostCommentRepository(app().community(), app().session());
        private final LinearLayout composer = column();
        private final LinearLayout list = column();
        private final Map<String, LinearLayout> replyLists = new HashMap<>();
        private String showRepliesFor;
        private int generation;

        PostComments(Publication.Post post) { this.post = post; }

        private boolean active() { return comments == this && binding != null && app().session().current(account); }

        void show() {
            section(R.string.post_comments);
            content.addView(composer);
            button(R.string.post_comment_refresh, this::refresh);
            content.addView(list);
            CommentSubmission result = commentDraft.result.getValue();
            if (result != null) onSubmission(result);
            else {
                showComposer(false);
                refresh();
            }
        }

        void onSubmission(CommentSubmission result) {
            commentDraft.result.setValue(null);
            showComposer(false);
            if (result.confirmed() && replyLists.containsKey(result.parentId())) {
                refreshReplies(result.parentId(), replyLists.get(result.parentId()));
            } else if (result.confirmed() || list.getChildCount() == 0) {
                showRepliesFor = result.confirmed() ? result.parentId() : null;
                refresh();
            }
        }

        private LinearLayout column() {
            LinearLayout layout = new LinearLayout(requireContext());
            layout.setOrientation(LinearLayout.VERTICAL);
            return layout;
        }

        private void in(LinearLayout target, Runnable render) {
            LinearLayout previous = content;
            content = target;
            try { render.run(); } finally { content = previous; }
        }

        private void refresh() {
            generation++;
            replyLists.clear();
            list.removeAllViews();
            load(list, null, null);
        }

        private void refreshReplies(String parentId, LinearLayout replies) {
            replies.removeAllViews();
            load(replies, parentId, null);
        }

        private void load(LinearLayout target, String parentId, DocumentSnapshot cursor) {
            int request = generation;
            View loading = textIn(target, R.string.loading);
            repository.list(post.id, parentId, cursor).addOnCompleteListener(task -> {
                if (!active() || generation != request || loading.getParent() != target) return;
                target.removeView(loading);
                in(target, () -> {
                    if (!task.isSuccessful()) {
                        View error = label(loadError(task.getException()));
                        var retry = button(R.string.retry, () -> load(target, parentId, cursor));
                        retry.setOnClickListener(v -> {
                            target.removeView(error);
                            target.removeView(retry);
                            load(target, parentId, cursor);
                        });
                        return;
                    }
                    var documents = task.getResult().getDocuments();
                    boolean shown = false;
                    for (DocumentSnapshot document : documents) {
                        Entry entry;
                        try { entry = Entry.from(document); }
                        catch (RuntimeException invalid) { continue; }
                        shown = true;
                        card(() -> showEntry(entry, parentId));
                    }
                    if (!shown && cursor == null) label(parentId == null ? R.string.post_comment_empty : R.string.post_replies_empty);
                    if (documents.size() == PostCommentRepository.PAGE_SIZE) {
                        var more = button(R.string.load_more, () -> {});
                        more.setOnClickListener(v -> {
                            target.removeView(more);
                            load(target, parentId, documents.get(documents.size() - 1));
                        });
                    }
                });
            });
        }

        private View textIn(LinearLayout target, int resource) {
            LinearLayout previous = content;
            content = target;
            try { return label(resource); } finally { content = previous; }
        }

        private void showEntry(Entry entry, String parentId) {
            caption(entry.authorName());
            text(entry.body(), 16);
            if (parentId == null) {
                actions(new int[]{R.string.post_comment_reply, R.string.post_replies_show},
                        () -> openComposer(entry), () -> {
                            LinearLayout replies = replyLists.get(entry.id());
                            refreshReplies(entry.id(), replies);
                        });
            }
            if (account.uid().equals(entry.authorUid())) {
                button(R.string.withdraw, () -> withdraw(entry, parentId));
            } else {
                button(R.string.post_comment_report, () -> report(entry, parentId));
            }
            if (parentId == null) {
                LinearLayout replies = column();
                content.addView(replies);
                replyLists.put(entry.id(), replies);
                if (entry.id().equals(showRepliesFor)) {
                    showRepliesFor = null;
                    refreshReplies(entry.id(), replies);
                }
            }
        }

        private void openComposer(Entry parent) {
            var state = commentDraft.state;
            String parentId = parent == null ? null : parent.id();
            if (Boolean.TRUE.equals(state.get("open")) && !Objects.equals(parentId, state.get("parentId"))) {
                composer.requestRectangleOnScreen(new android.graphics.Rect(0, 0, composer.getWidth(), composer.getHeight()), false);
                return;
            }
            state.set("open", true);
            state.set("parentId", parentId);
            state.set("parentName", parent == null ? null : parent.authorName());
            showComposer(true);
        }

        private void showComposer(boolean focus) {
            var state = commentDraft.state;
            composer.removeAllViews();
            in(composer, () -> {
                if (!Boolean.TRUE.equals(state.get("open"))) {
                    button(R.string.post_comment_add, () -> openComposer(null));
                    return;
                }
                boolean replying = state.get("parentId") != null;
                if (replying) caption(getString(R.string.post_comment_reply_to, state.<String>get("parentName")));
                label(R.string.post_comment_public);
                boolean locked = state.get("id") != null;
                var body = input(replying ? R.string.post_reply_hint : R.string.post_comment_hint, state.get("body"), true);
                body.setEnabled(!locked);
                watch(body, value -> state.set("body", value));
                if (commentDraft.sending) label(R.string.post_comment_sending);
                else if (locked) label(R.string.post_comment_send_unknown);
                else if (Boolean.TRUE.equals(state.get("failed"))) label(R.string.post_comment_send_failed);
                var send = button(locked ? R.string.retry : replying ? R.string.post_reply_send : R.string.post_comment_send, () -> {
                    String value = body.getText().toString().trim();
                    if (value.isBlank() || value.codePointCount(0, value.length()) > PostCommentRepository.BODY_LIMIT) {
                        body.setError(getString(R.string.post_comment_body_error));
                        return;
                    }
                    send(value);
                });
                send.setEnabled(!commentDraft.sending);
                if (!locked) button(R.string.cancel, () -> {
                    commentDraft.discard();
                    showComposer(false);
                });
                if (focus && !locked) body.requestFocus();
            });
        }

        private void send(String body) {
            CommentDraft draft = commentDraft;
            if (draft.sending) return;
            if (!app().community().online()) { message(R.string.offline); return; }
            String id = draft.state.get("id");
            String requestId = id == null ? UUID.randomUUID().toString() : id;
            String parentId = draft.state.get("parentId");
            var session = app().session();
            draft.state.set("id", requestId);
            draft.sending = true;
            showComposer(false);
            repository.send(account, post.id, parentId, requestId, body).addOnCompleteListener(task -> {
                if (!session.current(account) || !requestId.equals(draft.state.get("id"))) return;
                draft.sending = false;
                if (task.isSuccessful()) draft.discard();
                else if (task.getException() instanceof FirebaseFirestoreException error
                        && (error.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        || error.getCode() == FirebaseFirestoreException.Code.INVALID_ARGUMENT)) {
                    draft.state.remove("id");
                    draft.state.set("failed", true);
                }
                draft.result.setValue(new CommentSubmission(parentId, task.isSuccessful()));
            });
        }

        private void withdraw(Entry entry, String parentId) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setMessage(parentId == null ? R.string.post_comment_withdraw : R.string.post_reply_withdraw)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.withdraw, (dialog, which) -> {
                        if (!active()) return;
                        if (!app().community().online()) { message(R.string.offline); return; }
                        repository.withdraw(account, post.id, parentId, entry).addOnCompleteListener(task -> {
                            if (!active()) return;
                            if (!task.isSuccessful()) message(loadError(task.getException()));
                            else if (parentId == null) refresh();
                            else if (replyLists.containsKey(parentId)) refreshReplies(parentId, replyLists.get(parentId));
                        });
                    }).show();
        }

        private void report(Entry entry, String parentId) {
            Bundle args = new Bundle();
            args.putString("courseVersionId", post.courseVersionId);
            args.putString("targetKind", parentId == null ? "post_comment" : "post_reply");
            args.putString("targetId", post.id + "/" + (parentId == null ? "" : parentId + "/") + entry.id());
            go(R.id.feedback, args);
        }

        private int loadError(Throwable error) {
            if (error instanceof FirebaseFirestoreException service
                    && service.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED) return R.string.post_comment_unavailable;
            return app().community().online() ? R.string.post_comment_loading_error : R.string.offline;
        }
    }

    private void choosePublication(){
        app().local().run(token,db->{for(LocalRecord row:db.dao().records("publication")){Publication.Request r=Publication.GSON.fromJson(row.payload,Publication.Request.class);if(Objects.equals(arg("documentId"),r.documentId)&&!"confirmed".equals(r.status)&&!"failed".equals(r.status)&&r.expectedRevision==getArguments().getInt("expectedRevision",0))return r;}return null;},pending->{if(!alive())return;if(pending!=null)preview(pending);else selectPublication();},this::showError);
    }
    private void selectPublication(){
        app().local().run(token,db->db.dao().document(arg("documentId")),row->{if(!alive())return;clear();if(row==null){label(R.string.missing_content);return;}PersonalDocument d=app().local().gson.fromJson(row.payload,PersonalDocument.class);heading(getString(R.string.preview));label(R.string.publication_scope);
            CheckBox overall=new CheckBox(requireContext());overall.setText(R.string.include_overall);overall.setChecked(true);content.addView(overall);Set<String> selected=new HashSet<>();for(PersonalDocument.Node n:d.nodes){CheckBox check=new CheckBox(requireContext());check.setText(n.title);check.setChecked(true);selected.add(n.id);check.setOnCheckedChangeListener((v,value)->{if(value)selected.add(n.id);else selected.remove(n.id);});content.addView(check);}
            Spinner type=new Spinner(requireContext());type.setAdapter(new ArrayAdapter<>(requireContext(),android.R.layout.simple_spinner_dropdown_item,new String[]{getString(R.string.category_path),getString(R.string.category_explanation),getString(R.string.category_pitfall),getString(R.string.category_resource)}));content.addView(type);
            button(R.string.preview,()->{try{List<String> lectures=d.linkedNodeIds.stream().map(data::node).filter(Objects::nonNull).map(n->n.lectureId).distinct().collect(Collectors.toList());String id=arg("updatePostId");Publication.Request request=new Publication.Request();request.postId=id==null?UUID.randomUUID().toString():id;request.documentId=d.id;request.expectedRevision=getArguments().getInt("expectedRevision",0);request.snapshot=Publication.snapshot(d,selected,overall.isChecked(),app().session().displayName(),CATEGORIES[type.getSelectedItemPosition()],data.course.datasetKind,lectures,request.postId,request.expectedRevision);app().local().record(token,"publication",request.postId,request,()->{if(alive())preview(request);},this::showError);}catch(Exception e){showError(e);}});
        },this::showError);
    }
    private void preview(Publication.Request request){clear();Publication.Post p=Publication.GSON.fromJson(request.snapshot,Publication.Post.class);heading(p.title);label(R.string.public_notice);remixSource(p, false);if(!p.payload.overallExplanation.isBlank())card(()->{section(R.string.overall);text(p.payload.overallExplanation,16);});for(Publication.PublicNode n:p.payload.nodes)card(()->{heading(n.title);text(n.explanation,16);for(String example:n.examples){divider();caption(getString(R.string.examples));text(example,15);}for(String link:n.links)caption(link);});for(Publication.PublicEdge e:p.payload.edges)card(()->{String from=p.payload.nodes.stream().filter(n->n.id.equals(e.fromNodeId)).findFirst().orElseThrow().title,to=p.payload.nodes.stream().filter(n->n.id.equals(e.toNodeId)).findFirst().orElseThrow().title;text(from+" → "+to,16);text(e.reason,15);});if("prepared".equals(request.status)){button(R.string.publish,()->persistAndSend(request));button(R.string.cancel,()->app().local().run(token,db->{db.dao().deleteRecord("publication",request.postId);return true;},v->{if(alive())selectPublication();},this::showError));}else{label(R.string.publication_pending);button(R.string.refresh,()->recheck(request));}}
    private void persistAndSend(Publication.Request request){if(sending)return;if(!app().community().online()){message(R.string.offline);return;}sending=true;request.status="sending";
        app().local().run(token,db->{if(request.documentId==null){LocalRecord old=db.dao().record("publication",request.postId);if(old!=null)request.documentId=Publication.GSON.fromJson(old.payload,Publication.Request.class).documentId;}db.dao().putRecord(new LocalRecord("publication",request.postId,Publication.GSON.toJson(request)));return true;},v->{if(!alive())return;label(R.string.publication_pending);Runnable timeout=()->{if(sending&&alive()){request.status="unknown";saveRequest(request);label(R.string.publication_pending);button(R.string.refresh,()->recheck(request));}};handler.postDelayed(timeout,15000);
            app().community().publish(token,request,state->{sending=false;handler.removeCallbacks(timeout);confirmPublication(request);},e->{sending=false;handler.removeCallbacks(timeout);request.status=e instanceof FirebaseFirestoreException f&&(f.getCode()==FirebaseFirestoreException.Code.PERMISSION_DENIED||f.getCode()==FirebaseFirestoreException.Code.ABORTED)?"failed":"unknown";saveRequest(request);if(alive()){showError(e);button(R.string.retry,()->recheck(request));}});
        },e->{sending=false;showError(e);});
    }
    private void saveRequest(Publication.Request r){app().local().record(token,"publication",r.postId,r);}
    private void recheck(Publication.Request r){app().community().get(token,r.postId,post->{if(!alive())return;if(post!=null&&post.revision==r.expectedRevision+1){Publication.Post expected=Publication.GSON.fromJson(r.snapshot,Publication.Post.class);if(Publication.sameAuthorSnapshot(post,expected)){sending=false;confirmPublication(r);return;}}persistAndSend(r);},this::showError);}
    private void confirmPublication(Publication.Request request) {
        request.status = "confirmed";
        saveRequest(request);
        if (!alive()) return;
        label(R.string.publication_confirmed);
        var post = Publication.GSON.fromJson(request.snapshot, Publication.Post.class);
        if ("published".equals(post.publicationStatus) && "visible".equals(post.moderationStatus)) {
            button(R.string.open_shared_map, () -> {
                Bundle args = scope(post.courseId, null, null);
                args.putString("postId", post.id);
                go(R.id.community, args);
            });
        }
    }
    private void pendingRequests(){app().local().run(token,db->db.dao().records("publication"),records->{if(!alive())return;for(LocalRecord record:records){Publication.Request r=Publication.GSON.fromJson(record.payload,Publication.Request.class);if(!"confirmed".equals(r.status))button(getString(R.string.publication_pending)+"\n"+r.postId,()->recheck(r));}},this::showError);}
    private void showError(Throwable e){if(!alive())return;if(e instanceof FirebaseFirestoreException f&&f.getCode()==FirebaseFirestoreException.Code.PERMISSION_DENIED)label(R.string.permission_denied);else if(e instanceof FirebaseFirestoreException f&&f.getCode()==FirebaseFirestoreException.Code.ABORTED)label(R.string.revision_conflict);else if(!app().community().online())label(R.string.offline);else error(e);}
    @Override public void onDestroyView(){handler.removeCallbacksAndMessages(null);loading=false;cursor=null;more=null;failure=null;listing=false;posts=null;pull=null;comments=null;listGeneration++;super.onDestroyView();}
}
