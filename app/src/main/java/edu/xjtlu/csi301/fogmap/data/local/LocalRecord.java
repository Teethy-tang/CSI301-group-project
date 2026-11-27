package edu.xjtlu.csi301.fogmap.data.local;
import androidx.annotation.NonNull;
import androidx.room.*;
@Entity(tableName="records",primaryKeys={"kind","id"})
public final class LocalRecord {
    @NonNull public String kind="",id="",payload="";
    public long updatedAt;
    public LocalRecord(){}
    @Ignore public LocalRecord(String kind,String id,String payload){this.kind=kind;this.id=id;this.payload=payload;updatedAt=System.currentTimeMillis();}
}
