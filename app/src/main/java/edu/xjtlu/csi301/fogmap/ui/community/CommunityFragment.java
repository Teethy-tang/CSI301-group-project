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
import edu.xjtlu.csi301.fogmap.ui.graph.GraphExploration;
import java.util.*;
import java.util.stream.Collectors;

public final class CommunityFragment extends AuthenticatedFragment {
    private SwipeRefreshLayout pull;
    private LinearLayout posts;
    private View failure;
    private boolean listing;
    private boolean copyingPost;
    private CommentDraft commentDraft;
    private PostComments comments;
    private CourseData data;private DocumentSnapshot cursor;private String category;private final Handler handler=new Handler(Looper.getMainLooper());private boolean sending,loading;private int listGeneration;private android.view.View more;
    private final Runnable clearSession=()->{
        sending=false;loading=false;copyingPost=false;cursor=null;listGeneration++;more=null;failure=null;listing=false;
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
        var actions = new ArrayList<MainActivity.ToolbarAction>();
        if (listing) {
            actions.add(new MainActivity.ToolbarAction(R.string.refresh, getString(R.string.refresh),
                    R.drawable.ic_learning_refresh, true, this::refreshPosts));
            if (!mine()) {
                actions.add(new MainActivity.ToolbarAction(R.string.my_public_notes,
                        getString(R.string.my_public_notes), 0, false, () -> {
                            Bundle args = scope(data.course.id, null, null);
                            args.putBoolean("mine", true);
                            go(R.id.community, args);
                        }));
                actions.add(new MainActivity.ToolbarAction(R.string.community_share_from_notes,
                        getString(R.string.community_share_from_notes), 0, false,
                        () -> go(R.id.personal, scope(data.course.id, null, null))));
            }
        }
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
        if(data==null&&!mine){section(R.string.choose_course);courseChoices(R.id.community);return;}
        if (arg("postId") != null) {
            label(R.string.loading);
            app().community().get(token, arg("postId"), post -> {
                if (!alive()) return;
                clear();
                if (post == null) label(R.string.missing_content);
                else detail(post);
            }, error -> { if (alive()) { clear(); showError(error); button(R.string.retry, this::retryDetail); } });
            return;
        }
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
        if (mine()) pendingRequests();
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
                        mine() ? getString(R.string.post_metadata, "", post.revision, post.publicationStatus + " / " + post.moderationStatus)
                                : getString(R.string.public_category_revision, getString(categoryLabel(post.category)), post.revision),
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
    private void retryDetail() {
        clear();
        renderAccount();
    }

    private int categoryLabel(String category) {
        return switch (category) {
            case "path" -> R.string.category_path;
            case "explanation" -> R.string.category_explanation;
            case "pitfall" -> R.string.category_pitfall;
            default -> R.string.category_resource;
        };
    }

    private void detail(Publication.Post post) {
        LinearLayout title = actionRow(post.title, 22);
        title.setGravity(android.view.Gravity.TOP);
        title.addView(bookmarkIcon(new Bookmark("post", post.id, post.courseVersionId,
                post.title, post.authorDisplayName, post.revision)));
        menuIcon(title, R.string.shared_note_actions, menu -> {
            menuAction(menu, R.string.copy_post, () -> copyToMyNotes(post));
            if (comments != null) menuAction(menu, R.string.post_comment_refresh, comments::refresh);
            menuAction(menu, R.string.feedback, () -> reportPost(post));
            if (post.authorUid.equals(token.uid())) {
                if ("published".equals(post.publicationStatus)) menuAction(menu, R.string.withdraw, () -> confirmWithdraw(post));
                menuAction(menu, R.string.update_post, () -> updateOwnPost(post));
            }
        });
        showAuthor(caption(getString(R.string.published_by, post.authorDisplayName)), post.authorUid,
                getString(R.string.published_by, post.authorDisplayName));
        caption(getString(R.string.public_category_revision, getString(categoryLabel(post.category)), post.revision));
        remixSource(post, true);
        renderPostContent(post, true);

        if ("published".equals(post.publicationStatus) && "visible".equals(post.moderationStatus)) {
            comments = new PostComments(post);
            comments.show();
        }
    }

    private void renderPostContent(Publication.Post post, boolean interactive) {
        if (!post.payload.overallExplanation.isBlank()) card(() -> {
            section(R.string.overall);
            text(post.payload.overallExplanation, 16);
        });
        if (post.payload.nodes.isEmpty()) return;
        GraphView map = new GraphView(requireContext());
        map.setGraph(post.payload.nodes.stream().map(node -> new GraphView.Item(node.id, node.title,
                node.position.x, node.position.y)).toList(), post.payload.edges.stream()
                .map(edge -> new GraphRules.Link(edge.fromNodeId, edge.toNodeId, edge.type)).toList(), true);
        LinearLayout header = actionRow(R.string.concept_graph_heading);
        java.util.function.Consumer<String> open = id -> post.payload.nodes.stream()
                .filter(node -> node.id.equals(id)).findFirst()
                .ifPresent(node -> showPublicNode(node, interactive));
        addGraphList(header, map, R.string.graph_items, open);
        menuIcon(header, R.string.map_actions, menu -> {
            menuAction(menu, R.string.fit_full_map, map::animateFocus);
            menuAction(menu, R.string.graph_legend, () -> GraphExploration.showLegend(requireContext()));
        });
        content.addView(map, new LinearLayout.LayoutParams(-1, dp(230)));
        graphSelection(map, open);
        map.post(map::focus);
        disclosure(R.string.directory, () -> rows(post.payload.nodes.stream()
                .map(node -> new Row(node.title, node.explanation, () -> showPublicNode(node, interactive))).toList()));
        if (!post.payload.edges.isEmpty()) {
            Map<String, String> names = new HashMap<>();
            for (var node : post.payload.nodes) names.put(node.id, node.title);
            map.setOnLinkSelect(link -> post.payload.edges.stream()
                    .filter(edge -> edge.fromNodeId.equals(link.from()) && edge.toNodeId.equals(link.to())
                            && edge.type.equals(link.type()))
                    .findFirst().ifPresent(edge -> GraphExploration.showRelationship(requireContext(),
                            link, names.get(link.from()), names.get(link.to()), edge.reason)));
            disclosure(R.string.relations, () -> rows(post.payload.edges.stream()
                    .map(edge -> {
                        String title = names.get(edge.fromNodeId) + ("related".equals(edge.type) ? " ↔ " : " → ") + names.get(edge.toNodeId);
                        return new Row(title, edge.reason, () -> new MaterialAlertDialogBuilder(requireContext())
                                .setTitle(title).setMessage(edge.reason).setPositiveButton(R.string.close, null).show());
                    }).toList()));
        }
    }

    private void showPublicNode(Publication.PublicNode node, boolean openLinks) {
        String body = String.join("\n\n", node.explanation, String.join("\n", node.examples),
                openLinks ? "" : String.join("\n", node.links)).trim();
        var dialog = new MaterialAlertDialogBuilder(requireContext()).setTitle(node.title)
                .setMessage(body).setPositiveButton(R.string.close, null);
        if (openLinks && !node.links.isEmpty()) dialog.setNeutralButton(R.string.sources, (window, index) ->
                new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.sources)
                        .setItems(node.links.toArray(String[]::new), (source, position) -> {
                            try {
                                startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(node.links.get(position))));
                            } catch (android.content.ActivityNotFoundException error) { showError(error); }
                        }).setNegativeButton(R.string.close, null).show());
        dialog.show();
    }

    private void copyToMyNotes(Publication.Post post) {
        if (copyingPost) return;
        try {
            PersonalDocument copy = Publication.copy(post, token.uid());
            copyingPost = true;
            app().local().save(token, copy, saved -> {
                copyingPost = false;
                if (!alive()) return;
                Bundle args = scope(saved.courseId, null, null);
                args.putString("documentId", saved.id);
                go(R.id.personal, args);
            }, error -> { copyingPost = false; showError(error); });
        } catch (Exception error) { showError(error); }
    }

    private void reportPost(Publication.Post post) {
        Bundle args = new Bundle();
        args.putString("targetKind", "post");
        args.putString("targetId", post.id);
        args.putString("courseVersionId", post.courseVersionId);
        go(R.id.feedback, args);
    }

    private void updateOwnPost(Publication.Post post) {
        app().local().run(token, db -> db.dao().record("publication", post.id), record -> {
            if (!alive()) return;
            Publication.Request saved = record == null ? null : Publication.GSON.fromJson(record.payload, Publication.Request.class);
            if (saved == null || saved.documentId == null) { message(R.string.missing_content); return; }
            Bundle args = scope(post.courseId, null, null);
            args.putString("documentId", saved.documentId);
            args.putString("updatePostId", post.id);
            args.putInt("expectedRevision", post.revision);
            go(R.id.community, args);
        }, this::showError);
    }

    private void confirmWithdraw(Publication.Post post) {
        new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.withdraw).setMessage(R.string.withdraw_shared_notice)
                .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.withdraw, (dialog, action) -> {
                    Publication.Post copy = Publication.GSON.fromJson(Publication.GSON.toJson(post), Publication.Post.class);
                    copy.publicationStatus = "withdrawn";
                    copy.revision++;
                    Publication.Request request = new Publication.Request();
                    request.postId = post.id;
                    request.expectedRevision = post.revision;
                    request.snapshot = Publication.GSON.toJson(copy);
                    persistAndSend(request);
                }).show();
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
        private record Replies(LinearLayout list, com.google.android.material.button.MaterialButton toggle) {}
        private final Map<String, Replies> replyLists = new HashMap<>();
        private String showRepliesFor;
        private int generation;
        private ImageButton writeComment;

        PostComments(Publication.Post post) { this.post = post; }

        private boolean active() { return comments == this && binding != null && app().session().current(account); }

        void show() {
            LinearLayout header = actionRow(R.string.post_comments);
            writeComment = toolIcon(R.drawable.ic_learning_edit, R.string.post_comment_add, () -> openComposer(null));
            header.addView(writeComment);
            content.addView(composer);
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
                setRepliesVisible(result.parentId(), replyLists.get(result.parentId()), true);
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

        private void setRepliesVisible(String parentId, Replies replies, boolean visible) {
            LinearLayout list = replies.list();
            list.setVisibility(visible ? View.VISIBLE : View.GONE);
            replies.toggle().setText(visible ? R.string.hide_replies_short : R.string.post_replies_show);
            setExpanded(replies.toggle(), visible);
            if (visible) {
                list.removeAllViews();
                load(list, parentId, null);
            }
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
            LinearLayout tools = new LinearLayout(requireContext());
            tools.setGravity(android.view.Gravity.CENTER_VERTICAL);
            content.addView(tools);
            TextView name = new TextView(requireContext());
            name.setText(entry.authorName());
            name.setTextColor(requireContext().getColor(R.color.course_info_title));
            name.setTypeface(null, android.graphics.Typeface.BOLD);
            tools.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            menuIcon(tools, R.string.comment_actions, menu -> {
                if (account.uid().equals(entry.authorUid())) menuAction(menu, R.string.withdraw, () -> withdraw(entry, parentId));
                else menuAction(menu, R.string.post_comment_report, () -> report(entry, parentId));
            });
            text(entry.body(), 16);
            if (parentId == null) {
                LinearLayout actions = new LinearLayout(requireContext());
                if (getResources().getConfiguration().screenWidthDp < 360
                        || getResources().getConfiguration().fontScale > 1.2f) actions.setOrientation(LinearLayout.VERTICAL);
                content.addView(actions);
                actions.addView(textAction(R.string.post_comment_reply, () -> openComposer(entry)));
                var repliesButton = textAction(R.string.post_replies_show, () -> {});
                setExpanded(repliesButton, false);
                repliesButton.setIconGravity(com.google.android.material.button.MaterialButton.ICON_GRAVITY_END);
                actions.addView(repliesButton);
                LinearLayout replyList = column();
                replyList.setVisibility(View.GONE);
                content.addView(replyList);
                Replies replies = new Replies(replyList, repliesButton);
                replyLists.put(entry.id(), replies);
                repliesButton.setOnClickListener(view ->
                        setRepliesVisible(entry.id(), replies, replyList.getVisibility() != View.VISIBLE));
                if (entry.id().equals(showRepliesFor)) {
                    showRepliesFor = null;
                    setRepliesVisible(entry.id(), replies, true);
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
            boolean open = Boolean.TRUE.equals(state.get("open"));
            writeComment.setVisibility(open ? View.INVISIBLE : View.VISIBLE);
            if (!open) return;
            in(composer, () -> {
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
                            else if (replyLists.containsKey(parentId))
                                setRepliesVisible(parentId, replyLists.get(parentId), true);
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

    private void choosePublication() {
        String draftId = arg("publicationDraftId");
        String requestedId = draftId != null ? draftId : arg("updatePostId");
        String documentId = arg("documentId");
        int expectedRevision = requireArguments().getInt("expectedRevision", 0);
        app().local().run(token, db -> {
            for (LocalRecord row : db.dao().records("publication")) {
                var request = Publication.GSON.fromJson(row.payload, Publication.Request.class);
                if (Objects.equals(documentId, request.documentId)
                        && (requestedId == null || requestedId.equals(request.postId))
                        && request.expectedRevision == expectedRevision
                        && !"confirmed".equals(request.status) && !"failed".equals(request.status)) {
                    return request;
                }
            }
            return null;
        }, request -> {
            if (!alive()) return;
            if (request != null) preview(request);
            else if (draftId != null) label(R.string.missing_content);
            else selectPublication(null);
        }, this::showError);
    }

    private void selectPublication(Publication.Request draft) {
        String documentId = arg("documentId");
        String updateId = arg("updatePostId");
        int expectedRevision = draft == null ? requireArguments().getInt("expectedRevision", 0)
                : draft.expectedRevision;
        var previous = draft == null ? null : Publication.GSON.fromJson(draft.snapshot, Publication.Post.class);
        app().local().run(token, db -> db.dao().document(documentId), row -> {
            if (!alive()) return;
            clear();
            if (row == null) { label(R.string.missing_content); return; }
            var document = app().local().gson.fromJson(row.payload, PersonalDocument.class);
            heading(getString(R.string.preview));
            label(R.string.publication_scope);

            var overall = new CheckBox(requireContext());
            overall.setText(R.string.include_overall);
            overall.setChecked(previous == null || !previous.payload.overallExplanation.isEmpty());
            content.addView(overall);
            Set<String> selected = new HashSet<>();
            if (previous == null) document.nodes.forEach(node -> selected.add(node.id));
            else previous.payload.nodes.forEach(node -> selected.add(node.id));
            for (PersonalDocument.Node node : document.nodes) {
                var check = new CheckBox(requireContext());
                check.setText(node.title);
                check.setChecked(selected.contains(node.id));
                check.setOnCheckedChangeListener((view, checked) -> {
                    if (checked) selected.add(node.id);
                    else selected.remove(node.id);
                });
                content.addView(check);
            }

            var category = new Spinner(requireContext());
            category.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item,
                    new String[]{getString(R.string.category_path), getString(R.string.category_explanation),
                            getString(R.string.category_pitfall), getString(R.string.category_resource)}));
            if (previous != null) category.setSelection(Arrays.asList(CATEGORIES).indexOf(previous.category));
            content.addView(category);
            var prepare = button(R.string.preview, () -> {});
            prepare.setOnClickListener(view -> {
                prepare.setEnabled(false);
                try {
                    var request = new Publication.Request();
                    request.documentId = document.id;
                    request.expectedRevision = expectedRevision;
                    request.postId = draft != null ? draft.postId
                            : updateId != null ? updateId : UUID.randomUUID().toString();
                    var lectures = document.linkedNodeIds.stream().map(data::node).filter(Objects::nonNull)
                            .map(node -> node.lectureId).distinct().toList();
                    request.snapshot = Publication.snapshot(document, selected, overall.isChecked(),
                            app().session().displayName(), CATEGORIES[category.getSelectedItemPosition()],
                            data.course.datasetKind, lectures, request.postId, expectedRevision);
                    app().local().record(token, "publication", request.postId, request, () -> {
                        if (alive()) preview(request);
                    }, error -> {
                        if (!alive()) return;
                        prepare.setEnabled(true);
                        showError(error);
                    });
                } catch (IllegalArgumentException error) {
                    prepare.setEnabled(true);
                    showError(error);
                }
            });
        }, this::showError);
    }

    private void preview(Publication.Request request) {
        clear();
        Publication.Post post = Publication.GSON.fromJson(request.snapshot, Publication.Post.class);
        heading(post.title);
        label(R.string.public_notice);
        remixSource(post, false);
        renderPostContent(post, false);
        if ("prepared".equals(request.status)) {
            button(R.string.publish, () -> persistAndSend(request));
            button(R.string.edit_publication_selection, () -> {
                if (!sending && "prepared".equals(request.status)) selectPublication(request);
            });
        } else {
            label(R.string.publication_pending);
            button(R.string.refresh, () -> recheck(request));
        }
    }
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
        clear();
        if (listing) {
            renderAccount();
            message(R.string.publication_confirmed);
            return;
        }
        comments = null;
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
    private void pendingRequests() {
        var currentList = posts;
        app().local().run(token, db -> db.dao().records("publication"), records -> {
            if (!alive() || posts != currentList) return;
            for (LocalRecord record : records) {
                var draft = Publication.GSON.fromJson(record.payload, Publication.Request.class);
                if ("confirmed".equals(draft.status)) continue;
                var snapshot = Publication.GSON.fromJson(draft.snapshot, Publication.Post.class);
                if (data != null && !data.course.id.equals(snapshot.courseId)) continue;
                if ("prepared".equals(draft.status)) {
                    button(getString(R.string.review_unpublished_note, snapshot.title), () -> {
                        Bundle args = scope(snapshot.courseId, null, null);
                        args.putString("documentId", draft.documentId);
                        args.putString("publicationDraftId", draft.postId);
                        args.putInt("expectedRevision", draft.expectedRevision);
                        go(R.id.community, args);
                    });
                } else {
                    button(getString(R.string.recheck_submitted_note, snapshot.title), () -> recheck(draft));
                }
            }
        }, this::showError);
    }
    private void showError(Throwable e){if(!alive())return;if(e instanceof FirebaseFirestoreException f&&f.getCode()==FirebaseFirestoreException.Code.PERMISSION_DENIED)label(R.string.permission_denied);else if(e instanceof FirebaseFirestoreException f&&f.getCode()==FirebaseFirestoreException.Code.ABORTED)label(R.string.revision_conflict);else if(!app().community().online())label(R.string.offline);else error(e);}
    @Override public void onDestroyView(){handler.removeCallbacksAndMessages(null);loading=false;cursor=null;more=null;failure=null;listing=false;posts=null;pull=null;comments=null;listGeneration++;super.onDestroyView();}
}
