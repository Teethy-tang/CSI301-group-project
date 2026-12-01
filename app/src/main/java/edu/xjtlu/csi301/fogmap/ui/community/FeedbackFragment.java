package edu.xjtlu.csi301.fogmap.ui.community;

import android.os.Bundle;
import android.widget.EditText;
import androidx.annotation.NonNull;
import com.google.firebase.firestore.*;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.ui.account.AuthenticatedFragment;
import java.util.*;

/** Only explicitly submitted feedback goes to the hosted maintainer console. */
public final class FeedbackFragment extends AuthenticatedFragment {
    private String requestId=UUID.randomUUID().toString(),buffer="",bufferUid;
    private EditText reason;private boolean sending;private DocumentSnapshot cursor;
    @Override public void onCreate(Bundle state){super.onCreate(state);if(state!=null){requestId=state.getString("requestId",requestId);buffer=state.getString("reason","");bufferUid=state.getString("owner");}}
    @Override protected void renderAccount(){
        if(!Objects.equals(bufferUid,token.uid())){buffer="";bufferUid=token.uid();requestId=UUID.randomUUID().toString();}
        featureHeader(getString(R.string.feedback),R.string.style_feedback_intro,true);
        if(arg("targetKind")==null){button(R.string.refresh,()->{clear();cursor=null;renderAccount();});loadTickets();return;}
        text(arg("targetId"),16);reason=input(R.string.feedback_reason,buffer,true);watch(reason,value->buffer=value);label(R.string.feedback_notice);
        button(R.string.submit,this::submit);button(R.string.my_feedback,()->go(R.id.feedback,null));
    }
    private void submit(){if(sending)return;if(buffer.trim().isEmpty()||buffer.length()>4000){reason.setError(getString(R.string.feedback_limit));return;}if(!app().community().online()){message(R.string.offline);return;}
        var t=token;String id=requestId;String text=buffer;DocumentReference ref=app().community().store().collection("feedbackTickets").document(id);sending=true;
        ref.get(Source.SERVER).addOnCompleteListener(check->{if(!app().session().current(t)){sending=false;return;}if(check.isSuccessful()&&check.getResult().exists()){sending=false;if(alive()){message(R.string.saved);back();}return;}
            if(!check.isSuccessful()){sending=false;if(alive())error(check.getException());return;}
            Map<String,Object> value=new HashMap<>();value.put("id",id);value.put("reporterUid",t.uid());value.put("targetKind",arg("targetKind"));value.put("targetId",arg("targetId"));value.put("courseVersionId",arg("courseVersionId"));value.put("reason",text);value.put("status","open");value.put("resolution",null);value.put("createdAt",FieldValue.serverTimestamp());value.put("updatedAt",FieldValue.serverTimestamp());
            ref.set(value).addOnCompleteListener(sent->{sending=false;if(!app().session().current(t)||!alive())return;if(sent.isSuccessful()){message(R.string.saved);back();}else error(sent.getException());});
        });
    }
    private void loadTickets(){Query query=app().community().store().collection("feedbackTickets").whereEqualTo("reporterUid",token.uid()).orderBy("updatedAt",Query.Direction.DESCENDING).orderBy(FieldPath.documentId()).limit(20);if(cursor!=null)query=query.startAfter(cursor);var t=token;
        query.get(Source.SERVER).addOnCompleteListener(task->{if(!app().session().current(t)||!alive())return;if(!task.isSuccessful()){error(task.getException());return;}List<DocumentSnapshot> docs=task.getResult().getDocuments();if(docs.isEmpty())label(R.string.empty_feedback);for(DocumentSnapshot doc:docs)card(()->{caption(doc.getString("targetId"));text(doc.getString("reason"),15);divider();caption(getString(R.string.ticket_state,doc.getString("status")));String resolution=doc.getString("resolution");if(resolution!=null)text(resolution,15);});if(docs.size()==20){cursor=docs.get(19);button(R.string.load_more,this::loadTickets);}});
    }
    @Override public void onSaveInstanceState(@NonNull Bundle out){out.putString("requestId",requestId);out.putString("reason",buffer);out.putString("owner",bufferUid);super.onSaveInstanceState(out);}
}
