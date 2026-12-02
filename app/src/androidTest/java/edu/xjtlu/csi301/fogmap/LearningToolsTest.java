package edu.xjtlu.csi301.fogmap;

import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.*;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import edu.xjtlu.csi301.fogmap.data.model.PersonalDocument;
import edu.xjtlu.csi301.fogmap.data.remote.AccountSession;
import edu.xjtlu.csi301.fogmap.logic.publishing.Publication;
import edu.xjtlu.csi301.fogmap.ui.MainActivity;
import org.hamcrest.Matcher;
import org.junit.Assume;
import org.junit.Test;
import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static androidx.test.espresso.Espresso.*;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.*;
import static org.junit.Assert.*;

public final class LearningToolsTest {
    private final android.app.Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    private final FogMapApp app = (FogMapApp)instrumentation.getTargetContext().getApplicationContext();

    @Test public void bookmarkAndReviewLaterAreAvailableAtTheTopAndPersistIntoReview() throws Exception {
        AccountSession.Token account = signInToLocalBackend();
        try (var activity = ActivityScenario.launch(MainActivity.class)) {
            awaitVisible(withText(containsString("CAN201")));
            var course = app.courses().get("can201");
            var node = course.nodes.get(0);
            activity.onActivity(screen -> {
                Bundle args = new Bundle();
                args.putString("courseId", course.course.id);
                args.putString("lectureId", node.lectureId);
                args.putString("nodeId", node.id);
                screen.navigate(R.id.study, args);
            });
            awaitVisible(withId(R.id.study_bookmark));
            onView(withId(R.id.account_avatar)).check(doesNotExist());
            onView(withId(R.id.study_bookmark)).perform(click());
            awaitVisible(allOf(withId(R.id.study_bookmark), withContentDescription(R.string.remove_bookmark)));
            openActionBarOverflowOrOptionsMenu(instrumentation.getTargetContext());
            onView(withText(R.string.state_review)).perform(click());
            awaitLocalMark(account, node.id);
            shot("bookmark");

            onView(withId(R.id.personal)).perform(click());
            awaitVisible(withText(R.string.review_short));
            onView(withId(R.id.account_avatar)).check(matches(isDisplayed()));
            onView(withText(R.string.review_short)).perform(scrollTo(), click());
            awaitVisible(withText(containsString(app.getString(R.string.status_review_later))));
            onView(withId(R.id.account_avatar)).check(doesNotExist());
            onView(allOf(withId(R.id.row_title), withText(node.title))).perform(scrollTo(), click());
            awaitVisible(allOf(withId(R.id.study_bookmark), withContentDescription(R.string.remove_bookmark)));
            activity.onActivity(screen -> {
                Bundle landing = new Bundle();
                landing.putString("courseId", course.course.id);
                screen.navigate(R.id.study, landing);
            });
            String resume = app.getString(R.string.continue_course, node.title);
            awaitVisible(withText(resume));
            onView(withText(resume)).perform(scrollTo(), click());
            awaitVisible(allOf(withId(R.id.study_bookmark), withContentDescription(R.string.remove_bookmark)));
        } finally {
            instrumentation.runOnMainSync(() -> app.session().signOut());
        }
    }

    @Test public void communitySwipeAndToolbarRefreshReloadTheScopedFeed() throws Exception {
        AccountSession.Token account = signInToLocalBackend();
        try (var activity = ActivityScenario.launch(MainActivity.class)) {
            awaitVisible(withText(containsString("CAN201")));
            var course = app.courses().get("aip304");
            activity.onActivity(screen -> {
                Bundle args = new Bundle();
                args.putString("courseId", course.course.id);
                screen.navigate(R.id.community, args);
            });
            awaitVisible(withText(R.string.empty_community));
            onView(withId(R.id.account_avatar)).check(doesNotExist());
            onView(withContentDescription(R.string.refresh)).check(matches(isDisplayed()));
            onView(withText(R.string.refresh)).check(doesNotExist());
            shot("community-empty");

            String first = publishVisiblePost(account, course.course.id, course.course.courseVersionId);
            onView(withId(R.id.scroll)).perform(swipeDown());
            awaitVisible(withText(first));

            String second = publishVisiblePost(account, course.course.id, course.course.courseVersionId);
            onView(withContentDescription(R.string.refresh)).perform(click());
            awaitVisible(withText(second));
            onView(withId(R.id.community)).perform(click());
            awaitVisible(withId(R.id.account_avatar));
        } finally {
            instrumentation.runOnMainSync(() -> app.session().signOut());
        }
    }

    private String publishVisiblePost(AccountSession.Token account, String course, String version) throws Exception {
        PersonalDocument document = new PersonalDocument();
        document.ownerUid = account.uid();
        document.courseId = course;
        document.courseVersionId = version;
        document.title = "Disposable refresh test " + UUID.randomUUID().toString().substring(0, 8);
        document.overallExplanation = "Disposable content from the local Firebase emulator.";
        CompletableFuture<PersonalDocument> saved = new CompletableFuture<>();
        app.local().save(account, document, saved::complete, saved::completeExceptionally);
        var persisted = saved.get(10, TimeUnit.SECONDS);
        var request = new Publication.Request();
        request.postId = UUID.randomUUID().toString();
        request.documentId = persisted.id;
        request.snapshot = Publication.snapshot(persisted, Set.of(), true, "Local reviewer", "explanation",
                "reference", List.of(), request.postId, 0);
        CompletableFuture<String> published = new CompletableFuture<>();
        app.community().publish(account, request, published::complete, published::completeExceptionally);
        assertEquals("confirmed", published.get(15, TimeUnit.SECONDS));
        return document.title;
    }

    private AccountSession.Token signInToLocalBackend() throws Exception {
        Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("emulatorBackend")));
        String suffix = UUID.randomUUID().toString();
        String uid = Tasks.await(app.session().auth().createUserWithEmailAndPassword("tools-" + suffix + "@example.invalid",
                suffix + "Aa9!"), 20, TimeUnit.SECONDS).getUser().getUid();
        long deadline = SystemClock.elapsedRealtime() + 10_000;
        while (SystemClock.elapsedRealtime() < deadline) {
            AccountSession.Token account = app.session().token();
            if (uid.equals(account.uid())) return account;
            SystemClock.sleep(50);
        }
        throw new AssertionError("Local session did not become available");
    }

    private void awaitLocalMark(AccountSession.Token account, String id) throws Exception {
        long deadline = SystemClock.elapsedRealtime() + 8000;
        while (SystemClock.elapsedRealtime() < deadline) {
            CompletableFuture<Boolean> marked = new CompletableFuture<>();
            app.local().run(account, db -> {
                var row = db.dao().record("learningState", id);
                if (row == null) return false;
                var state = app.local().gson.fromJson(row.payload,
                        edu.xjtlu.csi301.fogmap.data.model.ScheduleData.LearningState.class);
                return state.bookmarked && "review_later".equals(state.status);
            }, marked::complete, marked::completeExceptionally);
            if (marked.get(4, TimeUnit.SECONDS)) return;
            SystemClock.sleep(50);
        }
        fail("Bookmark and review status were not both saved");
    }

    private void awaitVisible(Matcher<View> item) {
        onView(isRoot()).perform(new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isRoot(); }
            @Override public String getDescription() { return "wait for " + item; }
            @Override public void perform(UiController ui, View root) {
                long deadline = SystemClock.elapsedRealtime() + 15_000;
                while (SystemClock.elapsedRealtime() < deadline) {
                    for (View candidate : androidx.test.espresso.util.TreeIterables.breadthFirstViewTraversal(root)) {
                        if (item.matches(candidate) && isDisplayed().matches(candidate)) return;
                    }
                    ui.loopMainThreadForAtLeast(50);
                }
                throw new AssertionError("Did not see " + item);
            }
        });
    }

    private void shot(String label) throws Exception {
        var image = instrumentation.getUiAutomation().takeScreenshot();
        File dir = new File(app.getExternalFilesDir(null), "verification");
        dir.mkdirs();
        try (var output = new FileOutputStream(new File(dir, "learning-ui-" + label + ".png"))) {
            image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output);
        } finally { image.recycle(); }
    }
}
