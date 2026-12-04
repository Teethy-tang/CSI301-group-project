package edu.xjtlu.csi301.fogmap;

import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.hamcrest.Matcher;
import edu.xjtlu.csi301.fogmap.ui.MainActivity;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.*;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import edu.xjtlu.csi301.fogmap.data.remote.AccountSession;
import edu.xjtlu.csi301.fogmap.data.local.LocalRecord;
import edu.xjtlu.csi301.fogmap.data.model.PersonalDocument;
import edu.xjtlu.csi301.fogmap.data.model.ScheduleData.LearningState;
import edu.xjtlu.csi301.fogmap.logic.publishing.Publication;

@RunWith(AndroidJUnit4.class)
public class EmulatorAccountTest {
    private FogMapApp app;
    @Before public void explicitLocalBackendOnly(){Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("emulatorBackend")));app=(FogMapApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();}
    private AccountSession.Token session(String uid)throws Exception{CountDownLatch ready=new CountDownLatch(1);InstrumentationRegistry.getInstrumentation().runOnMainSync(()->app.session().state().observeForever(new androidx.lifecycle.Observer<AccountSession.Token>(){public void onChanged(AccountSession.Token t){if(Objects.equals(t.uid(),uid)){app.session().state().removeObserver(this);ready.countDown();}}}));assertTrue(ready.await(15,TimeUnit.SECONDS));return app.session().token();}
    private <T>T local(AccountSession.Token token,edu.xjtlu.csi301.fogmap.data.local.LocalRepository.Work<T> work)throws Exception{CompletableFuture<T> result=new CompletableFuture<>();app.local().run(token,work,result::complete,result::completeExceptionally);return result.get(15,TimeUnit.SECONDS);}
    @Test public void twoAuthenticatedAccountsHaveIndependentLocalDataAndPublishedCopies()throws Exception{
        String suffix=UUID.randomUUID().toString(),emailA="alice-"+suffix+"@example.invalid",emailB="bob-"+suffix+"@example.invalid",password=UUID.randomUUID()+"Aa9!";
        String alice=Tasks.await(app.session().auth().createUserWithEmailAndPassword(emailA,password),20,TimeUnit.SECONDS).getUser().getUid();var a=session(alice);assertTrue(local(a,db->db.dao().documents("can201")).isEmpty());
        PersonalDocument d=new PersonalDocument();d.ownerUid=alice;d.courseId="can201";d.courseVersionId="can201-2025-26-s1";d.title="Emulator test only";d.overallExplanation="Independently copied public text";
        CompletableFuture<PersonalDocument> saved=new CompletableFuture<>();app.local().save(a,d,saved::complete,saved::completeExceptionally);PersonalDocument original=saved.get(15,TimeUnit.SECONDS);
        Publication.Request request=new Publication.Request();request.postId=UUID.randomUUID().toString();request.documentId=original.id;request.snapshot=Publication.snapshot(original,Set.of(),true,"Test Alice","explanation","reference",List.of(),request.postId,0);
        CompletableFuture<String> publish=new CompletableFuture<>();app.community().publish(a,request,publish::complete,publish::completeExceptionally);assertEquals("confirmed",publish.get(20,TimeUnit.SECONDS));
        String bob=Tasks.await(app.session().auth().createUserWithEmailAndPassword(emailB,password),20,TimeUnit.SECONDS).getUser().getUid();var b=session(bob);assertTrue(local(b,db->db.dao().documents("can201")).isEmpty());
        AtomicBoolean staleWork=new AtomicBoolean();app.local().run(a,db->{staleWork.set(true);return true;},ignored->{},ignored->{});app.io().submit(()->{}).get(10,TimeUnit.SECONDS);assertFalse(staleWork.get());
        CompletableFuture<Publication.Post> read=new CompletableFuture<>();app.community().get(b,request.postId,read::complete,read::completeExceptionally);Publication.Post publicPost=read.get(20,TimeUnit.SECONDS);PersonalDocument copy=Publication.copy(publicPost,bob);assertNotEquals(original.id,copy.id);assertEquals(bob,copy.ownerUid);
        CompletableFuture<PersonalDocument> copied=new CompletableFuture<>();app.local().save(b,copy,copied::complete,copied::completeExceptionally);copied.get(15,TimeUnit.SECONDS);assertEquals(1,local(b,db->db.dao().documents("can201")).size());
        Tasks.await(app.session().auth().signInWithEmailAndPassword(emailA,password),20,TimeUnit.SECONDS);var a2=session(alice);assertNotEquals(a.generation(),a2.generation());assertEquals(original.id,local(a2,db->db.dao().documents("can201")).get(0).id);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->app.session().signOut());session(null);
    }
    @Test public void learnersCanCommentOnAPublishedNoteAndReplyToTheComment() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String password = suffix + "Aa9!";
        String firstEmail = "notes-a-" + suffix + "@example.invalid";
        String secondEmail = "notes-b-" + suffix + "@example.invalid";
        String title = "DNS cache question " + suffix;
        String note = "A DNS resolver can keep a response until its TTL expires.";
        String comment = "What happens when the cache entry expires?";
        String reply = "The resolver requests a fresh record.";

        try (var activity = ActivityScenario.launch(MainActivity.class)) {
            var author = createLearner(firstEmail, password);
            var original = new PersonalDocument();
            original.ownerUid = author.uid();
            original.courseId = "can201";
            original.courseVersionId = "can201-2025-26-s1";
            original.title = title;
            original.overallExplanation = note;
            var request = new Publication.Request();
            request.postId = UUID.randomUUID().toString();
            request.snapshot = Publication.snapshot(original, Set.of(), true, "Test author", "explanation",
                    "reference", List.of(), request.postId, 0);
            CompletableFuture<String> published = new CompletableFuture<>();
            app.community().publish(author, request, published::complete, published::completeExceptionally);
            assertEquals("confirmed", published.get(20, TimeUnit.SECONDS));

            createLearner(secondEmail, password);
            openCommunity(activity);
            awaitText(title);
            onView(withText(title)).perform(scrollTo(), click());
            awaitText(note);
            onView(withContentDescription(R.string.post_comment_add)).perform(scrollTo(), click());
            onView(withHint(R.string.post_comment_hint)).perform(scrollTo(), replaceText(comment), closeSoftKeyboard());
            onView(withText(R.string.post_comment_send)).perform(scrollTo(), click());
            awaitText(comment);

            var first = Tasks.await(app.session().auth().signInWithEmailAndPassword(firstEmail, password),
                    20, TimeUnit.SECONDS).getUser();
            session(first.getUid());
            openCommunity(activity);
            awaitText(title);
            onView(withText(title)).perform(scrollTo(), click());
            awaitText(comment);
            onView(withText(R.string.post_comment_reply)).perform(scrollTo(), click());
            onView(withHint(R.string.post_reply_hint)).perform(scrollTo(), replaceText(reply), closeSoftKeyboard());
            onView(withText(R.string.post_reply_send)).perform(scrollTo(), click());
            awaitText(reply);

            var reader = Tasks.await(app.session().auth().signInWithEmailAndPassword(secondEmail, password),
                    20, TimeUnit.SECONDS).getUser();
            session(reader.getUid());
            openCommunity(activity);
            awaitText(title);
            onView(withText(title)).perform(scrollTo(), click());
            awaitText(comment);
            onView(withText(R.string.post_replies_show)).perform(scrollTo(), click());
            awaitText(reply);
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> app.session().signOut());
            session(null);
        }
    }

    @Test public void savedMaterialsBecomeAShareableMapThatAnotherLearnerCanRemix() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String password = suffix + "Aa9!";
        String sourceEmail = "workspace-source-" + suffix + "@example.invalid";
        String mapEmail = "workspace-map-" + suffix + "@example.invalid";
        String noteTitle = "TTL example " + suffix;
        String mapTitle = "My DNS map " + suffix;
        String remixTitle = "DNS map with a student example " + suffix;
        String version = "can201-2025-26-s1";

        try (var activity = ActivityScenario.launch(MainActivity.class)) {
            var sourceAuthor = createLearner(sourceEmail, password);
            var note = new PersonalDocument();
            note.ownerUid = sourceAuthor.uid();
            note.courseId = "can201";
            note.courseVersionId = version;
            note.title = noteTitle;
            String sourceExplanation = "A cached DNS answer expires after its TTL.";
            note.overallExplanation = sourceExplanation;
            var original = new Publication.Request();
            original.postId = UUID.randomUUID().toString();
            original.snapshot = Publication.snapshot(note, Set.of(), true, "Test author",
                    "explanation", "reference", List.of(), original.postId, 0);
            CompletableFuture<String> posted = new CompletableFuture<>();
            app.community().publish(sourceAuthor, original, posted::complete, posted::completeExceptionally);
            assertEquals("confirmed", posted.get(20, TimeUnit.SECONDS));

            var mapAuthor = createLearner(mapEmail, password);
            for (String node : List.of("dns", "dns-cache")) {
                activity.onActivity(main -> {
                    Bundle args = new Bundle();
                    args.putString("courseId", "can201");
                    args.putString("lectureId", app.courses().get("can201").node(version + ":" + node).lectureId);
                    args.putString("nodeId", version + ":" + node);
                    main.navigate(R.id.study, args);
                });
                awaitMatch(withId(R.id.study_bookmark));
                onView(withId(R.id.study_bookmark)).perform(click());
                awaitMatch(allOf(withId(R.id.study_bookmark), withContentDescription(R.string.remove_bookmark)));
            }
            openCommunity(activity);
            awaitText(noteTitle);
            onView(withText(noteTitle)).perform(scrollTo(), click());
            awaitMatch(allOf(withContentDescription(R.string.bookmark), isEnabled()));
            if ("true".equals(InstrumentationRegistry.getArguments().getString("captureDesign"))) {
                VerificationScreenshot.save("community-post");
            }
            onView(withContentDescription(R.string.bookmark)).perform(scrollTo(), click());
            awaitMatch(withContentDescription(R.string.remove_bookmark));

            activity.onActivity(main -> {
                Bundle args = new Bundle();
                args.putString("courseId", "can201");
                main.navigate(R.id.personal, args);
            });
            onView(withText(R.string.saved_materials)).perform(click());
            awaitText(noteTitle);
            assertCardRadius(withText("Domain Name System"));
            assertCardRadius(withText(noteTitle));
            onView(withText(R.string.choose_map_materials)).perform(scrollTo(), click());
            awaitText(app.getString(R.string.map_material_hint));
            for (String material : List.of("Domain Name System", "DNS caching", noteTitle)) {
                onView(allOf(withText(material), isAssignableFrom(android.widget.CheckBox.class))).perform(scrollTo(), click());
            }
            onView(withText(R.string.create_map_from_saved)).perform(scrollTo(), click());
            awaitText(app.getString(R.string.map_reference_notes));
            onView(withText(R.string.map_reference_notes)).perform(scrollTo(), click());
            onView(withText(noteTitle)).perform(scrollTo(), click());
            awaitText(sourceExplanation);
            onView(withText(R.string.close)).inRoot(isDialog()).perform(click());
            onView(withContentDescription(R.string.edit_map)).perform(scrollTo(), click());
            onView(withText(R.string.map_reference_notes)).perform(scrollTo(), click());
            onView(withContentDescription(R.string.reference_note_tools)).perform(scrollTo(), click());
            onView(withText(R.string.start_node_from_note)).perform(click());
            onView(withHint(R.string.node_title)).inRoot(isDialog()).check(
                    androidx.test.espresso.assertion.ViewAssertions.matches(withText(noteTitle)));
            onView(withHint(R.string.node_title)).inRoot(isDialog()).perform(replaceText("TTL"));
            onView(withText(R.string.save)).inRoot(isDialog()).perform(click());
            onView(withText(R.string.map_details)).perform(scrollTo(), click());
            onView(withHint(R.string.title)).perform(scrollTo(), replaceText(mapTitle));
            shareOpenMap();

            Publication.Post map = confirmedPost(mapAuthor, mapTitle);
            assertEquals(3, map.payload.nodes.size());
            assertTrue(map.payload.nodes.stream().anyMatch(node -> "TTL".equals(node.title) && node.explanation.isEmpty()));
            assertEquals(1, map.payload.edges.size());
            assertEquals(Set.of(version + ":dns", version + ":dns-cache"), Set.copyOf(map.linkedNodeIds));
            assertEquals(1, local(mapAuthor, db -> db.dao().documents("can201").stream()
                    .map(row -> app.local().gson.fromJson(row.payload, PersonalDocument.class))
                    .filter(document -> document.title.equals(mapTitle)).findFirst().orElseThrow()).referenceNotes.size());
            assertFalse(Publication.GSON.toJson(map).contains(original.postId));

            var user = Tasks.await(app.session().auth().signInWithEmailAndPassword(sourceEmail, password),
                    20, TimeUnit.SECONDS).getUser();
            var remixer = session(user.getUid());
            openCommunity(activity);
            awaitText(mapTitle);
            onView(withText(mapTitle)).perform(scrollTo(), click());
            awaitText(app.getString(R.string.post_comments));
            onView(withContentDescription(R.string.post_comment_add)).perform(scrollTo(), click());
            onView(withHint(R.string.post_comment_hint)).perform(scrollTo(),
                    replaceText("I added a TTL example to my copy."));
            onView(withText(R.string.post_comment_send)).perform(scrollTo(), click());
            awaitText("I added a TTL example to my copy.");
            onView(withContentDescription(R.string.shared_note_actions)).perform(scrollTo(), click());
            onView(withText(R.string.copy_post)).perform(click());
            awaitText(app.getString(R.string.open_original_note));
            onView(withText(R.string.map_details)).perform(scrollTo(), click());
            onView(withHint(R.string.title)).perform(scrollTo(), replaceText(remixTitle));
            onView(withHint(R.string.overall)).perform(scrollTo(),
                    replaceText("For a TTL of 300 seconds, the answer can be cached for five minutes."));
            shareOpenMap();
            var remix = confirmedPost(remixer, remixTitle);
            assertEquals(map.id, remix.origin.sourceId);
            assertEquals(map.revision, remix.origin.sourceRevision);
            assertNotEquals(map.payload.nodes.get(0).id, remix.payload.nodes.get(0).id);
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> app.session().signOut());
            session(null);
        }
    }

    @Test public void privateConceptNoteStaysLocalUntilExplicitlyCopiedIntoSharingPreview() throws Exception {
        String suffix = UUID.randomUUID().toString();
        var account = createLearner("annotation-" + suffix + "@example.invalid", suffix + "Aa9!");
        String conceptId = "can201-2025-26-s1:dns";
        String note = "Private DNS question " + suffix.substring(0, 8);
        try (var activity = ActivityScenario.launch(MainActivity.class)) {
            awaitText("CAN201");
            activity.onActivity(screen -> {
                Bundle args = new Bundle();
                args.putString("courseId", "can201");
                args.putString("nodeId", conceptId);
                args.putString("lectureId", app.courses().get("can201").node(conceptId).lectureId);
                screen.navigate(R.id.study, args);
            });
            awaitText(app.getString(R.string.private_annotation));
            onView(withText(R.string.private_annotation)).perform(scrollTo(), click());
            waitForInDialog(allOf(withId(R.id.concept_note_input), isEnabled()));
            onView(withId(R.id.concept_note_input)).inRoot(isDialog()).perform(click());
            if ("true".equals(InstrumentationRegistry.getArguments().getString("captureDesign"))) {
                VerificationScreenshot.save("private-note-keyboard");
            }
            onView(withId(R.id.concept_note_input)).inRoot(isDialog()).perform(replaceText(note), closeSoftKeyboard());
            onView(withId(R.id.concept_note_input)).inRoot(isDialog())
                    .check(androidx.test.espresso.assertion.ViewAssertions.matches(withText(note)));
            var saveButton = allOf(withId(android.R.id.button1), isCompletelyDisplayed(), isEnabled());
            waitForInDialog(saveButton);
            onView(saveButton).inRoot(isDialog()).perform(click());
            onView(isRoot()).inRoot(not(isDialog()))
                    .perform(awaitView(allOf(withId(R.id.study_bookmark), withContentDescription(R.string.remove_bookmark))));
            onView(withId(R.id.study_bookmark)).perform(click());
            awaitMatch(allOf(withId(R.id.study_bookmark), withContentDescription(R.string.bookmark)));

            activity.onActivity(screen -> {
                Bundle args = new Bundle();
                args.putString("courseId", "can201");
                screen.navigate(R.id.personal, args);
            });
            awaitText(note);
            assertTrue(local(account, db -> db.dao().records("publication")).isEmpty());
            assertTrue(local(account, db -> db.dao().documents("can201")).isEmpty());

            local(account, db -> {
                var dao = db.dao();
                var saved = app.local().gson.fromJson(dao.record("learningState", conceptId).payload, LearningState.class);
                saved.status = "stuck";
                saved.bookmarked = true;
                dao.putRecord(new LocalRecord("learningState", conceptId, app.local().gson.toJson(saved)));
                var ordinary = new LearningState();
                ordinary.ownerUid = account.uid();
                ordinary.targetId = conceptId + "-cache";
                ordinary.courseVersionId = saved.courseVersionId;
                ordinary.bookmarked = true;
                dao.putRecord(new LocalRecord("learningState", ordinary.targetId, app.local().gson.toJson(ordinary)));
                dao.putRecord(new LocalRecord("bookmark", "old-post", "{}"));
                return true;
            });
            activity.onActivity(screen -> screen.navigate(R.id.settings, new Bundle()));
            onView(withText(R.string.clear_feature)).perform(scrollTo(), click());
            onView(withText(R.string.clear_marks)).inRoot(isDialog()).perform(click());
            onView(withText(R.string.clear_marks_body)).inRoot(isDialog())
                    .check(androidx.test.espresso.assertion.ViewAssertions.matches(isDisplayed()));
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
            local(account, db -> {
                var dao = db.dao();
                assertNull(dao.record("learningState", conceptId + "-cache"));
                assertNull(dao.record("bookmark", "old-post"));
                var saved = app.local().gson.fromJson(dao.record("learningState", conceptId).payload, LearningState.class);
                assertEquals(note, saved.annotation);
                assertEquals("none", saved.status);
                assertFalse(saved.bookmarked);
                return true;
            });
            androidx.test.espresso.Espresso.pressBack();
            awaitText(note);
            onView(withContentDescription(R.string.edit_annotation)).perform(scrollTo(), click());
            waitForInDialog(allOf(withId(R.id.concept_note_input), isEnabled()));
            onView(withId(R.id.concept_note_input)).inRoot(isDialog())
                    .check(androidx.test.espresso.assertion.ViewAssertions.matches(withText(note)));
            onView(withText(R.string.annotation_share)).inRoot(isDialog()).perform(click());
            onView(withText(R.string.preview)).inRoot(isDialog()).perform(click());
            awaitText(app.getString(R.string.publication_scope));
            onView(allOf(withText(R.string.preview), isAssignableFrom(android.widget.Button.class)))
                    .perform(scrollTo(), click());
            awaitText(app.getString(R.string.public_notice));
            awaitText(note);
            var requests = local(account, db -> db.dao().records("publication"));
            assertEquals(1, requests.size());
            String draftButton = app.getString(R.string.review_unpublished_note, app.courses().get("can201").node(conceptId).title);
            activity.onActivity(screen -> {
                Bundle args = new Bundle();
                args.putString("courseId", "can201");
                args.putBoolean("mine", true);
                screen.navigate(R.id.community, args);
            });
            awaitText(draftButton);
            onView(withText(draftButton)).perform(scrollTo(), click());
            awaitText(app.getString(R.string.public_notice));
            awaitText(note);
            var draft = local(account, db -> db.dao().record("publication", requests.get(0).id));
            assertEquals("prepared", Publication.GSON.fromJson(draft.payload, Publication.Request.class).status);
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> app.session().signOut());
            session(null);
        }
    }

    @Test public void publicGraphOffersListNavigationWithoutEditing() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String password = suffix + "Aa9!";
        var author = createLearner("visual-author-" + suffix + "@example.invalid", password);
        var document = new PersonalDocument();
        document.ownerUid = author.uid();
        document.courseId = "can201";
        document.courseVersionId = "can201-2025-26-s1";
        document.title = "How DNS cache expiry works";
        document.overallExplanation = "A resolver can reuse a cached answer until its time to live expires.";
        var entry = new PersonalDocument.Node();
        entry.title = "Cached answer";
        entry.explanation = "The resolver keeps a recent result.";
        var expiry = new PersonalDocument.Node();
        expiry.title = "TTL expiry";
        expiry.explanation = "After expiry the resolver requests a fresh answer.";
        expiry.position = new PersonalDocument.Position(100, 96);
        document.nodes.addAll(List.of(entry, expiry));
        var edge = new PersonalDocument.Edge();
        edge.fromNodeId = entry.id;
        edge.toNodeId = expiry.id;
        edge.type = "prerequisite";
        edge.reason = "An answer must first be cached before its TTL can expire.";
        document.edges.add(edge);

        var request = new Publication.Request();
        request.postId = UUID.randomUUID().toString();
        request.snapshot = Publication.snapshot(document, Set.of(entry.id, expiry.id), true, "Sample learner",
                "explanation", "reference", List.of(), request.postId, 0);
        var published = new CompletableFuture<String>();
        app.community().publish(author, request, published::complete, published::completeExceptionally);
        assertEquals("confirmed", published.get(20, TimeUnit.SECONDS));
        createLearner("visual-reader-" + suffix + "@example.invalid", password);

        try (var activity = ActivityScenario.launch(MainActivity.class)) {
            awaitText("CAN201");
            activity.onActivity(screen -> {
                var args = new Bundle();
                args.putString("courseId", document.courseId);
                args.putString("postId", request.postId);
                // Resolve the destination against the installed APK for baseline comparison.
                int community = screen.getResources().getIdentifier("community", "id", screen.getPackageName());
                screen.navigate(community, args);
            });
            awaitText(document.overallExplanation);
            if ("true".equals(InstrumentationRegistry.getArguments().getString("captureDesign"))) {
                VerificationScreenshot.save("public-graph-post");
            }
            // The baseline comparison captures the same content before list navigation was added.
            if ("true".equals(InstrumentationRegistry.getArguments().getString("captureBaseline"))) return;
            onView(withContentDescription(R.string.edit_map))
                    .check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
            onView(withContentDescription(R.string.graph_items)).perform(scrollTo(), click());
            onView(withText(expiry.title)).inRoot(isDialog()).perform(click());
            onView(withText(expiry.explanation)).inRoot(isDialog())
                    .check(androidx.test.espresso.assertion.ViewAssertions.matches(isDisplayed()));
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> app.session().signOut());
            session(null);
        }
    }

    @Test public void restoredUpdateKeepsItsPostIdAndConfirmationKeepsSharedNotesUsable() throws Exception {
        String suffix = UUID.randomUUID().toString();
        var account = createLearner("update-" + suffix + "@example.invalid", suffix + "Aa9!");
        String title = "Saved update " + suffix.substring(0, 8);
        var document = new PersonalDocument();
        document.ownerUid = account.uid();
        document.courseId = "can201";
        document.courseVersionId = "can201-2025-26-s1";
        document.title = title;
        document.overallExplanation = "Explanation to exclude from the next revision";
        var node = new PersonalDocument.Node();
        node.title = "A selected concept";
        document.nodes.add(node);
        CompletableFuture<PersonalDocument> saved = new CompletableFuture<>();
        app.local().save(account, document, saved::complete, saved::completeExceptionally);
        var original = saved.get(15, TimeUnit.SECONDS);

        try (var activity = ActivityScenario.launch(MainActivity.class)) {
            var request = new Publication.Request();
            request.documentId = original.id;
            request.postId = UUID.randomUUID().toString();
            request.snapshot = Publication.snapshot(original, Set.of(node.id), true, "Test author",
                    "explanation", "reference", List.of(), request.postId, 0);
            CompletableFuture<String> published = new CompletableFuture<>();
            app.community().publish(account, request, published::complete, published::completeExceptionally);
            assertEquals("confirmed", published.get(20, TimeUnit.SECONDS));
            request.status = "confirmed";
            local(account, db -> {
                db.dao().putRecord(new LocalRecord("publication", request.postId, Publication.GSON.toJson(request)));
                return true;
            });

            awaitText("CAN201");
            activity.onActivity(screen -> {
                Bundle args = new Bundle();
                args.putString("courseId", original.courseId);
                args.putString("postId", request.postId);
                screen.navigate(R.id.community, args);
            });
            awaitText(title);
            onView(withContentDescription(R.string.shared_note_actions)).perform(scrollTo(), click());
            onView(withText(R.string.update_post)).perform(click());
            awaitText(app.getString(R.string.publication_scope));
            onView(withText(R.string.include_overall)).perform(scrollTo(), click());
            onView(allOf(withText(R.string.preview), isAssignableFrom(android.widget.Button.class)))
                    .perform(scrollTo(), click());
            awaitText(app.getString(R.string.public_notice));

            openMySharedNotes(activity);
            String review = app.getString(R.string.review_unpublished_note, title);
            awaitText(review);
            onView(withText(review)).perform(scrollTo(), click());
            awaitText(app.getString(R.string.public_notice));
            onView(withText(R.string.edit_publication_selection)).perform(scrollTo(), click());
            awaitText(app.getString(R.string.publication_scope));
            onView(withText(R.string.include_overall))
                    .check(androidx.test.espresso.assertion.ViewAssertions.matches(isNotChecked()));
            onView(allOf(withText(node.title), isAssignableFrom(android.widget.CheckBox.class)))
                    .check(androidx.test.espresso.assertion.ViewAssertions.matches(isChecked()));
            onView(allOf(withText(R.string.preview), isAssignableFrom(android.widget.Button.class)))
                    .perform(scrollTo(), click());
            awaitText(app.getString(R.string.public_notice));
            onView(withText(R.string.publish)).perform(scrollTo(), click());
            awaitText(app.getString(R.string.publication_confirmed));

            CompletableFuture<Publication.Post> uploaded = new CompletableFuture<>();
            app.community().get(account, request.postId, uploaded::complete, uploaded::completeExceptionally);
            var current = uploaded.get(20, TimeUnit.SECONDS);
            assertEquals(2, current.revision);
            assertEquals("", current.payload.overallExplanation);
            assertEquals(1, current.payload.nodes.size());
            local(account, db -> {
                var records = db.dao().records("publication");
                assertEquals(1, records.size());
                var confirmed = Publication.GSON.fromJson(records.get(0).payload, Publication.Request.class);
                assertEquals(request.postId, confirmed.postId);
                assertEquals(original.id, confirmed.documentId);
                confirmed.status = "unknown";
                db.dao().putRecord(new LocalRecord("publication", confirmed.postId, Publication.GSON.toJson(confirmed)));
                return true;
            });

            openMySharedNotes(activity);
            String recheck = app.getString(R.string.recheck_submitted_note, title);
            awaitText(recheck);
            onView(withText(recheck)).perform(scrollTo(), click());
            awaitMatch(allOf(isRoot(), hasDescendant(withText(title)), not(hasDescendant(withText(recheck)))));
            onView(withContentDescription(R.string.refresh)).perform(click());
            awaitText(title);
            local(account, db -> {
                var checked = db.dao().record("publication", request.postId);
                assertEquals("confirmed", Publication.GSON.fromJson(checked.payload, Publication.Request.class).status);
                return true;
            });
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> app.session().signOut());
            session(null);
        }
    }

    private void openMySharedNotes(ActivityScenario<MainActivity> activity) {
        activity.onActivity(screen -> {
            Bundle args = new Bundle();
            args.putString("courseId", "can201");
            args.putBoolean("mine", true);
            screen.navigate(R.id.community, args);
        });
    }

    private void shareOpenMap() {
        onView(withContentDescription(androidx.appcompat.R.string.abc_action_menu_overflow_description)).perform(click());
        onView(withText(R.string.share_map_community)).perform(click());
        awaitText(app.getString(R.string.publication_scope));
        onView(allOf(withText(R.string.preview), isAssignableFrom(android.widget.Button.class))).perform(scrollTo(), click());
        awaitText(app.getString(R.string.public_notice));
        onView(withText(R.string.publish)).perform(scrollTo(), click());
        awaitText(app.getString(R.string.open_shared_map));
    }

    private Publication.Post confirmedPost(AccountSession.Token account, String title) throws Exception {
        return local(account, db -> db.dao().records("publication").stream().map(row ->
                        Publication.GSON.fromJson(row.payload, Publication.Request.class))
                .filter(request -> "confirmed".equals(request.status))
                .map(request -> Publication.GSON.fromJson(request.snapshot, Publication.Post.class))
                .filter(post -> title.equals(post.title)).findFirst().orElseThrow());
    }

    private AccountSession.Token createLearner(String email, String password) throws Exception {
        var user = Tasks.await(app.session().auth().createUserWithEmailAndPassword(email, password),
                20, TimeUnit.SECONDS).getUser();
        return session(user.getUid());
    }

    private void openCommunity(ActivityScenario<MainActivity> activity) {
        activity.onActivity(main -> {
            Bundle args = new Bundle();
            args.putString("courseId", "can201");
            main.navigate(R.id.community, args);
        });
    }

    private void assertCardRadius(Matcher<View> title) {
        onView(allOf(isAssignableFrom(com.google.android.material.card.MaterialCardView.class), hasDescendant(title)))
                .check((view, missing) -> {
                    if (missing != null) throw missing;
                    var card = (com.google.android.material.card.MaterialCardView) view;
                    assertEquals(app.getResources().getDimension(R.dimen.fogmap_corner_radius), card.getRadius(), 0.1f);
                });
    }

    private void awaitText(String value) {
        awaitMatch(withText(value));
    }

    private void waitForInDialog(Matcher<View> matcher) {
        onView(isRoot()).inRoot(isDialog()).perform(awaitView(matcher));
    }

    private void awaitMatch(Matcher<View> matcher) {
        onView(isRoot()).perform(awaitView(matcher));
    }

    private ViewAction awaitView(Matcher<View> matcher) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isRoot(); }
            @Override public String getDescription() { return "wait for " + matcher; }
            @Override public void perform(UiController ui, View root) {
                long end = SystemClock.uptimeMillis() + 15_000;
                while (SystemClock.uptimeMillis() < end) {
                    for (View view : androidx.test.espresso.util.TreeIterables.breadthFirstViewTraversal(root)) {
                        if (matcher.matches(view)) return;
                    }
                    ui.loopMainThreadForAtLeast(50);
                }
                fail("View did not appear: " + matcher);
            }
        };
    }

}
