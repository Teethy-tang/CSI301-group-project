package edu.xjtlu.csi301.fogmap;

import android.os.*;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.espresso.*;
import edu.xjtlu.csi301.fogmap.ui.MainActivity;
import org.junit.Test;
import org.hamcrest.Matcher;
import java.io.*;
import static androidx.test.espresso.Espresso.*;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static androidx.test.espresso.assertion.ViewAssertions.*;
import static org.hamcrest.Matchers.*;

public final class LayoutFlowTest {
    private boolean contains(View v,String text){if(v instanceof TextView t&&t.getText().toString().contains(text))return true;if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)if(contains(g.getChildAt(i),text))return true;return false;}
    private void await(String text){onView(isRoot()).perform(new ViewAction(){public Matcher<View> getConstraints(){return isRoot();}public String getDescription(){return "wait for "+text;}public void perform(UiController ui,View root){long end=SystemClock.uptimeMillis()+15000;while(SystemClock.uptimeMillis()<end){if(contains(root,text))return;ui.loopMainThreadForAtLeast(50);}throw new AssertionError("Missing "+text);}});}
    private void shot(String name)throws Exception{var inst=InstrumentationRegistry.getInstrumentation();inst.waitForIdleSync();java.util.concurrent.CountDownLatch frame=new java.util.concurrent.CountDownLatch(1);inst.runOnMainSync(()->android.view.Choreographer.getInstance().postFrameCallback(t->android.view.Choreographer.getInstance().postFrameCallback(t2->frame.countDown())));org.junit.Assert.assertTrue(frame.await(3,java.util.concurrent.TimeUnit.SECONDS));File dir=new File(inst.getTargetContext().getExternalFilesDir(null),"verification");dir.mkdirs();try(var out=new FileOutputStream(new File(dir,"layout-"+name+".png"))){inst.getUiAutomation().takeScreenshot().compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}}
    @Test public void courseLandingSeparatesInformationFromLearning()throws Exception{
        try(var activity=ActivityScenario.launch(MainActivity.class)){await("CAN201");onView(withText(R.string.course_intro)).check(doesNotExist());onView(withText(R.string.review_learning)).check(doesNotExist());shot("courses");
            FogMapApp app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();var c=app.courses().get("can201");onView(withText(c.course.code+" · "+c.course.name)).perform(click());await(app.getString(R.string.course_info));shot("course-info");
            onView(withText(app.getString(R.string.lecture_format,c.lectures.get(0).lectureNumber,c.lectures.get(0).title))).check(doesNotExist());onView(withText(R.string.enter_learning)).perform(scrollTo());shot("course-info-bottom");onView(withText(R.string.enter_learning)).perform(click());await(c.lectures.get(0).title);shot("course-graph");
        }
    }
    @Test public void scheduleFiltersSurviveRotationAndReturnFromEvent()throws Exception{
        try(var activity=ActivityScenario.launch(MainActivity.class)){await("CAN201");activity.onActivity(a->a.navigate(R.id.schedule,null));FogMapApp app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();var c=app.courses().get("aip304");await(c.events.get(0).title);shot("schedule");
            onView(withId(R.id.schedule_course_filter)).perform(scrollTo(),click());onData(allOf(is(instanceOf(String.class)),is("AIP304"))).perform(click());activity.recreate();onView(withId(R.id.schedule_course_filter)).check(matches(withSpinnerText("AIP304")));
            onView(withText(R.string.filter_personal)).perform(scrollTo(),click());shot("schedule-filtered");activity.onActivity(a->{var host=(androidx.navigation.fragment.NavHostFragment)a.getSupportFragmentManager().findFragmentById(R.id.nav_host);var f=host.getChildFragmentManager().getPrimaryNavigationFragment();org.junit.Assert.assertEquals("personal",new androidx.lifecycle.ViewModelProvider(f).get(edu.xjtlu.csi301.fogmap.ui.schedule.ScheduleViewModel.class).category());});onView(withText(c.events.get(0).title)).check(doesNotExist());
            onView(withText(R.string.filter_all_events)).perform(scrollTo(),click());await(c.events.get(0).title);onView(withText(c.events.get(0).title)).perform(scrollTo(),click());await(app.getString(R.string.event_source_course));shot("event-detail");Espresso.pressBack();onView(withId(R.id.schedule_course_filter)).check(matches(withSpinnerText("AIP304")));
        }
    }

    @Test public void teachersKeepTheirOwnOfficeAndHours()throws Exception{
        try(var activity=ActivityScenario.launch(MainActivity.class)){await("CAN201");FogMapApp app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();var c=app.courses().get("can201");
            activity.onActivity(a->{Bundle b=new Bundle();b.putString("courseId",c.course.id);a.navigate(R.id.study,b);});await("Fei Cheng");
            onView(withText("EE216")).perform(scrollTo()).check(matches(isDescendantOfA(allOf(isAssignableFrom(com.google.android.material.card.MaterialCardView.class),hasDescendant(withText("Fei Cheng"))))));shot("teacher-fei");
            onView(withText("SC554A")).perform(scrollTo()).check(matches(isDescendantOfA(allOf(isAssignableFrom(com.google.android.material.card.MaterialCardView.class),hasDescendant(withText("Gordon Boateng"))))));shot("teacher-gordon");
            onView(withText("Tuesday 14:00–15:00\nWednesday 14:00–15:00")).check(matches(isDescendantOfA(allOf(isAssignableFrom(com.google.android.material.card.MaterialCardView.class),hasDescendant(withText("Gordon Boateng"))))));
        }
    }
    @Test public void fullscreenKeepsViewportAndSupportsLectureAndNodeNavigation()throws Exception{
        try(var activity=ActivityScenario.launch(MainActivity.class)){await("CAN201");FogMapApp app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();var c=app.courses().get("can201");
            activity.onActivity(a->{Bundle b=new Bundle();b.putString("courseId",c.course.id);b.putString("mode","overview");a.navigate(R.id.study,b);});
            onView(withText(R.string.fullscreen_graph)).perform(scrollTo(),click());onView(withId(R.id.bottom_nav)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            activity.onActivity(a->{var graph=(edu.xjtlu.csi301.fogmap.ui.graph.GraphView)a.findViewById(R.id.fullscreen_graph_view);Bundle b=new Bundle();b.putFloat("zoom",1.6f);b.putFloat("x",42);b.putFloat("y",27);graph.viewport(b);});activity.recreate();
            onView(withId(R.id.graph_scope)).check(matches(withText("CAN201")));activity.onActivity(a->{var graph=(edu.xjtlu.csi301.fogmap.ui.graph.GraphView)a.findViewById(R.id.fullscreen_graph_view);org.junit.Assert.assertEquals(1.6f,graph.viewport().getFloat("zoom"),.001f);});shot("graph-fullscreen");
            onView(withId(R.id.graph_exit)).perform(click());onView(withId(R.id.bottom_nav)).check(matches(isDisplayed()));
            activity.onActivity(a->{var host=(androidx.navigation.fragment.NavHostFragment)a.getSupportFragmentManager().findFragmentById(R.id.nav_host);var f=host.getChildFragmentManager().getPrimaryNavigationFragment();var vm=new androidx.lifecycle.ViewModelProvider(f).get(edu.xjtlu.csi301.fogmap.ui.course.StudyViewModel.class);Bundle b=vm.state.get("viewport");org.junit.Assert.assertEquals(1.6f,b.getFloat("zoom"),.001f);});
            onView(withText(R.string.fullscreen_graph)).perform(scrollTo(),click());onView(withId(R.id.graph_list)).perform(click());onView(withText(c.lectures.get(0).title)).perform(click());
            onView(withText(R.string.fullscreen_graph)).perform(scrollTo(),click());onView(withId(R.id.graph_scope)).check(matches(withText("CAN201 · "+c.lectures.get(0).title)));shot("lecture-fullscreen");
            onView(withId(R.id.graph_list)).perform(click());onView(withText(c.nodes.get(0).title)).perform(click());await(app.getString(R.string.explanation));Espresso.pressBack();onView(withId(R.id.fullscreen_graph_view)).check(matches(isDisplayed()));Espresso.pressBack();onView(withId(R.id.bottom_nav)).check(matches(isDisplayed()));
        }
    }
}
