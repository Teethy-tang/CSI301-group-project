package edu.xjtlu.csi301.fogmap.data.local;
import androidx.room.*;
@Database(entities={DocumentEntity.class,DraftEntity.class,LocalRecord.class},version=1,exportSchema=true)
public abstract class PrivateDatabase extends RoomDatabase {public abstract PrivateDao dao();}
