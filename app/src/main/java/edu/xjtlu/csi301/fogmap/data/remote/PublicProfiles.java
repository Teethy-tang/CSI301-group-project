package edu.xjtlu.csi301.fogmap.data.remote;
import com.google.firebase.firestore.*;
import edu.xjtlu.csi301.fogmap.logic.ProfileRules;
import java.util.*;
import java.util.function.Consumer;
/** Only public nickname and preset avatar are stored here. No email or private learning data. */
public final class PublicProfiles {
 public record Profile(String name,String avatar){}
 public static void load(CommunityRepository repo,AccountSession session,AccountSession.Token token,String uid,Consumer<Profile> done,Consumer<Throwable> fail){
  repo.store().collection("profiles").document(uid).get(Source.SERVER).addOnCompleteListener(t->{if(!session.current(token))return;if(!t.isSuccessful()){fail.accept(t.getException());return;}var d=t.getResult();try{done.accept(d.exists()?new Profile(ProfileRules.name(d.getString("displayName")),ProfileRules.avatar(d.getString("avatarId"))):null);}catch(IllegalArgumentException e){done.accept(null);}});
 }
 public static void save(CommunityRepository repo,AccountSession session,AccountSession.Token token,String name,String avatar,Runnable done,Consumer<Throwable> fail){
  if(token.uid()==null||!session.current(token)||!repo.online()){fail.accept(new IllegalStateException("Network unavailable"));return;}
  String clean=ProfileRules.name(name);String selected=ProfileRules.avatar(avatar);
  // A transaction requires a server response; never queue an offline profile edit as saved.
  var ref=repo.store().collection("profiles").document(token.uid());
  repo.store().runTransaction(transaction->{
   if(!session.current(token))throw new FirebaseFirestoreException("Session changed",FirebaseFirestoreException.Code.ABORTED);
   transaction.get(ref);
   transaction.set(ref,Map.of("displayName",clean,"avatarId",selected,"updatedAt",FieldValue.serverTimestamp()));return true;
  }).addOnCompleteListener(t->{if(!session.current(token))return;if(!t.isSuccessful()){fail.accept(t.getException());return;}session.publicName(token,clean);var user=session.auth().getCurrentUser();if(user!=null&&user.getUid().equals(token.uid()))user.updateProfile(new com.google.firebase.auth.UserProfileChangeRequest.Builder().setDisplayName(clean).build());done.run();});
 }
}
