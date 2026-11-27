package edu.xjtlu.csi301.fogmap.data.local;
import androidx.annotation.NonNull;
import androidx.room.*;
@Entity(tableName="drafts")
public final class DraftEntity {
    @PrimaryKey @NonNull public String documentId="";
    @NonNull public String ownerUid="",courseId="",payload="";
    public int baseRevision;public long updatedAt;
}
