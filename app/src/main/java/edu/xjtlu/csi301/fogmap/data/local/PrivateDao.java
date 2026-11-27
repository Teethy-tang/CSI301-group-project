package edu.xjtlu.csi301.fogmap.data.local;
import androidx.room.*;
import java.util.List;
@Dao public interface PrivateDao {
    @Query("SELECT * FROM documents WHERE courseId = :course ORDER BY updatedAt DESC, id") List<DocumentEntity> documents(String course);
    @Query("SELECT * FROM documents WHERE id = :id") DocumentEntity document(String id);
    @Insert(onConflict=OnConflictStrategy.REPLACE) void putDocument(DocumentEntity doc);
    @Query("DELETE FROM documents WHERE id = :id") void deleteDocument(String id);
    @Query("SELECT * FROM drafts WHERE documentId = :id") DraftEntity draft(String id);
    @Query("SELECT * FROM drafts WHERE courseId = :course ORDER BY updatedAt DESC") List<DraftEntity> drafts(String course);
    @Insert(onConflict=OnConflictStrategy.REPLACE) void putDraft(DraftEntity draft);
    @Query("DELETE FROM drafts WHERE documentId = :id") void deleteDraft(String id);
    @Query("SELECT * FROM records WHERE kind = :kind AND id = :id") LocalRecord record(String kind,String id);
    @Query("SELECT * FROM records WHERE kind = :kind ORDER BY updatedAt DESC,id") List<LocalRecord> records(String kind);
    @Insert(onConflict=OnConflictStrategy.REPLACE) void putRecord(LocalRecord record);
    @Query("DELETE FROM records WHERE kind = :kind AND id = :id") void deleteRecord(String kind,String id);
    @Query("DELETE FROM documents") void clearDocuments();
    @Query("DELETE FROM drafts") void clearDrafts();
    @Query("DELETE FROM records WHERE kind = :kind") void clearKind(String kind);
}
