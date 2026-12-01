package edu.xjtlu.csi301.fogmap.ui.account;
import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.*;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.ui.ScreenFragment;

public final class AuthFragment extends ScreenFragment {
    private boolean busy;
    @Override public void onViewCreated(@NonNull View view,Bundle state){super.onViewCreated(view,state);featureHeader(getString(R.string.sign_in),R.string.style_auth_intro,false);caption(getString(R.string.local_only));
        if(!app().session().configured()){label(R.string.cloud_missing);return;}
        TextInputEditText name=input(R.string.display_name,"",false),email=input(R.string.email,"",false),password=input(R.string.password,"",false);
        email.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        password.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);password.setSaveEnabled(false);
        button(R.string.sign_in,()->authenticate(false,name,email,password));button(R.string.register,()->authenticate(true,name,email,password));
        button(R.string.reset_password,()->{String e=email.getText().toString().trim();if(e.isEmpty()){email.setError(getString(R.string.email));return;}app().session().auth().sendPasswordResetEmail(e).addOnCompleteListener(t->{if(binding==null)return;if(t.isSuccessful())message(R.string.reset_sent);else error(t.getException());});});
    }
    private void authenticate(boolean register,TextInputEditText name,TextInputEditText email,TextInputEditText password){
        if(busy)return;String e=email.getText().toString().trim(),p=password.getText().toString(),displayInput=name.getText().toString().trim();if(!android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches()||p.length()<6||displayInput.length()>100){message(R.string.auth_invalid);return;}busy=true;View operationView=getView();
        var task=register?app().session().auth().createUserWithEmailAndPassword(e,p):app().session().auth().signInWithEmailAndPassword(e,p);
        task.addOnCompleteListener(t->{busy=false;password.setText("");if(binding==null||getView()!=operationView)return;if(!t.isSuccessful()){error(t.getException());return;}
            FirebaseUser user=t.getResult().getUser();if(user==null||app().session().auth().getCurrentUser()==null||!user.getUid().equals(app().session().auth().getCurrentUser().getUid()))return;
            if(register){String display=displayInput.isEmpty()?getString(R.string.default_display_name):displayInput;var session=app().session().token();user.updateProfile(new UserProfileChangeRequest.Builder().setDisplayName(display).build()).addOnCompleteListener(done->{if(binding!=null&&getView()==operationView&&app().session().current(session)){if(!done.isSuccessful()){error(done.getException());return;}message(R.string.auth_success);back();}});}else {message(R.string.auth_success);back();}
        });
    }
}
