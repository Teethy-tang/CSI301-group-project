package edu.xjtlu.csi301.fogmap.data.local;
import androidx.annotation.NonNull;
import androidx.room.*;
@Entity(tableName="documents",indices={@Index({"courseId","updatedAt"})})
public final class DocumentEntity {
    @PrimaryKey @NonNull public String id="";
    @NonNull public String ownerUid="",courseId="",courseVersionId="",title="",payload="";
    public int revision;public long updatedAt;
}
