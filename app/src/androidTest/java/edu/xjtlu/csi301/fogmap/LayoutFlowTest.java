package edu.xjtlu.csi301.fogmap;

import android.os.*;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.espresso.*;
import androidx.test.espresso.action.GeneralClickAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Tap;
import edu.xjtlu.csi301.fogmap.ui.MainActivity;
import edu.xjtlu.csi301.fogmap.ui.graph.GraphView;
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
    private ViewAction clickGraphPoint(float x,float y){
        return new GeneralClickAction(Tap.SINGLE, view->{
            int[] location=new int[2];
            view.getLocationOnScreen(location);
            float density=view.getResources().getDisplayMetrics().density;
            Bundle viewport=((GraphView)view).viewport();
            float zoom=viewport.getFloat("zoom");
            return new float[]{location[0]+(viewport.getFloat("x")+x*zoom)*density,
                    location[1]+(viewport.getFloat("y")+y*zoom)*density};
        },Press.FINGER,InputDevice.SOURCE_TOUCHSCREEN,0);
    }
    @Test public void lectureMapOpensNodesAndConnectionsAndSwitchesLecture()throws Exception{
        try(var activity=ActivityScenario.launch(MainActivity.class)){
            await("CAN201");
            FogMapApp app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
            var course=app.courses().get("can201");
            var third=course.lectures.stream().filter(lecture->lecture.lectureNumber==3).findFirst().orElseThrow();
            var fourth=course.lectures.stream().filter(lecture->lecture.lectureNumber==4).findFirst().orElseThrow();
            var last=course.lectures.get(course.lectures.size()-1);
            String thirdTitle=app.getString(R.string.lecture_format,third.lectureNumber,third.title);
            String fourthTitle=app.getString(R.string.lecture_format,fourth.lectureNumber,fourth.title);
            onView(withText(course.course.name)).perform(click());
            await(app.getString(R.string.course_info));
            onView(withId(R.id.lecture_map)).check(doesNotExist());
            onView(withText(R.string.enter_learning)).perform(scrollTo(),click());
            await(app.getString(R.string.course_knowledge_map));
            onView(withText(R.string.course_info)).check(doesNotExist());
            onView(withText(R.string.course_schedule)).check(doesNotExist());
            onView(withId(R.id.concept_map)).check(matches(isDisplayed()));
            shot("lecture-map");
            var firstConcept=course.node(course.course.overviewNodeIds.get(0));
            onView(withId(R.id.concept_map)).perform(scrollTo(),clickGraphPoint(55,29));
            onView(withText(firstConcept.explanation)).check(doesNotExist());
            onView(withText(app.getString(R.string.graph_open_focused, firstConcept.title))).check(matches(isDisplayed()));
            shot("concept-focus");
            onView(withId(R.id.concept_map)).perform(clickGraphPoint(55,29));
            onView(withText(firstConcept.explanation)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            Espresso.pressBack();
            onView(withContentDescription(R.string.fullscreen_concept_map)).perform(scrollTo(),click());
            assertToolbarTitle(app.getString(R.string.concept_map_scope, "CAN201"));
            activity.onActivity(a->org.junit.Assert.assertTrue(((GraphView)a.findViewById(R.id.fullscreen_graph_view)).viewport().getFloat("zoom")>=1f));
            shot("can201-full-knowledge");
            assertFullscreenGraphZoom(activity, app);
            float[] originalX = new float[1];
            activity.onActivity(a -> {
                GraphView graph = a.findViewById(R.id.fullscreen_graph_view);
                originalX[0] = graph.viewport().getFloat("x");
            });
            onView(withId(R.id.fullscreen_graph_view)).perform(swipeLeft());
            activity.onActivity(a -> {
                GraphView graph = a.findViewById(R.id.fullscreen_graph_view);
                org.junit.Assert.assertTrue(graph.viewport().getFloat("x") < originalX[0]);
            });
            onView(withId(R.id.graph_focus)).check(matches(withContentDescription(R.string.fit_full_map))).perform(click());
            awaitGraphZoom(R.id.fullscreen_graph_view,value->value<1);
            var edge = course.edges.stream().filter(candidate -> "reviewed".equals(candidate.verificationStatus)
                    && "reviewed".equals(course.node(candidate.fromNodeId).verificationStatus)
                    && "reviewed".equals(course.node(candidate.toNodeId).verificationStatus)).findFirst().orElseThrow();
            String endpoints = app.getString("related".equals(edge.type) ? R.string.graph_endpoints_related
                    : R.string.graph_endpoints_directed, course.node(edge.fromNodeId).title, course.node(edge.toNodeId).title);
            onView(withId(R.id.graph_connections)).perform(click());
            onData(is(endpoints)).perform(click());
            onView(withText(containsString(edge.reason))).check(matches(isDisplayed()));
            Espresso.pressBack();
            onView(withId(R.id.graph_list)).perform(click());
            onView(withText(R.string.browse_concepts)).check(matches(isDisplayed()));
            onView(withText(R.string.cancel)).check(matches(isDisplayed()));
            shot("graph-item-picker");
            var lastNode=course.nodes.stream().filter(node->node.lectureId.equals(last.id)).findFirst().orElseThrow();
            String item=app.getString(R.string.concept_with_lecture,
                    app.getString(R.string.lecture_number_only,last.lectureNumber),lastNode.title);
            onData(is(item)).perform(click());
            onView(allOf(withText(lastNode.explanation),not(withId(R.id.row_detail))))
                    .check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            var page=lastNode.sources.get(0);
            onView(withText(R.string.view_source)).perform(scrollTo(),click());
            await(app.getString(R.string.reader_page_indicator,page.pageNumber,course.material(page.materialId).pageCount));
            Espresso.pressBack();
            Espresso.pressBack();
            Espresso.pressBack();
            onView(withId(R.id.lecture_map)).perform(scrollTo()).check(matches(isDisplayed()));
            shot("lecture-map-lower");
            assertGraphZoom(activity,R.id.lecture_map);

            // Midpoint of the line between the L03 and L04 circles in the full lecture layout.
            onView(withId(R.id.lecture_map)).perform(scrollTo(),clickGraphPoint(351.11f,-50.39f));
            onView(withText(containsString("The API exposes the datagram behaviour described by UDP.")))
                    .check(matches(isDisplayed()));
            shot("lecture-connection");
            Espresso.pressBack();

            onView(withId(R.id.lecture_map)).perform(scrollTo(),clickGraphPoint(330.64f,-126.79f));
            onView(withText(app.getString(R.string.graph_open_focused, thirdTitle))).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            onView(withId(R.id.lecture_map)).perform(clickGraphPoint(330.64f,-126.79f));
            onView(allOf(withText(thirdTitle),not(withId(R.id.row_meta)))).check(matches(isDisplayed()));
            openActionBarOverflowOrOptionsMenu(InstrumentationRegistry.getInstrumentation().getTargetContext());
            onView(withText(R.string.switch_lecture_in_map)).perform(click());
            assertToolbarTitle(app.getString(R.string.lecture_switch_scope, "CAN201", 3));
            shot("lecture-switch");
            assertFullscreenGraphZoom(activity, app);
            onView(withId(R.id.fullscreen_graph_view)).perform(clickGraphPoint(371.58f,26));
            onView(withId(R.id.graph_open_focused)).check(matches(withText(app.getString(R.string.graph_open_focused, fourthTitle))));
            shot("lecture-focus-full");
            onView(withId(R.id.fullscreen_graph_view)).perform(clickGraphPoint(371.58f,26));
            onView(allOf(withText(fourthTitle),not(withId(R.id.row_meta)))).check(matches(isDisplayed()));
            Espresso.pressBack();
            onView(allOf(withText(thirdTitle),not(withId(R.id.row_meta)))).check(matches(isDisplayed()));
        }
    }
    @Test public void compactRelationOpensTargetAndReportsTheExactEdge() throws Exception {
        try (var activity = ActivityScenario.launch(MainActivity.class)) {
            await("CAN201");
            var app = (FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
            var course = app.courses().get("can201");
            var node = course.nodes.stream().filter(entry -> entry.title.equals("IPv4 subnets and interfaces")).findFirst().orElseThrow();
            var edge = course.edges.stream().filter(entry -> entry.fromNodeId.equals(node.id)
                    && course.node(entry.toNodeId).title.equals("DHCP host configuration")).findFirst().orElseThrow();
            var target = course.node(edge.toNodeId);
            activity.onActivity(screen -> screen.navigate(R.id.study, nodeArguments(course.course.id, node.lectureId, node.id)));
            await(node.explanation);
            var relationTitle = allOf(withText(target.title), withEffectiveVisibility(Visibility.VISIBLE));
            onView(relationTitle).perform(scrollTo());
            shot("compact-relation");
            onView(allOf(withContentDescription(R.string.relation_actions), hasSibling(hasDescendant(relationTitle))))
                    .perform(scrollTo(), click());
            onView(withText(R.string.report_connection)).perform(click());
            activity.onActivity(screen -> {
                var host = (androidx.navigation.fragment.NavHostFragment)screen.getSupportFragmentManager().findFragmentById(R.id.nav_host);
                org.junit.Assert.assertEquals(edge.id, host.getChildFragmentManager().getPrimaryNavigationFragment()
                        .requireArguments().getString("targetId"));
            });
            Espresso.pressBack();
            onView(relationTitle).perform(scrollTo(), click());
            await(target.explanation);
        }
    }

    private Bundle nodeArguments(String course, String lecture, String node) {
        Bundle args = new Bundle();
        args.putString("courseId", course);
        args.putString("lectureId", lecture);
        args.putString("nodeId", node);
        return args;
    }

    private void assertToolbarTitle(String title) {
        onView(allOf(withText(title), isDescendantOfA(withId(R.id.toolbar))))
                .check(matches(isDisplayed()));
    }

    private void assertFullscreenGraphZoom(ActivityScenario<MainActivity> activity, FogMapApp app) {
        float[] initial = new float[1];
        activity.onActivity(a -> {
            GraphView graph = a.findViewById(R.id.fullscreen_graph_view);
            initial[0] = graph.viewport().getFloat("zoom");
            performGraphAction(graph, app.getString(R.string.zoom_in));
        });
        awaitGraphZoom(R.id.fullscreen_graph_view,
                value -> Math.abs(value - Math.min(3.5, initial[0] * 1.35)) < .001);
        activity.onActivity(a -> performGraphAction(a.findViewById(R.id.fullscreen_graph_view),
                app.getString(R.string.zoom_out)));
        awaitGraphZoom(R.id.fullscreen_graph_view, value -> Math.abs(value - initial[0]) < .001);
    }

    private void performGraphAction(GraphView graph, String label) {
        var action = graph.createAccessibilityNodeInfo().getActionList().stream()
                .filter(item -> label.contentEquals(item.getLabel() == null ? "" : item.getLabel()))
                .findFirst().orElseThrow();
        org.junit.Assert.assertTrue(graph.performAccessibilityAction(action.getId(), null));
    }

    private void assertGraphZoom(ActivityScenario<MainActivity> activity,int id){
        onView(withId(id)).perform(scrollTo(),new ViewAction(){
            public Matcher<View> getConstraints(){return isAssignableFrom(GraphView.class);}
            public String getDescription(){return "pinch the embedded graph without zoom buttons";}
            public void perform(UiController ui,View view){
                GraphView graph=(GraphView)view;Bundle before=graph.viewport();
                float x=view.getWidth()/2f,y=view.getHeight()/2f,d=view.getResources().getDisplayMetrics().density;
                long down=SystemClock.uptimeMillis();
                MotionEvent.PointerProperties[] properties=new MotionEvent.PointerProperties[2];
                MotionEvent.PointerCoords[] points=new MotionEvent.PointerCoords[2];
                for(int i=0;i<2;i++){properties[i]=new MotionEvent.PointerProperties();properties[i].id=i;properties[i].toolType=MotionEvent.TOOL_TYPE_FINGER;points[i]=new MotionEvent.PointerCoords();points[i].y=y;points[i].pressure=1;points[i].size=1;}
                points[0].x=x-36*d;points[1].x=x+36*d;
                send(graph,down,MotionEvent.ACTION_DOWN,1,properties,points);
                send(graph,down,MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),2,properties,points);
                for(int step=1;step<=12;step++){ui.loopMainThreadForAtLeast(16);float span=(36+step*5)*d;points[0].x=x-span;points[1].x=x+span;send(graph,down,MotionEvent.ACTION_MOVE,2,properties,points);}
                send(graph,down,MotionEvent.ACTION_POINTER_UP|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),2,properties,points);
                send(graph,down,MotionEvent.ACTION_UP,1,properties,points);
                org.junit.Assert.assertTrue("Pinch must zoom the graph",graph.viewport().getFloat("zoom")>before.getFloat("zoom"));
                graph.viewport(before);
            }
            private void send(GraphView graph,long down,int action,int count,MotionEvent.PointerProperties[] properties,MotionEvent.PointerCoords[] points){
                MotionEvent event=MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,count,properties,points,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
                graph.dispatchTouchEvent(event);event.recycle();
            }
        });
        onView(withText(R.string.zoom_in)).check(doesNotExist());
        onView(withText(R.string.zoom_out)).check(doesNotExist());
    }
    private void awaitGraphZoom(int id,java.util.function.DoublePredicate ready){
        onView(withId(id)).perform(new ViewAction(){
            @Override public Matcher<View> getConstraints(){return isAssignableFrom(GraphView.class);}
            @Override public String getDescription(){return "wait for the graph zoom";}
            @Override public void perform(UiController ui,View view){
                GraphView graph=(GraphView)view;
                long deadline=SystemClock.uptimeMillis()+3000;
                while(SystemClock.uptimeMillis()<deadline){
                    if(ready.test(graph.viewport().getFloat("zoom")))return;
                    ui.loopMainThreadForAtLeast(16);
                }
                throw new AssertionError("Graph did not reach the expected zoom");
            }
        });
    }
    @Test public void courseLandingSeparatesInformationFromLearning()throws Exception{
        try(var activity=ActivityScenario.launch(MainActivity.class)){await("CAN201");onView(withText(R.string.course_intro)).check(doesNotExist());onView(withText(R.string.review_learning)).check(doesNotExist());shot("courses");
            onView(withId(R.id.account_avatar)).check(matches(withContentDescription(R.string.settings))).perform(click());
            onView(allOf(withText(R.string.settings),isDescendantOfA(withId(R.id.toolbar)))).check(matches(isDisplayed()));
            shot("account-avatar");
            onView(withId(R.id.account_avatar)).check(doesNotExist());
            Espresso.pressBack();
            await("CAN201");
            FogMapApp app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();var c=app.courses().get("can201");onView(withText(c.course.name)).perform(scrollTo(),click());await(app.getString(R.string.course_info));shot("course-info");
            onView(withText(R.string.academic_period)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            onView(withId(R.id.account_avatar)).check(doesNotExist());
            onView(withContentDescription(R.string.course_info)).perform(scrollTo(), click());
            onView(withText(R.string.materials_and_version)).perform(scrollTo(), click());
            onView(withText(containsString(c.course.courseVersionId))).check(matches(isDisplayed()));
            Espresso.pressBack();
            onView(withContentDescription(R.string.course_info)).perform(scrollTo(), click());
            onView(withText(R.string.discovery_course_intro)).check(doesNotExist());
            onView(withText("CAN201 · " + app.getString(R.string.reference))).check(doesNotExist());
            String date = app.getString(R.string.course_schedule_date_tile, 17, "Nov 2025");
            onView(withText(date)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            onView(withText(R.string.reference_schedule_notice)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            onView(withText(R.string.teaching_staff)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            onView(withText(R.string.view_course_schedule)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            onView(withContentDescription(R.string.course_schedule)).perform(scrollTo(),click());
            onView(withText(date)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            onView(withText(R.string.reference_schedule_notice)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            onView(withText(R.string.view_course_schedule)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            activity.recreate();
            await(app.getString(R.string.course_info));
            onView(withText(R.string.teaching_staff)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            onView(withText(R.string.view_course_schedule)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            onView(withContentDescription(R.string.course_schedule)).perform(scrollTo(),click());
            onView(withText(R.string.view_course_schedule)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            onView(withText(app.getString(R.string.lecture_format,c.lectures.get(0).lectureNumber,c.lectures.get(0).title))).check(doesNotExist());onView(withText(R.string.enter_learning)).perform(scrollTo());shot("course-info-bottom");onView(withText(R.string.enter_learning)).perform(click());await(app.getString(R.string.lecture_map_title));shot("course-graph");
        }
    }
    @Test public void courseLandingTipAppearsOnce() throws Exception {
        var context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        var preferences = context.getSharedPreferences("course-onboarding", android.content.Context.MODE_PRIVATE);
        boolean hadSeenTip = preferences.getBoolean("landingTipShown", false);
        preferences.edit().remove("landingTipShown").apply();
        try (var activity = ActivityScenario.launch(MainActivity.class)) {
            var app = (FogMapApp) context.getApplicationContext();
            await("CAN201");
            String courseName = app.courses().get("can201").course.name;
            onView(withText(courseName)).perform(click());
            onView(withText(R.string.course_landing_tip)).check(matches(isDisplayed()));
            shot("course-first-visit");
            onView(withText(R.string.course_tip_dismiss)).perform(click());
            onView(withText(R.string.course_landing_tip))
                    .check(matches(withEffectiveVisibility(Visibility.GONE)));
            Espresso.pressBack();
            onView(withText(courseName)).perform(click());
            onView(withText(R.string.course_landing_tip)).check(doesNotExist());
        } finally {
            if (hadSeenTip) preferences.edit().putBoolean("landingTipShown", true).apply();
            else preferences.edit().remove("landingTipShown").apply();
        }
    }

    @Test public void scheduleFiltersSurviveRotationAndReturnFromEvent()throws Exception{
        try(var activity=ActivityScenario.launch(MainActivity.class)){await("CAN201");activity.onActivity(a->a.navigate(R.id.schedule,null));FogMapApp app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();var c=app.courses().get("aip304");await(c.events.get(0).title);shot("schedule");
            java.time.LocalDate today = java.time.LocalDate.now(edu.xjtlu.csi301.fogmap.logic.schedule.SchedulePresentation.CALENDAR_ZONE);
            var dayHeading = java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM", java.util.Locale.ENGLISH);
            onView(withText(today.format(dayHeading))).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            onView(withText(R.string.calendar_no_events)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            onView(withContentDescription(R.string.calendar_next)).perform(click());
            java.time.LocalDate next = today.plusMonths(1);
            onView(withText(next.format(dayHeading))).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            var chosen = next.withDayOfMonth(next.getDayOfMonth() == 1 ? 2 : 1);
            var dayDescription = java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", java.util.Locale.ENGLISH);
            onView(withContentDescription(chosen.format(dayDescription))).perform(scrollTo(), click());
            onView(withText(chosen.format(dayHeading))).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            onView(withId(R.id.schedule_course_filter)).perform(scrollTo(),click());onData(allOf(is(instanceOf(String.class)),is("AIP304"))).perform(click());activity.recreate();onView(withId(R.id.schedule_course_filter)).check(matches(withSpinnerText("AIP304")));
            onView(withText(chosen.format(dayHeading))).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            onView(withContentDescription(R.string.all_categories)).perform(scrollTo(),click());
            onData(is(app.getString(R.string.filter_personal))).perform(click());shot("schedule-filtered");activity.onActivity(a->{var host=(androidx.navigation.fragment.NavHostFragment)a.getSupportFragmentManager().findFragmentById(R.id.nav_host);var f=host.getChildFragmentManager().getPrimaryNavigationFragment();org.junit.Assert.assertEquals("personal",new androidx.lifecycle.ViewModelProvider(f).get(edu.xjtlu.csi301.fogmap.ui.schedule.ScheduleViewModel.class).category());});onView(withText(c.events.get(0).title)).check(doesNotExist());
            onView(withContentDescription(R.string.all_categories)).perform(scrollTo(),click());
            onData(is(app.getString(R.string.filter_all_events))).perform(click());await(c.events.get(0).title);onView(withText(startsWith(app.getString(R.string.schedule_reference_dates)))).perform(scrollTo(),click());onView(withText(c.events.get(0).title)).perform(scrollTo(),click());await(app.getString(R.string.event_source_course));shot("event-detail");Espresso.pressBack();onView(withId(R.id.schedule_course_filter)).check(matches(withSpinnerText("AIP304")));
        }
    }

    @Test public void teachersKeepTheirOwnOfficeAndHours()throws Exception{
        try(var activity=ActivityScenario.launch(MainActivity.class)){await("CAN201");FogMapApp app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();var c=app.courses().get("can201");
            activity.onActivity(a->{Bundle b=new Bundle();b.putString("courseId",c.course.id);a.navigate(R.id.study,b);});await("Fei Cheng");
            onView(withContentDescription(R.string.course_info)).perform(scrollTo(),click());
            onView(withText("EE216")).perform(scrollTo()).check(matches(isDescendantOfA(allOf(isAssignableFrom(com.google.android.material.card.MaterialCardView.class),hasDescendant(withText("Fei Cheng"))))));shot("teacher-fei");
            onView(withText("SC554A")).perform(scrollTo()).check(matches(isDescendantOfA(allOf(isAssignableFrom(com.google.android.material.card.MaterialCardView.class),hasDescendant(withText("Gordon Boateng"))))));shot("teacher-gordon");
            onView(withText("Tuesday 14:00–15:00\nWednesday 14:00–15:00")).check(matches(isDescendantOfA(allOf(isAssignableFrom(com.google.android.material.card.MaterialCardView.class),hasDescendant(withText("Gordon Boateng"))))));
            onView(withContentDescription(R.string.course_info)).perform(scrollTo(),click());
            onView(withText("EE216")).check(matches(withEffectiveVisibility(Visibility.GONE)));
        }
    }
    @Test public void fullscreenKeepsViewportAndSupportsLectureAndNodeNavigation()throws Exception{
        try(var activity=ActivityScenario.launch(MainActivity.class)){await("CAN201");FogMapApp app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();var c=app.courses().get("can201");
            activity.onActivity(a->{Bundle b=new Bundle();b.putString("courseId",c.course.id);b.putString("mode","overview");a.navigate(R.id.study,b);});
            onView(withContentDescription(R.string.fullscreen_graph)).perform(scrollTo(),click());onView(withId(R.id.bottom_nav)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            activity.onActivity(a->{var graph=(edu.xjtlu.csi301.fogmap.ui.graph.GraphView)a.findViewById(R.id.fullscreen_graph_view);Bundle b=new Bundle();b.putFloat("zoom",1.6f);b.putFloat("x",42);b.putFloat("y",27);graph.viewport(b);});activity.recreate();
            assertToolbarTitle(app.getString(R.string.lecture_map_scope, "CAN201"));activity.onActivity(a->{var graph=(edu.xjtlu.csi301.fogmap.ui.graph.GraphView)a.findViewById(R.id.fullscreen_graph_view);org.junit.Assert.assertEquals(1.6f,graph.viewport().getFloat("zoom"),.001f);});shot("graph-fullscreen");
            onView(allOf(withContentDescription(R.string.back), isDescendantOfA(withId(R.id.toolbar)))).perform(click());onView(withId(R.id.bottom_nav)).check(matches(isDisplayed()));
            activity.onActivity(a->{var host=(androidx.navigation.fragment.NavHostFragment)a.getSupportFragmentManager().findFragmentById(R.id.nav_host);var f=host.getChildFragmentManager().getPrimaryNavigationFragment();var vm=new androidx.lifecycle.ViewModelProvider(f).get(edu.xjtlu.csi301.fogmap.ui.course.StudyViewModel.class);Bundle b=vm.state.get("viewport");org.junit.Assert.assertEquals(1.6f,b.getFloat("zoom"),.001f);});
            onView(withContentDescription(R.string.fullscreen_graph)).perform(scrollTo(),click());onView(withId(R.id.graph_list)).perform(click());onView(withText(app.getString(R.string.lecture_format,c.lectures.get(0).lectureNumber,c.lectures.get(0).title))).perform(click());
            onView(withContentDescription(R.string.fullscreen_graph)).perform(scrollTo(),click());assertToolbarTitle(app.getString(R.string.graph_detail_scope, "CAN201", c.lectures.get(0).title));shot("lecture-fullscreen");
            onView(withId(R.id.graph_list)).perform(click());onView(withText(c.nodes.get(0).title)).perform(click());await(app.getString(R.string.explanation));Espresso.pressBack();onView(withId(R.id.fullscreen_graph_view)).check(matches(isDisplayed()));Espresso.pressBack();onView(withId(R.id.bottom_nav)).check(matches(isDisplayed()));
        }
    }
}
