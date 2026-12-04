package edu.xjtlu.csi301.fogmap;

import android.view.*;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.espresso.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.hamcrest.Matcher;
import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static androidx.test.espresso.assertion.ViewAssertions.*;
import static org.hamcrest.Matchers.*;
import edu.xjtlu.csi301.fogmap.ui.MainActivity;
import java.util.concurrent.*;

@RunWith(AndroidJUnit4.class)
public class LearningFlowTest {
    private void awaitText(String text) {
        awaitView(withText(containsString(text)));
    }

    private void awaitView(Matcher<View> matcher) {
        onView(isRoot()).perform(new ViewAction() {
            public Matcher<View> getConstraints() { return isRoot(); }
            public String getDescription() { return "Wait for " + matcher; }
            public void perform(UiController controller, View root) {
                long deadline = android.os.SystemClock.uptimeMillis() + 15_000;
                while (android.os.SystemClock.uptimeMillis() < deadline) {
                    for (View view : androidx.test.espresso.util.TreeIterables.breadthFirstViewTraversal(root)) {
                        if (matcher.matches(view)) return;
                    }
                    controller.loopMainThreadForAtLeast(50);
                }
                throw new AssertionError("Timed out waiting for " + matcher);
            }
        });
    }

    private void shot(String name) throws Exception {
        VerificationScreenshot.save(name + "-api" + android.os.Build.VERSION.SDK_INT);
    }

    @Test public void guestCourseSearchNodePdfAndBackSurviveRecreation()throws Exception{
        try(ActivityScenario<MainActivity> activity=ActivityScenario.launch(MainActivity.class)){
            FogMapApp app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
            CountDownLatch loaded=new CountDownLatch(1);InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{if(!app.courses().state().getValue().loading())loaded.countDown();else app.courses().state().observeForever(new androidx.lifecycle.Observer<edu.xjtlu.csi301.fogmap.data.preset.CourseRepository.State>(){public void onChanged(edu.xjtlu.csi301.fogmap.data.preset.CourseRepository.State s){if(!s.loading()){app.courses().state().removeObserver(this);loaded.countDown();}}});});
            org.junit.Assert.assertTrue(loaded.await(15,TimeUnit.SECONDS));var course=app.courses().get("can201");org.junit.Assert.assertNotNull(course);String courseTitle=course.course.name;awaitText(courseTitle);shot("courses");onView(withText(courseTitle)).perform(scrollTo(),click());
            onView(withId(R.id.search_input)).perform(replaceText("DNS"),closeSoftKeyboard());awaitText("Domain Name System");
            var node=course.nodes.stream().filter(n->n.aliases.contains("DNS")||n.title.contains("Domain Name System")).findFirst().orElseThrow();onView(allOf(withText(node.title),isDescendantOfA(isAssignableFrom(androidx.recyclerview.widget.RecyclerView.class)))).perform(scrollTo(),click());awaitText(node.explanation);shot("knowledge-point");
            onView(withText(R.string.view_source)).perform(scrollTo(), click());
            var src = node.sources.get(0);
            int count = course.material(src.materialId).pageCount;
            String page = app.getString(R.string.reader_page_indicator, src.pageNumber, count);
            awaitText(page);
            onView(withId(R.id.account_avatar)).check(doesNotExist());
            awaitRenderedPage(app.getString(R.string.page_format, src.pageNumber, count));
            shot("pdf");
            onView(withId(R.id.reader_page_nodes)).perform(click());
            awaitText(app.getString(R.string.reader_sheet_title, src.pageNumber));
            onView(withText(node.title)).check(matches(isDisplayed()));
            shot("pdf-concepts");
            onView(withContentDescription(R.string.close)).perform(click());
            awaitRenderedPage(app.getString(R.string.page_format, src.pageNumber, count));
            onView(withId(R.id.pdf_view)).check(matches(isDisplayed()));
            activity.recreate();
            awaitText(page);

            onView(withId(R.id.pdf_view)).perform(swipeUp());
            awaitDifferentPage(count, src.pageNumber);
            onView(withId(R.id.page_label)).perform(click());
            onView(withClassName(endsWith("EditText"))).perform(replaceText(Integer.toString(count)), closeSoftKeyboard());
            onView(withId(android.R.id.button1)).perform(click());
            awaitText(app.getString(R.string.reader_page_indicator, count, count));
            Espresso.pressBack();
            awaitText(node.explanation);
            Espresso.pressBack();
            onView(withId(R.id.search_input)).check(matches(withText("DNS")));
            shot("search-restored");
        }
    }
    @Test public void secondCourseLectureSearchAndLandscapeKeepContext()throws Exception{
        try(ActivityScenario<MainActivity> activity=ActivityScenario.launch(MainActivity.class)){
            awaitText("AIP304");FogMapApp app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();var course=app.courses().get("aip304");
            onView(withText(course.course.name)).perform(scrollTo(),click());onView(withText(R.string.enter_learning)).perform(scrollTo(),click());
            onView(withContentDescription(R.string.lectures)).perform(scrollTo(),click());
            var lecture=course.lectures.get(0);onView(withText(app.getString(R.string.lecture_format,lecture.lectureNumber,lecture.title))).perform(scrollTo(),click());
            onView(withText(R.string.search_scope_lecture)).perform(scrollTo(), click());
            onView(withText(R.string.search_scope_course)).perform(click());
            onView(withText(R.string.search_scope_course)).check(matches(isDisplayed()));
            String unmatched="unmatched_894612_query";onView(withId(R.id.search_input)).perform(replaceText(unmatched),closeSoftKeyboard());awaitText(app.getString(R.string.no_results));
            activity.onActivity(a->a.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));awaitText(app.getString(R.string.no_results));onView(withId(R.id.search_input)).check(matches(withText(unmatched)));onView(withText(R.string.no_results)).perform(scrollTo()).check(matches(isDisplayed()));shot("aip304-landscape-no-results");
            onView(withId(R.id.search_input)).perform(scrollTo(),replaceText(""),closeSoftKeyboard());var node=course.nodes.stream().filter(n->lecture.id.equals(n.lectureId)).findFirst().orElseThrow();onView(allOf(withText(node.title),isDescendantOfA(isAssignableFrom(androidx.recyclerview.widget.RecyclerView.class)))).perform(scrollTo(),click());awaitText(node.explanation);shot("aip304-landscape-node");
            activity.onActivity(a->a.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));awaitText(node.explanation);
        }
    }
    @Test public void aip304MapsDistinguishBothLectureEightsAndOpenLstmSource() throws Exception {
        try (var activity = ActivityScenario.launch(MainActivity.class)) {
            awaitText("AIP304");
            var app = (FogMapApp) InstrumentationRegistry.getInstrumentation()
                    .getTargetContext().getApplicationContext();
            var course = app.courses().get("aip304");
            onView(withText(course.course.name)).perform(scrollTo(), click());
            onView(withText(R.string.enter_learning)).perform(scrollTo(), click());

            onView(withContentDescription(R.string.fullscreen_graph)).perform(scrollTo(), click());
            awaitText(app.getString(R.string.lecture_map_scope, "AIP304"));
            shot("aip304-lecture-map");
            onView(withId(R.id.graph_connections)).perform(click());
            onData(is(app.getString(R.string.lecture_connection_title, "8A", "8B"))).perform(click());
            awaitText("Random forests");
            Espresso.pressBack();
            onView(withId(R.id.graph_list)).perform(click());
            var bagging = course.lectures.stream().filter(l -> l.numberLabel().equals("8B"))
                    .findFirst().orElseThrow();
            String baggingTitle = app.getString(R.string.lecture_format, "8B", bagging.title);
            onData(is(baggingTitle)).perform(click());
            awaitText(baggingTitle);
            Espresso.pressBack();
            Espresso.pressBack();

            onView(withContentDescription(R.string.fullscreen_concept_map)).perform(scrollTo(), click());
            awaitText(app.getString(R.string.concept_map_scope, "AIP304"));
            onView(withId(R.id.graph_focus)).perform(click());
            shot("aip304-knowledge-map");
            var lstm = course.node(course.course.courseVersionId + ":lstm");
            String listTitle = app.getString(R.string.concept_with_lecture,
                    app.getString(R.string.lecture_number_only, "12"), lstm.title);
            onView(withId(R.id.graph_list)).perform(click());
            onData(is(listTitle)).perform(click());
            awaitText(lstm.explanation);
            var source = lstm.sources.get(0);
            var material = course.material(source.materialId);
            onView(withText(R.string.view_source)).perform(scrollTo(), click());
            onData(is(app.getString(R.string.source_format, material.title, source.pageNumber)))
                    .perform(click());
            awaitText(app.getString(R.string.reader_page_indicator, source.pageNumber, material.pageCount));
            awaitRenderedPage(app.getString(R.string.page_format, source.pageNumber, material.pageCount));
            onView(withId(R.id.pdf_view)).check(matches(isDisplayed()));
            shot("aip304-lstm-pdf");
        }
    }

    @Test public void followsLogisticRegressionPrerequisiteToTheExactSlides() throws Exception {
        try (var activity = ActivityScenario.launch(MainActivity.class)) {
            awaitText("AIP304");
            var app = (FogMapApp) InstrumentationRegistry.getInstrumentation()
                    .getTargetContext().getApplicationContext();
            var course = app.courses().get("aip304");
            var logistic = course.node(course.course.courseVersionId + ":logistic");
            var gradient = course.node(course.course.courseVersionId + ":gradient");
            onView(withText(course.course.name)).perform(scrollTo(), click());
            onView(withId(R.id.search_input)).perform(replaceText(logistic.title), closeSoftKeyboard());
            var result = allOf(withText(logistic.title), withId(R.id.row_title));
            awaitView(result);
            onView(result).perform(scrollTo(), click());
            awaitText(logistic.explanation);
            onView(allOf(withText(gradient.title), not(withId(R.id.row_title)))).perform(scrollTo(), click());
            awaitText(gradient.explanation);
            var cited = gradient.sources.get(0);
            org.junit.Assert.assertEquals(32, cited.pageNumber.intValue());
            var material = course.material(cited.materialId);
            onView(withText(R.string.view_source)).perform(scrollTo(), click());
            awaitText(app.getString(R.string.reader_page_indicator, 32, material.pageCount));
            awaitRenderedPage(app.getString(R.string.page_format, 32, material.pageCount));
            shot("aip304-gradient-page-32");
            Espresso.pressBack();
            awaitText(gradient.explanation);
            Espresso.pressBack();
            awaitText(logistic.explanation);
        }
    }

    private void awaitRenderedPage(String description) {
        onView(withId(R.id.pdf_view)).perform(new ViewAction() {
            public Matcher<View> getConstraints() { return isDisplayed(); }
            public String getDescription() { return "wait for the cited page bitmap"; }
            public void perform(UiController ui, View list) {
                long deadline = android.os.SystemClock.uptimeMillis() + 10000;
                while (android.os.SystemClock.uptimeMillis() < deadline) {
                    for (View child : androidx.test.espresso.util.TreeIterables.breadthFirstViewTraversal(list)) {
                        if (description.contentEquals(child.getContentDescription() == null ? "" : child.getContentDescription())) return;
                    }
                    ui.loopMainThreadForAtLeast(50);
                }
                throw new AssertionError("The cited PDF page did not render");
            }
        });
    }
    private void awaitDifferentPage(int total, int initial) {
        onView(withId(R.id.toolbar)).perform(new ViewAction() {
            public Matcher<View> getConstraints() { return isDisplayed(); }
            public String getDescription() { return "wait for a physical PDF page after scrolling"; }
            public void perform(UiController ui, View toolbar) {
                long deadline = android.os.SystemClock.uptimeMillis() + 5000;
                while (android.os.SystemClock.uptimeMillis() < deadline) {
                    View action = toolbar.findViewById(R.id.page_label);
                    if (action instanceof TextView label) {
                        String text = label.getText().toString();
                        if (text.endsWith("/ " + total) && Integer.parseInt(text.split(" / ")[0]) > initial) return;
                    }
                    ui.loopMainThreadForAtLeast(50);
                }
                throw new AssertionError("Physical page did not advance after vertical reading scroll");
            }
        });
    }
}
