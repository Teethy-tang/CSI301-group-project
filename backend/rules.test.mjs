import { readFile } from 'node:fs/promises';
import assert from 'node:assert/strict';
import { before, beforeEach, after, test } from 'node:test';
import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { doc, setDoc, getDoc, updateDoc, deleteDoc, getDocs, collection, query, where, orderBy, limit, serverTimestamp } from 'firebase/firestore';

let env;
before(async()=>{env=await initializeTestEnvironment({projectId:'demo-fogmap',firestore:{host:'127.0.0.1',port:8080,rules:await readFile(new URL('./firestore.rules',import.meta.url),'utf8')}});});
beforeEach(async()=>env.clearFirestore());
after(async()=>env?.cleanup());
const db=(uid,claims={})=>uid?env.authenticatedContext(uid,claims).firestore():env.unauthenticatedContext().firestore();
function post(id='p',uid='alice'){return {id,authorUid:uid,authorDisplayName:'Test learner',courseId:'can201',courseVersionId:'can201-2025-26-s1',title:'Rule test only',category:'explanation',linkedLectureIds:[],linkedNodeIds:[],payload:{overallExplanation:'Selected public explanation',nodes:[],edges:[]},revision:1,schemaVersion:1,datasetKind:'reference',publicationStatus:'published',moderationStatus:'visible',createdAt:serverTimestamp(),updatedAt:serverTimestamp()};}
const publish=()=>setDoc(doc(db('alice'),'posts/p'),post());
test('visitor cannot publish or read posts; public course sources are readable',async()=>{await publish();await assertFails(getDoc(doc(db(),'posts/p')));await assertFails(setDoc(doc(db(),'posts/guest'),post('guest')));await assertSucceeds(getDocs(collection(db(),'courseEvents')));});
test('author publishes; another authenticated account reads public content',async()=>{await assertSucceeds(publish());await assertSucceeds(getDoc(doc(db('bob'),'posts/p')));await assertSucceeds(getDocs(query(collection(db('bob'),'posts'),where('publicationStatus','==','published'),where('moderationStatus','==','visible'))));await assertFails(getDocs(collection(db('bob'),'posts')));});
test('author spoofing and private top-level fields are refused',async()=>{await assertFails(setDoc(doc(db('bob'),'posts/p'),post()));await assertFails(setDoc(doc(db('alice'),'posts/p'),{...post(),privateNotes:'must never upload'}));});
test('another account cannot modify or withdraw another author’s post',async()=>{await publish();await assertFails(updateDoc(doc(db('bob'),'posts/p'),{title:'overwrite',revision:2,updatedAt:serverTimestamp()}));await assertFails(updateDoc(doc(db('bob'),'posts/p'),{publicationStatus:'withdrawn',revision:2,updatedAt:serverTimestamp()}));});
test('author revision advances exactly once and cannot move the post between course versions',async()=>{await publish();await assertSucceeds(updateDoc(doc(db('alice'),'posts/p'),{title:'Updated',revision:2,updatedAt:serverTimestamp()}));await assertFails(updateDoc(doc(db('alice'),'posts/p'),{title:'stale',revision:2,updatedAt:serverTimestamp()}));await assertFails(updateDoc(doc(db('alice'),'posts/p'),{courseVersionId:'other',revision:3,updatedAt:serverTimestamp()}));});
test('withdrawal hides content from others while the author retains access',async()=>{await publish();await assertSucceeds(updateDoc(doc(db('alice'),'posts/p'),{publicationStatus:'withdrawn',revision:2,updatedAt:serverTimestamp()}));await assertFails(getDoc(doc(db('bob'),'posts/p')));await assertSucceeds(getDoc(doc(db('alice'),'posts/p')));await assertFails(deleteDoc(doc(db('alice'),'posts/p')));});
test('maintainer hides post; author cannot undo moderation even when editing',async()=>{await publish();await assertSucceeds(updateDoc(doc(db('mod',{maintainer:true}),'posts/p'),{moderationStatus:'hidden',updatedAt:serverTimestamp()}));await assertFails(getDoc(doc(db('bob'),'posts/p')));await assertFails(updateDoc(doc(db('alice'),'posts/p'),{moderationStatus:'visible',revision:2,updatedAt:serverTimestamp()}));await assertSucceeds(updateDoc(doc(db('alice'),'posts/p'),{title:'Author update while hidden',revision:2,updatedAt:serverTimestamp()}));});
test('public payload rejects unknown sections and excessive array sizes',async()=>{await assertFails(setDoc(doc(db('alice'),'posts/p'),{...post(),payload:{...post().payload,learningState:'private'}}));await assertFails(setDoc(doc(db('alice'),'posts/p'),{...post(),payload:{...post().payload,nodes:Array(101).fill({})}}));});
test('new IDs can be checked to reconcile an unknown send result',async()=>{await assertSucceeds(getDoc(doc(db('alice'),'posts/new')));await assertSucceeds(getDoc(doc(db('alice'),'feedbackTickets/new')));});
test('tickets are private to reporter and maintainer; reporter cannot resolve',async()=>{const ticket={id:'t',reporterUid:'alice',targetKind:'preset_node',targetId:'dns',courseVersionId:'can201-2025-26-s1',reason:'Check this physical page',status:'open',resolution:null,createdAt:serverTimestamp(),updatedAt:serverTimestamp()};await assertSucceeds(setDoc(doc(db('alice'),'feedbackTickets/t'),ticket));await assertFails(getDoc(doc(db('bob'),'feedbackTickets/t')));await assertSucceeds(getDoc(doc(db('mod',{maintainer:true}),'feedbackTickets/t')));await assertFails(updateDoc(doc(db('alice'),'feedbackTickets/t'),{status:'resolved',updatedAt:serverTimestamp()}));await assertSucceeds(updateDoc(doc(db('mod',{maintainer:true}),'feedbackTickets/t'),{status:'resolved',resolution:'Updated content bundle',updatedAt:serverTimestamp()}));});
test('normal users cannot write course sources or arbitrary private collections',async()=>{await assertFails(setDoc(doc(db('alice'),'courseEvents/e'),{title:'Fake exam'}));await assertFails(setDoc(doc(db('alice'),'users/alice'),{notes:'private'}));});

test('public profiles allow only owner nickname and preset avatar',async()=>{const ref=doc(db('alice'),'profiles/alice');await assertSucceeds(setDoc(ref,{displayName:'Alice',avatarId:'owl',updatedAt:serverTimestamp()}));await assertSucceeds(getDoc(doc(db('bob'),'profiles/alice')));await assertFails(getDoc(doc(db(),'profiles/alice')));await assertFails(setDoc(doc(db('bob'),'profiles/alice'),{displayName:'Bob',avatarId:'fox',updatedAt:serverTimestamp()}));await assertFails(updateDoc(ref,{avatarId:'https://example.com/avatar.png',updatedAt:serverTimestamp()}));await assertFails(updateDoc(ref,{email:'private@example.com',updatedAt:serverTimestamp()}));});

const discussion = 'discussionCourses/can201-2025-26-s1/topics';
const topicFields = (authorUid = 'alice') => ({
  title: 'How does DNS caching work?', body: 'What happens after the TTL expires?',
  authorUid, authorName: 'Test learner', status: 'visible', createdAt: serverTimestamp()
});
const replyFields = (authorUid = 'bob') => ({
  body: 'The resolver can fetch a fresh record.', authorUid, authorName: 'Test learner',
  status: 'visible', createdAt: serverTimestamp()
});
const addTopic = () => setDoc(doc(db('alice'), discussion, 'dns'), topicFields());
const replies = discussion + '/dns/replies';
const visiblePage = (database, path) => query(collection(database, path),
    where('status', '==', 'visible'), orderBy('createdAt', 'desc'), limit(20));

test('two signed-in learners can create and read a discussion and its replies', async () => {
  await assertSucceeds(addTopic());
  await assertSucceeds(getDocs(visiblePage(db('bob'), discussion)));
  const reply = doc(db('bob'), replies, 'first');
  await assertSucceeds(getDoc(reply)); // reconcile a request ID before its first send
  await assertSucceeds(setDoc(reply, replyFields()));
  await assertSucceeds(getDocs(visiblePage(db('alice'), replies)));
  await assertFails(getDocs(visiblePage(db(), discussion)));
  await assertFails(getDocs(visiblePage(db(), replies)));
  await assertFails(getDocs(collection(db('alice'), discussion)));
  await assertFails(getDocs(query(collection(db('alice'), replies), where('status', '==', 'visible'), limit(21))));
});

test('discussion rejects author impersonation, empty messages and data outside the public fields', async () => {
  await assertSucceeds(addTopic());
  const target = doc(db('bob'), replies, 'bad');
  await assertFails(setDoc(target, replyFields('alice')));
  await assertFails(setDoc(target, {...replyFields(), body: '  '}));
  await assertFails(setDoc(target, {...replyFields(), body: 'a'.repeat(4001)}));
  await assertFails(setDoc(target, {...replyFields(), email: 'private@example.test'}));
  await assertFails(setDoc(doc(db('bob'), discussion, 'spoof'), topicFields()));
  await assertFails(setDoc(doc(db('bob'), discussion, 'missing', 'replies', 'r'), replyFields()));
});

test('authors can withdraw, moderators can hide, and withdrawn threads block replies', async () => {
  await addTopic();
  await setDoc(doc(db('bob'), replies, 'first'), replyFields());
  await assertFails(updateDoc(doc(db('alice'), replies, 'first'), {status:'withdrawn'}));
  await assertSucceeds(updateDoc(doc(db('bob'), replies, 'first'), {status:'withdrawn'}));
  await assertFails(getDoc(doc(db('alice'), replies, 'first')));
  const mod = db('mod', {maintainer:true});
  await assertSucceeds(updateDoc(doc(mod, discussion, 'dns'), {status:'hidden'}));
  await assertFails(getDocs(visiblePage(db('bob'), replies)));
  await assertFails(setDoc(doc(db('bob'), replies, 'new'), replyFields()));
  await assertFails(updateDoc(doc(db('alice'), discussion, 'dns'), {status:'visible'}));
  await assertSucceeds(updateDoc(doc(db('alice'), discussion, 'dns'), {status:'withdrawn'}));
  await assertFails(updateDoc(doc(mod, discussion, 'dns'), {status:'visible'}));
});

test('a reported discussion stays private to its reporter and moderators', async () => {
  await addTopic();
  const report = {id:'topic-report',reporterUid:'bob',targetKind:'discussion_topic',targetId:'dns',
    courseVersionId:'can201-2025-26-s1',reason:'Please review this topic',status:'open',resolution:null,
    createdAt:serverTimestamp(),updatedAt:serverTimestamp()};
  await assertSucceeds(setDoc(doc(db('bob'),'feedbackTickets/topic-report'),report));
  await assertFails(getDoc(doc(db('alice'),'feedbackTickets/topic-report')));
  await assertSucceeds(getDoc(doc(db('mod',{maintainer:true}),'feedbackTickets/topic-report')));
});

const comments = 'posts/p/comments';
const commentReplies = comments + '/first/replies';

test('learners can comment on a shared note and reply to a particular comment', async () => {
  await publish();
  await setDoc(doc(db('alice'), 'posts', 'another'), post('another'));
  const comment = doc(db('bob'), comments, 'first');
  await assertSucceeds(getDoc(comment));
  await assertSucceeds(setDoc(comment, replyFields()));
  const reply = doc(db('alice'), commentReplies, 'answer');
  await assertSucceeds(getDoc(reply));
  await assertSucceeds(setDoc(reply, replyFields('alice')));
  const page = await assertSucceeds(getDocs(visiblePage(db('bob'), comments)));
  assert.equal(page.size, 1);
  const repliesPage = await assertSucceeds(getDocs(visiblePage(db('bob'), commentReplies)));
  assert.equal(repliesPage.size, 1);
  const otherPost = await assertSucceeds(getDocs(visiblePage(db('bob'), 'posts/another/comments')));
  assert.equal(otherPost.size, 0);
  await assertFails(getDocs(visiblePage(db(), comments)));
  await assertFails(getDocs(visiblePage(db(), commentReplies)));
  await assertFails(getDocs(collection(db('alice'), comments)));
  await assertFails(getDocs(query(collection(db('alice'), comments), where('status', '==', 'visible'), limit(21))));
});

test('comments and replies enforce identity, public fields and existing targets', async () => {
  await publish();
  const comment = doc(db('bob'), comments, 'first');
  await assertFails(setDoc(comment, replyFields('alice')));
  await assertFails(setDoc(comment, {...replyFields(), body: '  '}));
  await assertFails(setDoc(comment, {...replyFields(), body: 'a'.repeat(4001)}));
  await assertFails(setDoc(comment, {...replyFields(), email: 'private@example.test'}));
  await assertFails(setDoc(doc(db('bob'), 'posts/missing/comments/first'), replyFields()));
  await assertFails(setDoc(doc(db('bob'), commentReplies, 'missing-parent'), replyFields()));
  await setDoc(comment, replyFields());
  await assertFails(updateDoc(doc(db('alice'), comments, 'first'), {status:'withdrawn'}));
  await assertFails(updateDoc(comment, {body:'edited'}));
  await assertFails(setDoc(doc(db('bob'), commentReplies, 'impersonation'), replyFields('alice')));
});

test('hiding or withdrawing a note or comment blocks access to its replies', async () => {
  await publish();
  const comment = doc(db('bob'), comments, 'first');
  const reply = doc(db('alice'), commentReplies, 'answer');
  const mod = db('mod', {maintainer:true});
  await setDoc(comment, replyFields());
  await setDoc(reply, replyFields('alice'));
  await assertFails(updateDoc(doc(db('bob'), commentReplies, 'answer'), {status:'withdrawn'}));
  await assertSucceeds(updateDoc(doc(mod, comments, 'first'), {status:'hidden'}));
  await assertFails(getDoc(reply));
  await assertFails(getDocs(visiblePage(db('alice'), commentReplies)));
  await assertFails(setDoc(doc(db('alice'), commentReplies, 'new'), replyFields('alice')));
  await assertSucceeds(updateDoc(doc(mod, comments, 'first'), {status:'visible'}));
  await assertSucceeds(updateDoc(reply, {status:'withdrawn'}));
  await assertFails(getDoc(doc(db('bob'), commentReplies, 'answer')));
  await assertSucceeds(updateDoc(comment, {status:'withdrawn'}));
  await assertFails(updateDoc(doc(mod, comments, 'first'), {status:'visible'}));
  await assertSucceeds(updateDoc(doc(db('alice'), 'posts/p'), {publicationStatus:'withdrawn',revision:2,updatedAt:serverTimestamp()}));
  await assertFails(getDocs(visiblePage(db('alice'), comments)));
  await assertFails(setDoc(doc(db('alice'), comments, 'new'), replyFields('alice')));
});

test('comment reports stay private to the reporter and moderator', async () => {
  await publish();
  await setDoc(doc(db('bob'), comments, 'first'), replyFields());
  for (const [targetKind, targetId] of [['post_comment', 'p/first'], ['post_reply', 'p/first/answer']]) {
    const report = {id:targetKind,reporterUid:'bob',targetKind,targetId,courseVersionId:'can201-2025-26-s1',
      reason:'Please review this message',status:'open',resolution:null,createdAt:serverTimestamp(),updatedAt:serverTimestamp()};
    await assertSucceeds(setDoc(doc(db('bob'),'feedbackTickets',targetKind),report));
    await assertFails(getDoc(doc(db('alice'),'feedbackTickets',targetKind)));
    await assertSucceeds(getDoc(doc(db('mod',{maintainer:true}),'feedbackTickets',targetKind)));
  }
});
