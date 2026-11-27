package edu.xjtlu.csi301.fogmap.data.local;
import androidx.room.*;
import java.util.List;
@Database(entities={LocalRecord.class},version=1,exportSchema=true)
public abstract class PublicDatabase extends RoomDatabase {
    public abstract Dao dao();
    @androidx.room.Dao public interface Dao {
        @Query("SELECT * FROM records WHERE kind = :kind") List<LocalRecord> records(String kind);
        @Query("SELECT * FROM records WHERE kind = :kind AND id = :id") LocalRecord record(String kind,String id);
        @Insert(onConflict=OnConflictStrategy.REPLACE) void put(LocalRecord record);
    }
}
