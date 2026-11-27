package edu.xjtlu.csi301.fogmap;

import android.app.Application;
import android.os.Bundle;
import androidx.test.runner.AndroidJUnitRunner;
import com.google.firebase.*;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

/** Emulator wiring exists only in the instrumentation APK and requires an explicit test argument. */
public final class FogMapTestRunner extends AndroidJUnitRunner {
    private boolean emulator;
    @Override public void onCreate(Bundle args){emulator="true".equals(args.getString("emulatorBackend"));super.onCreate(args);}
    @Override public void callApplicationOnCreate(Application app){
        if(emulator){for(FirebaseApp existing:FirebaseApp.getApps(app))existing.delete();FirebaseApp.initializeApp(app,new FirebaseOptions.Builder().setApplicationId("1:123:android:test").setApiKey("emulator-only-api-key").setProjectId("demo-fogmap").build());FirebaseAuth.getInstance().useEmulator("10.0.2.2",9099);FirebaseFirestore.getInstance().useEmulator("10.0.2.2",8080);}
        super.callApplicationOnCreate(app);
    }
}
