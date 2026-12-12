import { after, afterEach, before, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  collection, deleteDoc, doc, getDoc, getDocs, query, setDoc, updateDoc, where, writeBatch,
} from 'firebase/firestore';
import {
  ALICE, BOB, CAROL, convDoc, matchDoc, matchEntry, matchId, convId, newEnv, requestDoc, seed, swipe,
} from './helpers.js';

let env;
before(async () => { env = await newEnv(); });
after(async () => { await env.cleanup(); });
afterEach(async () => { await env.clearFirestore(); });

const as = (uid) => env.authenticatedContext(uid).firestore();

describe('swipes', () => {
  it('allows a user to record their own swipe', async () => {
    const [, data] = swipe(ALICE, BOB);
    await assertSucceeds(setDoc(doc(as(ALICE), `swipes/${ALICE}_${BOB}`), data));
  });

  it('denies a swipe recorded on behalf of another user', async () => {
    const [, data] = swipe(ALICE, BOB);
    await assertFails(setDoc(doc(as(CAROL), `swipes/${ALICE}_${BOB}`), data));
  });

  it('denies a swipe whose id does not match from and to, or with an unknown action', async () => {
    const [, data] = swipe(ALICE, BOB);
    await assertFails(setDoc(doc(as(ALICE), 'swipes/other_id'), data));
    await assertFails(setDoc(doc(as(ALICE), `swipes/${ALICE}_${BOB}`), { ...data, action: 'love' }));
  });

  it('denies an unauthenticated swipe', async () => {
    const [, data] = swipe(ALICE, BOB);
    await assertFails(setDoc(doc(env.unauthenticatedContext().firestore(), `swipes/${ALICE}_${BOB}`), data));
  });

  it('allows the author and the target to read a swipe, denies others', async () => {
    await seed(env, [swipe(ALICE, BOB)]);
    await assertSucceeds(getDoc(doc(as(ALICE), `swipes/${ALICE}_${BOB}`)));
    await assertSucceeds(getDoc(doc(as(BOB), `swipes/${ALICE}_${BOB}`)));
    await assertFails(getDoc(doc(as(CAROL), `swipes/${ALICE}_${BOB}`)));
  });

  it('allows listing own swipes, denies listing everyone swipes', async () => {
    await seed(env, [swipe(ALICE, BOB), swipe(BOB, CAROL)]);
    await assertSucceeds(getDocs(query(collection(as(ALICE), 'swipes'), where('fromUserId', '==', ALICE))));
    await assertFails(getDocs(collection(as(ALICE), 'swipes')));
  });

  it('allows the author to undo a swipe, denies another user', async () => {
    await seed(env, [swipe(ALICE, BOB)]);
    await assertFails(deleteDoc(doc(as(BOB), `swipes/${ALICE}_${BOB}`)));
    await assertSucceeds(deleteDoc(doc(as(ALICE), `swipes/${ALICE}_${BOB}`)));
  });

  it('denies undoing a swipe once the pair has a match', async () => {
    await seed(env, [swipe(ALICE, BOB), swipe(BOB, ALICE), matchEntry(ALICE, BOB)]);
    await assertFails(deleteDoc(doc(as(ALICE), `swipes/${ALICE}_${BOB}`)));
  });

  it('denies changing an existing swipe', async () => {
    await seed(env, [swipe(ALICE, BOB)]);
    await assertFails(updateDoc(doc(as(ALICE), `swipes/${ALICE}_${BOB}`), { action: 'super_like' }));
  });
});

describe('matches', () => {
  it('allows a match backed by the other user like', async () => {
    await seed(env, [swipe(BOB, ALICE)]);
    await assertSucceeds(setDoc(doc(as(ALICE), `matches/${matchId(ALICE, BOB)}`), matchDoc(ALICE, BOB)));
  });

  it('allows a match backed by the other user super-like', async () => {
    await seed(env, [swipe(BOB, ALICE, 'super_like')]);
    await assertSucceeds(setDoc(doc(as(ALICE), `matches/${matchId(ALICE, BOB)}`), matchDoc(ALICE, BOB)));
  });

  it('denies a forged match when the other user has not liked', async () => {
    await assertFails(setDoc(doc(as(ALICE), `matches/${matchId(ALICE, BOB)}`), matchDoc(ALICE, BOB)));
  });

  it('denies a match when the other user only passed', async () => {
    await seed(env, [swipe(BOB, ALICE, 'pass')]);
    await assertFails(setDoc(doc(as(ALICE), `matches/${matchId(ALICE, BOB)}`), matchDoc(ALICE, BOB)));
  });

  it('denies a match that does not include the requesting user', async () => {
    await seed(env, [swipe(BOB, CAROL)]);
    await assertFails(setDoc(doc(as(ALICE), `matches/${matchId(BOB, CAROL)}`), matchDoc(BOB, CAROL)));
  });

  it('denies a match that does not have exactly two users', async () => {
    await seed(env, [swipe(BOB, ALICE)]);
    const three = { ...matchDoc(ALICE, BOB), userIds: [ALICE, BOB, CAROL].sort() };
    await assertFails(setDoc(doc(as(ALICE), `matches/${matchId(ALICE, BOB)}`), three));
    const one = { ...matchDoc(ALICE, BOB), userIds: [ALICE] };
    await assertFails(setDoc(doc(as(ALICE), `matches/${matchId(ALICE, BOB)}`), one));
  });

  it('denies a match whose id is not the sorted pair id', async () => {
    await seed(env, [swipe(BOB, ALICE)]);
    await assertFails(setDoc(doc(as(ALICE), 'matches/random'), matchDoc(ALICE, BOB)));
    await assertFails(setDoc(doc(as(ALICE), `matches/match_${BOB}_${ALICE}`), matchDoc(ALICE, BOB)));
  });

  it('allows a match backed by a request accepted in the same commit', async () => {
    await seed(env, [['match_requests/r1', requestDoc(ALICE, BOB)]]);
    const db = as(BOB);
    const batch = writeBatch(db);
    batch.update(doc(db, 'match_requests/r1'), { status: 'accepted' });
    batch.set(doc(db, `matches/${matchId(ALICE, BOB)}`), matchDoc(ALICE, BOB, { requestId: 'r1' }));
    await assertSucceeds(batch.commit());
  });

  it('denies a match that cites a request which is not accepted in the same commit', async () => {
    await seed(env, [['match_requests/r1', requestDoc(ALICE, BOB)]]);
    await assertFails(setDoc(doc(as(BOB), `matches/${matchId(ALICE, BOB)}`),
      matchDoc(ALICE, BOB, { requestId: 'r1' })));
  });

  it('denies a match that cites a request already accepted earlier', async () => {
    await seed(env, [['match_requests/r1', requestDoc(ALICE, BOB, 'accepted')]]);
    await assertFails(setDoc(doc(as(BOB), `matches/${matchId(ALICE, BOB)}`),
      matchDoc(ALICE, BOB, { requestId: 'r1' })));
  });

  it('denies a match that cites a request between other users', async () => {
    await seed(env, [['match_requests/r1', requestDoc(CAROL, BOB)]]);
    const db = as(BOB);
    const batch = writeBatch(db);
    batch.update(doc(db, 'match_requests/r1'), { status: 'accepted' });
    batch.set(doc(db, `matches/${matchId(ALICE, BOB)}`), matchDoc(ALICE, BOB, { requestId: 'r1' }));
    await assertFails(batch.commit());
  });

  it('allows members to read a match, denies non-members', async () => {
    await seed(env, [matchEntry(ALICE, BOB)]);
    await assertSucceeds(getDoc(doc(as(ALICE), `matches/${matchId(ALICE, BOB)}`)));
    await assertFails(getDoc(doc(as(CAROL), `matches/${matchId(ALICE, BOB)}`)));
  });

  it('allows listing own matches, denies listing without a membership filter', async () => {
    await seed(env, [matchEntry(ALICE, BOB), matchEntry(BOB, CAROL)]);
    await assertSucceeds(getDocs(query(collection(as(ALICE), 'matches'), where('userIds', 'array-contains', ALICE))));
    await assertFails(getDocs(collection(as(ALICE), 'matches')));
  });

  it('allows a member to delete the match, denies non-members', async () => {
    await seed(env, [matchEntry(ALICE, BOB)]);
    await assertFails(deleteDoc(doc(as(CAROL), `matches/${matchId(ALICE, BOB)}`)));
    await assertSucceeds(deleteDoc(doc(as(BOB), `matches/${matchId(ALICE, BOB)}`)));
  });

  it('denies updating a match', async () => {
    await seed(env, [matchEntry(ALICE, BOB)]);
    await assertFails(updateDoc(doc(as(ALICE), `matches/${matchId(ALICE, BOB)}`), { compatibilityScore: 1 }));
  });
});

describe('conversation of a match', () => {
  it('allows creating the conversation in the same commit as the match', async () => {
    await seed(env, [swipe(BOB, ALICE)]);
    const db = as(ALICE);
    const batch = writeBatch(db);
    batch.set(doc(db, `matches/${matchId(ALICE, BOB)}`), matchDoc(ALICE, BOB));
    batch.set(doc(db, `conversations/${convId(ALICE, BOB)}`), convDoc(ALICE, BOB));
    await assertSucceeds(batch.commit());
  });

  it('denies a conversation without a match', async () => {
    await assertFails(setDoc(doc(as(ALICE), `conversations/${convId(ALICE, BOB)}`), convDoc(ALICE, BOB)));
  });

  it('denies a conversation that does not include the requesting user', async () => {
    await seed(env, [matchEntry(BOB, CAROL)]);
    await assertFails(setDoc(doc(as(ALICE), `conversations/${convId(BOB, CAROL)}`), convDoc(BOB, CAROL)));
  });
});

describe('missing documents (no existence leak)', () => {
  it('allows a party to get a missing swipe, match, conversation or request, denies an outsider', async () => {
    const reqId = `req_${ALICE}_${BOB}_5`;
    for (const path of [
      `swipes/${BOB}_${ALICE}`, `swipes/${ALICE}_${BOB}`,
      `matches/${matchId(ALICE, BOB)}`, `conversations/${convId(ALICE, BOB)}`, `match_requests/${reqId}`,
    ]) {
      await assertSucceeds(getDoc(doc(as(ALICE), path)));
      await assertSucceeds(getDoc(doc(as(BOB), path)));
      await assertFails(getDoc(doc(as(CAROL), path)));
    }
  });

  it('does not treat a uid that is only a prefix or suffix of a segment as a party', async () => {
    await assertFails(getDoc(doc(as('ali'), `swipes/${ALICE}_${BOB}`)));
    await assertFails(getDoc(doc(as('ob'), `matches/${matchId(ALICE, BOB)}`)));
    await assertFails(getDoc(doc(as('bo'), `conversations/${convId(ALICE, BOB)}`)));
    await assertFails(getDoc(doc(as('ali'), `match_requests/req_${ALICE}_${BOB}_5`)));
  });

  it('still lets the outsider read nothing once the documents exist, and parties read them', async () => {
    await seed(env, [swipe(ALICE, BOB), matchEntry(ALICE, BOB), [`conversations/${convId(ALICE, BOB)}`, convDoc(ALICE, BOB)]]);
    await assertSucceeds(getDoc(doc(as(BOB), `swipes/${ALICE}_${BOB}`)));
    await assertFails(getDoc(doc(as(CAROL), `swipes/${ALICE}_${BOB}`)));
    await assertFails(getDoc(doc(as(CAROL), `conversations/${convId(ALICE, BOB)}`)));
  });
});
