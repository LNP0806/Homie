import { after, afterEach, before, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  collection, deleteDoc, doc, getDoc, getDocs, orderBy, query, setDoc, updateDoc, writeBatch,
} from 'firebase/firestore';
import { ALICE, BOB, CAROL, convDoc, convId, matchEntry, messageDoc, newEnv, requestDoc, seed } from './helpers.js';

let env;
before(async () => { env = await newEnv(); });
after(async () => { await env.cleanup(); });
afterEach(async () => { await env.clearFirestore(); });

const as = (uid) => env.authenticatedContext(uid).firestore();
const cid = convId(ALICE, BOB);
const base = [matchEntry(ALICE, BOB), [`conversations/${cid}`, convDoc(ALICE, BOB)]];

describe('match requests', () => {
  it('allows the sender to create a pending request', async () => {
    await assertSucceeds(setDoc(doc(as(ALICE), 'match_requests/r1'), requestDoc(ALICE, BOB)));
  });

  it('denies creating a request as another user or not pending', async () => {
    await assertFails(setDoc(doc(as(CAROL), 'match_requests/r1'), requestDoc(ALICE, BOB)));
    await assertFails(setDoc(doc(as(ALICE), 'match_requests/r1'), requestDoc(ALICE, BOB, 'accepted')));
    await assertFails(setDoc(doc(as(ALICE), 'match_requests/r1'), requestDoc(ALICE, ALICE)));
  });

  it('allows the sender to withdraw and denies the receiver doing so', async () => {
    await seed(env, [['match_requests/r1', requestDoc(ALICE, BOB)]]);
    await assertFails(updateDoc(doc(as(BOB), 'match_requests/r1'), { status: 'cancelled' }));
    await assertSucceeds(updateDoc(doc(as(ALICE), 'match_requests/r1'), { status: 'cancelled' }));
  });

  it('allows the receiver to accept or decline and denies the sender doing so', async () => {
    await seed(env, [['match_requests/r1', requestDoc(ALICE, BOB)], ['match_requests/r2', requestDoc(ALICE, BOB)]]);
    await assertFails(updateDoc(doc(as(ALICE), 'match_requests/r1'), { status: 'accepted' }));
    await assertSucceeds(updateDoc(doc(as(BOB), 'match_requests/r1'), { status: 'accepted' }));
    await assertSucceeds(updateDoc(doc(as(BOB), 'match_requests/r2'), { status: 'declined' }));
  });

  it('denies any change once the request is no longer pending', async () => {
    await seed(env, [['match_requests/r1', requestDoc(ALICE, BOB, 'declined')]]);
    await assertFails(updateDoc(doc(as(BOB), 'match_requests/r1'), { status: 'accepted' }));
    await assertFails(updateDoc(doc(as(ALICE), 'match_requests/r1'), { status: 'cancelled' }));
  });

  it('denies other status values and other field changes', async () => {
    await seed(env, [['match_requests/r1', requestDoc(ALICE, BOB)]]);
    await assertFails(updateDoc(doc(as(BOB), 'match_requests/r1'), { status: 'pending' }));
    await assertFails(updateDoc(doc(as(BOB), 'match_requests/r1'), { status: 'accepted', compatibilityScore: 1 }));
    await assertFails(updateDoc(doc(as(ALICE), 'match_requests/r1'), { message: 'edited' }));
  });

  it('allows only the two users to read, via get and filtered lists', async () => {
    await seed(env, [['match_requests/r1', requestDoc(ALICE, BOB)]]);
    await assertSucceeds(getDoc(doc(as(ALICE), 'match_requests/r1')));
    await assertSucceeds(getDoc(doc(as(BOB), 'match_requests/r1')));
    await assertFails(getDoc(doc(as(CAROL), 'match_requests/r1')));
    const { where } = await import('firebase/firestore');
    await assertSucceeds(getDocs(query(collection(as(BOB), 'match_requests'), where('toUserId', '==', BOB))));
    await assertSucceeds(getDocs(query(collection(as(ALICE), 'match_requests'), where('fromUserId', '==', ALICE))));
    await assertFails(getDocs(query(collection(as(CAROL), 'match_requests'), where('toUserId', '==', BOB))));
  });

  it('denies deleting a request', async () => {
    await seed(env, [['match_requests/r1', requestDoc(ALICE, BOB)]]);
    await assertFails(deleteDoc(doc(as(ALICE), 'match_requests/r1')));
  });
});

describe('conversations and messages', () => {
  it('allows participants to read the conversation and its messages, denies outsiders', async () => {
    await seed(env, [...base, [`conversations/${cid}/messages/m1`, messageDoc(cid, ALICE)]]);
    await assertSucceeds(getDoc(doc(as(BOB), `conversations/${cid}`)));
    await assertSucceeds(getDocs(query(collection(as(BOB), `conversations/${cid}/messages`), orderBy('createdAt'))));
    await assertFails(getDoc(doc(as(CAROL), `conversations/${cid}`)));
    await assertFails(getDocs(collection(as(CAROL), `conversations/${cid}/messages`)));
  });

  it('allows reading a conversation that does not exist yet', async () => {
    await assertSucceeds(getDoc(doc(as(ALICE), `conversations/${cid}`)));
  });

  it('allows a participant to send a message as themselves with the conversation preview', async () => {
    await seed(env, base);
    const db = as(ALICE);
    const batch = writeBatch(db);
    batch.set(doc(db, `conversations/${cid}/messages/m1`), messageDoc(cid, ALICE));
    batch.update(doc(db, `conversations/${cid}`), { lastMessage: 'Chào bạn', lastMessageTimestamp: 2 });
    await assertSucceeds(batch.commit());
  });

  it('denies a message sent as another user or by an outsider', async () => {
    await seed(env, base);
    await assertFails(setDoc(doc(as(ALICE), `conversations/${cid}/messages/m1`), messageDoc(cid, BOB)));
    await assertFails(setDoc(doc(as(CAROL), `conversations/${cid}/messages/m1`), messageDoc(cid, CAROL)));
  });

  it('denies a new message that is already recalled', async () => {
    await seed(env, base);
    await assertFails(setDoc(doc(as(ALICE), `conversations/${cid}/messages/m1`),
      messageDoc(cid, ALICE, { isRecalled: true })));
  });

  it('denies changing conversation fields other than the preview', async () => {
    await seed(env, base);
    await assertFails(updateDoc(doc(as(ALICE), `conversations/${cid}`), { participantIds: [ALICE, CAROL] }));
    await assertFails(updateDoc(doc(as(CAROL), `conversations/${cid}`), { lastMessage: 'x' }));
  });

  it('allows the sender to recall and denies the other participant', async () => {
    await seed(env, [...base, [`conversations/${cid}/messages/m1`, messageDoc(cid, ALICE)]]);
    await assertFails(updateDoc(doc(as(BOB), `conversations/${cid}/messages/m1`), { isRecalled: true, content: '' }));
    await assertSucceeds(updateDoc(doc(as(ALICE), `conversations/${cid}/messages/m1`), { isRecalled: true, content: '' }));
  });

  it('denies recalling a call-log message', async () => {
    await seed(env, [...base, [`conversations/${cid}/messages/call_1`, messageDoc(cid, ALICE, { id: 'call_1', type: 'call', content: 'Cuộc gọi thoại' })]]);
    await assertFails(updateDoc(doc(as(ALICE), `conversations/${cid}/messages/call_1`), { isRecalled: true, content: '' }));
  });

  it('cleanly denies reading messages of a conversation that does not exist yet', async () => {
    await assertFails(getDocs(collection(as(ALICE), `conversations/${cid}/messages`)));
  });

  it('denies editing message content and un-recalling', async () => {
    await seed(env, [...base, [`conversations/${cid}/messages/m1`, messageDoc(cid, ALICE)],
      [`conversations/${cid}/messages/m2`, messageDoc(cid, ALICE, { id: 'm2', isRecalled: true, content: '' })]]);
    await assertFails(updateDoc(doc(as(ALICE), `conversations/${cid}/messages/m1`), { content: 'edited' }));
    await assertFails(updateDoc(doc(as(ALICE), `conversations/${cid}/messages/m2`), { isRecalled: false }));
  });

  it('denies deleting messages and conversations', async () => {
    await seed(env, [...base, [`conversations/${cid}/messages/m1`, messageDoc(cid, ALICE)]]);
    await assertFails(deleteDoc(doc(as(ALICE), `conversations/${cid}/messages/m1`)));
    await assertFails(deleteDoc(doc(as(ALICE), `conversations/${cid}`)));
  });
});
