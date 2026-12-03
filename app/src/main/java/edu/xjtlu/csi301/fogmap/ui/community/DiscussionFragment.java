package edu.xjtlu.csi301.fogmap.ui.community;

import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestoreException;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.data.model.CourseData;
import edu.xjtlu.csi301.fogmap.data.remote.AccountSession;
import edu.xjtlu.csi301.fogmap.data.remote.DiscussionRepository;
import edu.xjtlu.csi301.fogmap.data.remote.DiscussionRepository.Entry;
import edu.xjtlu.csi301.fogmap.ui.account.AuthenticatedFragment;
import java.util.Objects;
import java.util.UUID;

public final class DiscussionFragment extends AuthenticatedFragment {
    private record Submission(String id, boolean confirmed) {}

    public static final class Draft extends ViewModel {
        private final SavedStateHandle state;
        private final MutableLiveData<Submission> result = new MutableLiveData<>();
        private boolean sending;

        public Draft(SavedStateHandle state) { this.state = state; }

        private void bind(String uid) {
            if (Objects.equals(uid, state.get("owner"))) return;
            discard();
            state.set("owner", uid);
            result.setValue(null);
            sending = false;
        }

        private void discard() {
            for (String key : new String[]{"title", "body", "id", "open", "failed"}) state.remove(key);
        }

        private String value(String key) {
            String value = state.get(key);
            return value == null ? "" : value;
        }
    }

    private Draft draft;
    private DiscussionRepository repository;
    private CourseData course;
    private int generation;

    @Override public void onViewCreated(@NonNull View view, Bundle saved) {
        draft = new ViewModelProvider(this).get(Draft.class);
        super.onViewCreated(view, saved);
        repository = new DiscussionRepository(app().community(), app().session());
        draft.result.observe(getViewLifecycleOwner(), result -> {
            if (result == null || token == null || token.uid() == null || !alive()) return;
            draft.result.setValue(null);
            if (result.confirmed() && arg("topicId") == null) {
                open(result.id());
                return;
            }
            renderAccount();
        });
        app().session().state().observe(getViewLifecycleOwner(), current -> draft.bind(current.uid()));
        app().courses().state().observe(getViewLifecycleOwner(), state -> {
            if (course == null && token != null && token.uid() != null && !state.loading()) renderAccount();
        });
    }

    @Override protected int signInHeading() { return R.string.discussions; }

    @Override protected void renderAccount() {
        if (repository == null) return;
        draft.bind(token.uid());
        clear();
        int request = ++generation;
        course = app().courses().get(arg("courseId"));
        if (course == null) {
            label(R.string.missing_content);
            return;
        }
        String topicId = arg("topicId");
        if (topicId == null) {
            heading(getString(R.string.discussion_course_title, course.course.code));
            composer(true);
            button(R.string.refresh, this::renderAccount);
            list(request, null, null);
            return;
        }

        View loading = label(R.string.loading);
        var account = token;
        repository.topic(version(), topicId).addOnCompleteListener(task -> {
            if (!active(request, account)) return;
            loading.setVisibility(View.GONE);
            if (!task.isSuccessful()) {
                loadFailure(task.getException(), this::renderAccount);
                return;
            }
            if (!task.getResult().exists() || !"visible".equals(task.getResult().getString("status"))) {
                label(R.string.missing_content);
                return;
            }
            Entry topic;
            try {
                topic = Entry.from(task.getResult(), true);
            } catch (RuntimeException invalid) {
                label(R.string.discussion_unavailable);
                return;
            }
            card(() -> {
                heading(topic.title());
                caption(topic.authorName());
                text(topic.body(), 16);
                entryActions(topic, null);
            });
            composer(false);
            section(R.string.discussion_replies);
            button(R.string.refresh, this::renderAccount);
            list(request, topicId, null);
        });
    }

    private void list(int request, String topicId, DocumentSnapshot cursor) {
        var account = token;
        View loading = label(R.string.loading);
        repository.list(version(), topicId, cursor).addOnCompleteListener(task -> {
            if (!active(request, account)) return;
            content.removeView(loading);
            if (!task.isSuccessful()) {
                loadFailure(task.getException(), () -> list(request, topicId, cursor));
                return;
            }
            var documents = task.getResult().getDocuments();
            boolean shown = false;
            for (DocumentSnapshot snapshot : documents) {
                Entry entry;
                try {
                    entry = Entry.from(snapshot, topicId == null);
                } catch (RuntimeException invalid) {
                    continue;
                }
                shown = true;
                card(() -> {
                    if (topicId == null) {
                        button(entry.title(), () -> open(entry.id()));
                        caption(entry.authorName());
                    } else {
                        caption(entry.authorName());
                        text(entry.body(), 16);
                        entryActions(entry, topicId);
                    }
                });
            }
            if (!shown && cursor == null) {
                label(topicId == null ? R.string.discussion_empty : R.string.discussion_no_replies);
            }
            if (documents.size() == DiscussionRepository.PAGE_SIZE) {
                var next = button(R.string.load_more, () -> {});
                next.setOnClickListener(v -> {
                    content.removeView(next);
                    list(request, topicId, documents.get(documents.size() - 1));
                });
            }
        });
    }

    private void composer(boolean topic) {
        if (!Boolean.TRUE.equals(draft.state.get("open"))) {
            button(topic ? R.string.discussion_new : R.string.discussion_reply, () -> {
                draft.state.set("open", true);
                renderAccount();
            });
            return;
        }
        card(() -> {
            label(R.string.discussion_public_notice);
            var title = topic ? input(R.string.discussion_title, draft.value("title"), false) : null;
            var body = input(topic ? R.string.discussion_body : R.string.discussion_reply_body,
                    draft.value("body"), true);
            boolean locked = draft.state.contains("id");
            if (title != null) {
                title.setEnabled(!locked);
                watch(title, value -> draft.state.set("title", value));
            }
            body.setEnabled(!locked);
            watch(body, value -> draft.state.set("body", value));
            if (locked) label(draft.sending ? R.string.discussion_sending : R.string.discussion_send_failed);
            else if (Boolean.TRUE.equals(draft.state.get("failed"))) label(R.string.discussion_permission);
            var send = button(locked ? R.string.retry
                    : topic ? R.string.discussion_publish_topic : R.string.discussion_publish_reply, () -> {
                String chosenTitle = draft.value("title").trim();
                String chosenBody = draft.value("body").trim();
                if (title != null && !valid(chosenTitle, DiscussionRepository.TITLE_LIMIT)) {
                    title.setError(getString(R.string.discussion_bad_title));
                    return;
                }
                if (!valid(chosenBody, DiscussionRepository.BODY_LIMIT)) {
                    body.setError(getString(R.string.discussion_bad_body));
                    return;
                }
                send(chosenTitle, chosenBody);
            });
            send.setEnabled(!draft.sending);
            if (!locked) button(R.string.cancel, () -> {
                draft.discard();
                renderAccount();
            });
        });
    }

    private void send(String title, String body) {
        if (draft.sending) return;
        if (!app().community().online()) {
            message(R.string.offline);
            return;
        }
        var account = token;
        String id = draft.state.get("id");
        if (id == null) {
            id = UUID.randomUUID().toString();
            draft.state.set("id", id);
        }
        String requestId = id;
        Draft currentDraft = draft;
        var session = app().session();
        draft.sending = true;
        repository.send(account, version(), arg("topicId"), id, title, body).addOnCompleteListener(task -> {
            if (!session.current(account) || !requestId.equals(currentDraft.state.get("id"))) return;
            currentDraft.sending = false;
            if (task.isSuccessful()) currentDraft.discard();
            else if (task.getException() instanceof FirebaseFirestoreException error
                    && (error.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED
                    || error.getCode() == FirebaseFirestoreException.Code.INVALID_ARGUMENT)) {
                currentDraft.state.remove("id");
                currentDraft.state.set("failed", true);
            }
            currentDraft.result.setValue(new Submission(requestId, task.isSuccessful()));
        });
        renderAccount();
    }

    private void entryActions(Entry entry, String topicId) {
        if (token.uid().equals(entry.authorUid())) {
            button(R.string.discussion_withdraw, () -> confirmWithdrawal(entry, topicId));
        } else {
            button(R.string.discussion_report, () -> {
                Bundle args = scope(course.course.id, null, null);
                args.putString("courseVersionId", version());
                args.putString("targetKind", topicId == null ? "discussion_topic" : "discussion_reply");
                args.putString("targetId", topicId == null ? entry.id() : topicId + "/" + entry.id());
                go(R.id.feedback, args);
            });
        }
    }

    private void confirmWithdrawal(Entry entry, String topicId) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage(topicId == null ? R.string.discussion_withdraw_topic : R.string.discussion_withdraw_reply)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.discussion_withdraw, (dialog, which) -> {
                    var account = token;
                    if (!app().community().online()) {
                        message(R.string.offline);
                        return;
                    }
                    int request = generation;
                    repository.withdraw(account, version(), topicId, entry).addOnCompleteListener(task -> {
                        if (!active(request, account)) return;
                        if (!task.isSuccessful()) {
                            message(R.string.discussion_unavailable);
                        } else if (topicId == null) {
                            back();
                        } else {
                            renderAccount();
                        }
                    });
                }).show();
    }

    private void open(String id) {
        Bundle args = scope(course.course.id, null, null);
        args.putString("topicId", id);
        go(R.id.discussion, args);
    }

    private String version() { return course.course.courseVersionId; }

    private boolean active(int request, AccountSession.Token account) {
        return request == generation && binding != null && app().session().current(account);
    }

    private void loadFailure(Throwable error, Runnable retry) {
        var parent = content;
        card(() -> {
            label(error instanceof FirebaseFirestoreException service
                    && service.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED
                    ? R.string.discussion_permission : !app().community().online()
                    ? R.string.offline : R.string.discussion_unavailable);
            View failure = parent.getChildAt(parent.getChildCount() - 1);
            button(R.string.retry, () -> {
                parent.removeView(failure);
                retry.run();
            });
        });
    }

    private static boolean valid(String value, int limit) {
        return !value.isBlank() && value.codePointCount(0, value.length()) <= limit;
    }
}
