package edu.xjtlu.csi301.fogmap.data.remote;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import java.util.HashMap;
import java.util.Map;

public final class DiscussionRepository {
    public static final int PAGE_SIZE = 20;
    public static final int TITLE_LIMIT = 120;
    public static final int BODY_LIMIT = 4000;

    public record Entry(String id, String authorUid, String authorName, String title, String body) {
        public static Entry from(DocumentSnapshot snapshot, boolean topic) {
            String uid = snapshot.getString("authorUid");
            String name = snapshot.getString("authorName");
            String title = topic ? snapshot.getString("title") : null;
            String body = snapshot.getString("body");
            if (!valid(uid, 128) || !valid(name, 100) || !valid(body, BODY_LIMIT)
                    || (topic && !valid(title, TITLE_LIMIT))) {
                throw new IllegalArgumentException("Invalid discussion entry");
            }
            return new Entry(snapshot.getId(), uid, name, title, body);
        }
    }

    private final CommunityRepository community;
    private final AccountSession session;

    public DiscussionRepository(CommunityRepository community, AccountSession session) {
        this.community = community;
        this.session = session;
    }

    private CollectionReference topics(String version) {
        return community.store().collection("discussionCourses").document(version).collection("topics");
    }

    private CollectionReference entries(String version, String topicId) {
        return topicId == null ? topics(version) : topics(version).document(topicId).collection("replies");
    }

    public Task<QuerySnapshot> list(String version, String topicId, DocumentSnapshot cursor) {
        Query query = entries(version, topicId).whereEqualTo("status", "visible")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(PAGE_SIZE);
        if (cursor != null) query = query.startAfter(cursor);
        return query.get(Source.SERVER);
    }

    public Task<DocumentSnapshot> topic(String version, String topicId) {
        return topics(version).document(topicId).get(Source.SERVER);
    }

    public Task<Void> send(AccountSession.Token account, String version, String topicId, String id,
                           String title, String body) {
        if (!community.online()) return Tasks.forException(failure(
                "Discussion connection unavailable", FirebaseFirestoreException.Code.UNAVAILABLE));
        String name = session.displayName().trim();
        if (!valid(name, 100)) name = "Learner";
        Map<String, Object> fields = new HashMap<>();
        fields.put("authorUid", account.uid());
        fields.put("authorName", name);
        fields.put("body", body);
        fields.put("status", "visible");
        fields.put("createdAt", FieldValue.serverTimestamp());
        if (topicId == null) fields.put("title", title);
        DocumentReference target = entries(version, topicId).document(id);
        return community.store().runTransaction(transaction -> {
            if (!session.current(account) || account.uid() == null) {
                throw failure("Discussion session changed", FirebaseFirestoreException.Code.ABORTED);
            }
            DocumentSnapshot existing = transaction.get(target);
            if (existing.exists()) {
                if (account.uid().equals(existing.getString("authorUid"))
                        && body.equals(existing.getString("body"))
                        && (topicId != null || title.equals(existing.getString("title")))) return null;
                throw failure("Discussion request already exists", FirebaseFirestoreException.Code.ALREADY_EXISTS);
            }
            transaction.set(target, fields);
            return null;
        });
    }

    public Task<Void> withdraw(AccountSession.Token account, String version, String topicId, Entry entry) {
        DocumentReference target = entries(version, topicId).document(entry.id());
        return community.store().runTransaction(transaction -> {
            if (!session.current(account) || account.uid() == null) {
                throw failure("Discussion session changed", FirebaseFirestoreException.Code.ABORTED);
            }
            DocumentSnapshot current = transaction.get(target);
            if (!account.uid().equals(current.getString("authorUid"))) {
                throw failure("Discussion author changed", FirebaseFirestoreException.Code.PERMISSION_DENIED);
            }
            if (!"withdrawn".equals(current.getString("status"))) transaction.update(target, "status", "withdrawn");
            return null;
        });
    }

    private static boolean valid(String value, int limit) {
        return value != null && !value.isBlank() && value.codePointCount(0, value.length()) <= limit;
    }

    private static FirebaseFirestoreException failure(String message, FirebaseFirestoreException.Code code) {
        return new FirebaseFirestoreException(message, code);
    }
}
