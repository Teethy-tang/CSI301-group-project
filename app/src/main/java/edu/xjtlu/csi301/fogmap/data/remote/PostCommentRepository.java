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

public final class PostCommentRepository {
    public static final int PAGE_SIZE = 20;
    public static final int BODY_LIMIT = 4000;

    public record Entry(String id, String authorUid, String authorName, String body) {
        public static Entry from(DocumentSnapshot snapshot) {
            String uid = snapshot.getString("authorUid");
            String name = snapshot.getString("authorName");
            String body = snapshot.getString("body");
            if (!valid(uid, 128) || !valid(name, 100) || !valid(body, BODY_LIMIT)) {
                throw new IllegalArgumentException("Invalid comment");
            }
            return new Entry(snapshot.getId(), uid, name, body);
        }
    }

    private final CommunityRepository community;
    private final AccountSession session;

    public PostCommentRepository(CommunityRepository community, AccountSession session) {
        this.community = community;
        this.session = session;
    }

    private CollectionReference entries(String postId, String commentId) {
        var comments = community.store().collection("posts").document(postId).collection("comments");
        return commentId == null ? comments : comments.document(commentId).collection("replies");
    }

    public Task<QuerySnapshot> list(String postId, String commentId, DocumentSnapshot cursor) {
        Query query = entries(postId, commentId).whereEqualTo("status", "visible")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(PAGE_SIZE);
        if (cursor != null) query = query.startAfter(cursor);
        return query.get(Source.SERVER);
    }

    public Task<Void> send(AccountSession.Token account, String postId, String commentId, String id, String body) {
        if (!community.online()) return Tasks.forException(failure(
                "Comment connection unavailable", FirebaseFirestoreException.Code.UNAVAILABLE));
        String name = session.displayName().trim();
        if (!valid(name, 100)) name = "Learner";
        Map<String, Object> fields = new HashMap<>();
        fields.put("authorUid", account.uid());
        fields.put("authorName", name);
        fields.put("body", body);
        fields.put("status", "visible");
        fields.put("createdAt", FieldValue.serverTimestamp());
        DocumentReference target = entries(postId, commentId).document(id);
        return community.store().runTransaction(transaction -> {
            if (!session.current(account) || account.uid() == null) {
                throw failure("Comment session changed", FirebaseFirestoreException.Code.ABORTED);
            }
            DocumentSnapshot existing = transaction.get(target);
            if (existing.exists()) {
                if (account.uid().equals(existing.getString("authorUid"))
                        && body.equals(existing.getString("body"))) return null;
                throw failure("Comment request already exists", FirebaseFirestoreException.Code.ALREADY_EXISTS);
            }
            transaction.set(target, fields);
            return null;
        });
    }

    public Task<Void> withdraw(AccountSession.Token account, String postId, String commentId, Entry entry) {
        DocumentReference target = entries(postId, commentId).document(entry.id());
        return community.store().runTransaction(transaction -> {
            if (!session.current(account) || account.uid() == null) {
                throw failure("Comment session changed", FirebaseFirestoreException.Code.ABORTED);
            }
            DocumentSnapshot current = transaction.get(target);
            if (!account.uid().equals(current.getString("authorUid"))) {
                throw failure("Comment author changed", FirebaseFirestoreException.Code.PERMISSION_DENIED);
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
