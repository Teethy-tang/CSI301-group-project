package edu.xjtlu.csi301.fogmap;

import android.os.SystemClock;
import android.graphics.Color;
import com.google.android.material.button.MaterialButton;
import edu.xjtlu.csi301.fogmap.ui.graph.GraphView;
import android.view.*;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import org.junit.*;
import org.junit.runner.RunWith;
import org.hamcrest.Matcher;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import java.util.*;
import java.util.concurrent.*;
import edu.xjtlu.csi301.fogmap.ui.MainActivity;

@RunWith(AndroidJUnit4.class)
public class PersonalEditorTest {
    private static boolean contains(View v,String text){if(v instanceof TextView t&&(t.getText().toString().contains(text)||(t.getHint()!=null&&t.getHint().toString().contains(text))))return true;if(v instanceof com.google.android.material.textfield.TextInputLayout input&&input.getHint()!=null&&input.getHint().toString().contains(text))return true;if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)if(contains(g.getChildAt(i),text))return true;return false;}
    private void waitText(String text){onView(isRoot()).perform(new ViewAction(){public Matcher<View> getConstraints(){return isRoot();}public String getDescription(){return "wait for "+text;}public void perform(UiController ui,View view){long end=SystemClock.uptimeMillis()+15000;while(SystemClock.uptimeMillis()<end){if(contains(view,text))return;ui.loopMainThreadForAtLeast(50);}throw new AssertionError("Missing: "+text);}});}
    private void addToMap(int action) {
        onView(withContentDescription(R.string.graph_add_items)).perform(scrollTo(), click());
        onView(withText(action)).perform(click());
    }

    private static ViewAction tapNewMapTwice() {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isAssignableFrom(MaterialButton.class); }
            @Override public String getDescription() { return "check the creation icon and tap twice before the draft is written"; }
            @Override public void perform(UiController ui, View view) {
                MaterialButton button = (MaterialButton) view;
                assertNotNull(button.getIcon());
                assertNotNull(button.getIconTint());
                assertEquals(Color.WHITE, button.getIconTint().getDefaultColor());
                assertTrue(button.performClick());
                assertTrue(button.performClick());
            }
        };
    }

    @Test public void editNodeRecoverDraftSaveAndDiscard()throws Exception{
        Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("emulatorBackend")));var inst=InstrumentationRegistry.getInstrumentation();FogMapApp app=(FogMapApp)inst.getTargetContext().getApplicationContext();Tasks.await(app.session().auth().createUserWithEmailAndPassword("editor-"+UUID.randomUUID()+"@example.invalid",UUID.randomUUID()+"Aa9!"),20,TimeUnit.SECONDS);
        String title="My draft "+UUID.randomUUID().toString().substring(0,8);
        try(var activity=ActivityScenario.launch(MainActivity.class)){
            onView(withId(R.id.personal)).perform(click());waitText("CAN201");onView(withText("CAN201")).perform(scrollTo(),click());onView(withText(R.string.my_maps)).perform(click());waitText(app.getString(R.string.empty_maps_workspace));onView(withText(R.string.new_map)).perform(scrollTo(), tapNewMapTwice());
            waitText(app.getString(R.string.overall));
            onView(isAssignableFrom(GraphView.class)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withText(R.string.map_canvas_view_empty)).check(matches(isDisplayed()));
            CompletableFuture<Integer> drafts = new CompletableFuture<>();
            app.local().run(app.session().token(), db -> db.dao().drafts("can201").size(),
                    drafts::complete, drafts::completeExceptionally);
            assertEquals(Integer.valueOf(1), drafts.get(10, TimeUnit.SECONDS));
            onView(withText(R.string.map_details)).perform(scrollTo(), click());
            onView(withHint(R.string.title)).perform(scrollTo(), replaceText(title), closeSoftKeyboard());
            onView(withHint(R.string.overall)).perform(scrollTo(), replaceText("A text-only explanation is valid."), closeSoftKeyboard());onView(withContentDescription(R.string.graph_add_items)).check(doesNotExist());
            onView(withContentDescription(R.string.edit_map)).perform(scrollTo(), click());
            onView(withText(R.string.map_canvas_empty)).check(matches(isDisplayed()));
            addToMap(R.string.add_node);onView(withHint(R.string.node_title)).inRoot(isDialog()).perform(replaceText("My own concept"),closeSoftKeyboard());onView(withHint(R.string.node_explanation)).inRoot(isDialog()).perform(replaceText("I can edit this node."),closeSoftKeyboard());onView(withText(R.string.save)).inRoot(isDialog()).perform(click());waitText(app.getString(R.string.draft_saved));
            addToMap(R.string.add_node);
            onView(withHint(R.string.node_title)).inRoot(isDialog()).perform(replaceText("Related concept"), closeSoftKeyboard());
            onView(withText(R.string.save)).inRoot(isDialog()).perform(click());
            addToMap(R.string.add_edge);
            onView(withContentDescription(R.string.select_start)).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withContentDescription(R.string.select_end)).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withHint(R.string.connection_reason)).inRoot(isDialog()).perform(scrollTo(),
                    replaceText("These two ideas are linked."), closeSoftKeyboard());
            onView(withText(R.string.save)).inRoot(isDialog()).perform(click());
            onView(withText(R.string.relations)).perform(scrollTo(), click());
            waitText("These two ideas are linked.");
            activity.recreate();onView(withHint(R.string.title)).check(matches(withText(title)));
        }
        try(var reopened=ActivityScenario.launch(MainActivity.class)){
            onView(withId(R.id.personal)).perform(click());waitText("CAN201");onView(withText("CAN201")).perform(scrollTo(),click());onView(withText(R.string.my_maps)).perform(click());waitText(title);onView(withText(title)).perform(scrollTo(),click());waitText(app.getString(R.string.overall));onView(withHint(R.string.title)).check(matches(withText(title)));onView(withText(R.string.save)).perform(scrollTo(),click());waitText(app.getString(R.string.saved));
            onView(withHint(R.string.overall)).perform(scrollTo(),replaceText("Updated after the first save."),closeSoftKeyboard());onView(withText(R.string.save)).perform(scrollTo(),click());waitText(app.getString(R.string.saved));
            onView(withHint(R.string.title)).perform(scrollTo(),replaceText("Discarded edit"),closeSoftKeyboard());Espresso.pressBack();onView(withText(R.string.discard)).inRoot(isDialog()).perform(click());waitText(title);onView(withText(title)).perform(scrollTo(),click());waitText(app.getString(R.string.overall));onView(withHint(R.string.title)).check(matches(withText(title)));onView(withHint(R.string.overall)).check(matches(withText("Updated after the first save.")));
        }
        inst.runOnMainSync(()->app.session().signOut());
    }
}
