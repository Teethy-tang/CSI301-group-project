package edu.xjtlu.csi301.fogmap;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import edu.xjtlu.csi301.fogmap.data.local.*;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class LocalPersistenceTest {
    @Test public void documentsAndDraftSurviveReopenWithoutCrossingDatabases(){
        var context=InstrumentationRegistry.getInstrumentation().getTargetContext();String a="test-room-a-"+UUID.randomUUID(),b="test-room-b-"+UUID.randomUUID();PrivateDatabase db=Room.databaseBuilder(context,PrivateDatabase.class,a).build(),other=Room.databaseBuilder(context,PrivateDatabase.class,b).build();
        try{DocumentEntity first=new DocumentEntity();first.id="first";first.ownerUid="a";first.courseId="c";first.courseVersionId="v";first.title="Saved";first.payload="saved";first.revision=1;db.dao().putDocument(first);DocumentEntity second=new DocumentEntity();second.id="second";second.ownerUid="a";second.courseId="c";db.dao().putDocument(second);DraftEntity draft=new DraftEntity();draft.documentId=first.id;draft.ownerUid="a";draft.courseId="c";draft.baseRevision=1;draft.payload="unsaved input";db.dao().putDraft(draft);db.close();db=Room.databaseBuilder(context,PrivateDatabase.class,a).build();assertEquals(2,db.dao().documents("c").size());assertEquals("saved",db.dao().document("first").payload);assertEquals("unsaved input",db.dao().draft("first").payload);assertTrue(other.dao().documents("c").isEmpty());other.clearAllTables();assertEquals(2,db.dao().documents("c").size());}
        finally{db.close();other.close();context.deleteDatabase(a);context.deleteDatabase(b);}
    }
}
