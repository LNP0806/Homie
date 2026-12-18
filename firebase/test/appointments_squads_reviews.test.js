import { after, afterEach, before, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  arrayUnion, collection, deleteDoc, doc, getDoc, getDocs, or, query, setDoc, updateDoc, where,
} from 'firebase/firestore';
import {
  ALICE, BOB, CAROL, appointmentDoc, newEnv, reviewDoc, seed, squadDoc,
} from './helpers.js';

let env;
before(async () => { env = await newEnv(); });
after(async () => { await env.cleanup(); });
afterEach(async () => { await env.clearFirestore(); });

const as = (uid) => env.authenticatedContext(uid).firestore();
const DAY = 86_400_000;

describe('appointments', () => {
  // ALICE is the host, BOB the guest.
  it('allows the guest to create a pending future appointment', async () => {
    await assertSucceeds(setDoc(doc(as(BOB), 'appointments/a1'), appointmentDoc(ALICE, BOB)));
  });

  it('denies creating as the host, confirmed, or in the past', async () => {
    await assertFails(setDoc(doc(as(ALICE), 'appointments/a1'), appointmentDoc(ALICE, BOB)));
    await assertFails(setDoc(doc(as(BOB), 'appointments/a1'), appointmentDoc(ALICE, BOB, 'confirmed')));
    await assertFails(setDoc(doc(as(BOB), 'appointments/a1'),
      appointmentDoc(ALICE, BOB, 'pending', { scheduledAt: Date.now() - DAY })));
  });

  it('allows only the host and guest to read, via get and an or-list', async () => {
    await seed(env, [['appointments/a1', appointmentDoc(ALICE, BOB)]]);
    await assertSucceeds(getDoc(doc(as(ALICE), 'appointments/a1')));
    await assertSucceeds(getDoc(doc(as(BOB), 'appointments/a1')));
    await assertFails(getDoc(doc(as(CAROL), 'appointments/a1')));
    const mine = (uid) => query(collection(as(uid), 'appointments'),
      or(where('hostUserId', '==', uid), where('guestUserId', '==', uid)));
    await assertSucceeds(getDocs(mine(ALICE)));
    await assertSucceeds(getDocs(mine(BOB)));
  });

  it('allows the host to confirm a pending appointment and denies the guest', async () => {
    await seed(env, [['appointments/a1', appointmentDoc(ALICE, BOB)]]);
    await assertFails(updateDoc(doc(as(BOB), 'appointments/a1'), { status: 'confirmed' }));
    await assertFails(updateDoc(doc(as(CAROL), 'appointments/a1'), { status: 'confirmed' }));
    await assertSucceeds(updateDoc(doc(as(ALICE), 'appointments/a1'), { status: 'confirmed' }));
  });

  it('denies confirming an appointment that is not pending', async () => {
    await seed(env, [['appointments/a1', appointmentDoc(ALICE, BOB, 'cancelled')]]);
    await assertFails(updateDoc(doc(as(ALICE), 'appointments/a1'), { status: 'confirmed' }));
  });

  it('allows either participant to cancel a pending or confirmed appointment', async () => {
    await seed(env, [['appointments/a1', appointmentDoc(ALICE, BOB)],
      ['appointments/a2', appointmentDoc(ALICE, BOB, 'confirmed', { id: 'a2' })]]);
    await assertSucceeds(updateDoc(doc(as(BOB), 'appointments/a1'), { status: 'cancelled' }));
    await assertSucceeds(updateDoc(doc(as(ALICE), 'appointments/a2'), { status: 'cancelled' }));
  });

  it('denies cancelling a completed or cancelled appointment, or by an outsider', async () => {
    await seed(env, [['appointments/a1', appointmentDoc(ALICE, BOB, 'completed')],
      ['appointments/a2', appointmentDoc(ALICE, BOB, 'pending', { id: 'a2' })]]);
    await assertFails(updateDoc(doc(as(ALICE), 'appointments/a1'), { status: 'cancelled' }));
    await assertFails(updateDoc(doc(as(CAROL), 'appointments/a2'), { status: 'cancelled' }));
  });

  it('allows either participant to complete a confirmed appointment with a note', async () => {
    await seed(env, [['appointments/a1', appointmentDoc(ALICE, BOB, 'confirmed')]]);
    await assertSucceeds(updateDoc(doc(as(BOB), 'appointments/a1'),
      { status: 'completed', outcomeNote: 'Phòng sạch, giá hợp lý' }));
  });

  it('denies completing with a blank note or from a state other than confirmed', async () => {
    await seed(env, [['appointments/a1', appointmentDoc(ALICE, BOB, 'confirmed')],
      ['appointments/a2', appointmentDoc(ALICE, BOB, 'pending', { id: 'a2' })]]);
    await assertFails(updateDoc(doc(as(BOB), 'appointments/a1'), { status: 'completed', outcomeNote: '   ' }));
    await assertFails(updateDoc(doc(as(BOB), 'appointments/a1'), { status: 'completed' }));
    await assertFails(updateDoc(doc(as(BOB), 'appointments/a2'), { status: 'completed', outcomeNote: 'ok' }));
  });

  it('denies changing other fields and deleting', async () => {
    await seed(env, [['appointments/a1', appointmentDoc(ALICE, BOB)]]);
    await assertFails(updateDoc(doc(as(ALICE), 'appointments/a1'), { status: 'confirmed', location: 'Elsewhere' }));
    await assertFails(updateDoc(doc(as(BOB), 'appointments/a1'), { location: 'Elsewhere' }));
    await assertFails(deleteDoc(doc(as(BOB), 'appointments/a1')));
  });
});

describe('squads and votes', () => {
  const members = [ALICE, BOB, CAROL];

  it('allows the leader to create a squad of 2 to 4 distinct members', async () => {
    await assertSucceeds(setDoc(doc(as(ALICE), 'squads/s1'), squadDoc(ALICE, [ALICE, BOB])));
    await assertSucceeds(setDoc(doc(as(ALICE), 'squads/s2'), squadDoc(ALICE, [ALICE, BOB, CAROL, 'dave'])));
  });

  it('denies creating as a non-leader, with 1 or 5 members, duplicates, or a leader outside the members', async () => {
    await assertFails(setDoc(doc(as(BOB), 'squads/s1'), squadDoc(ALICE, [ALICE, BOB])));
    await assertFails(setDoc(doc(as(ALICE), 'squads/s1'), squadDoc(ALICE, [ALICE])));
    await assertFails(setDoc(doc(as(ALICE), 'squads/s1'), squadDoc(ALICE, [ALICE, BOB, CAROL, 'dave', 'erin'])));
    await assertFails(setDoc(doc(as(ALICE), 'squads/s1'), squadDoc(ALICE, [ALICE, BOB, BOB])));
    await assertFails(setDoc(doc(as(ALICE), 'squads/s1'), squadDoc(ALICE, [BOB, CAROL])));
  });

  it('allows only members to read, via get and a membership list', async () => {
    await seed(env, [['squads/s1', squadDoc(ALICE, [ALICE, BOB])]]);
    await assertSucceeds(getDoc(doc(as(BOB), 'squads/s1')));
    await assertFails(getDoc(doc(as(CAROL), 'squads/s1')));
    await assertSucceeds(getDocs(query(collection(as(BOB), 'squads'), where('memberIds', 'array-contains', BOB))));
  });

  it('allows a member to pin a listing and denies outsiders and multi-pin edits', async () => {
    await seed(env, [['squads/s1', squadDoc(ALICE, members, { pinnedListingIds: ['l1'] })]]);
    await assertSucceeds(updateDoc(doc(as(BOB), 'squads/s1'), { pinnedListingIds: arrayUnion('l2') }));
    await assertFails(updateDoc(doc(as('dave'), 'squads/s1'), { pinnedListingIds: arrayUnion('l3') }));
    await assertFails(updateDoc(doc(as(ALICE), 'squads/s1'), { pinnedListingIds: ['l9'] }));
    await assertFails(updateDoc(doc(as(ALICE), 'squads/s1'), { name: 'Renamed' }));
  });

  it('allows a member to vote for a pinned listing and to move the vote', async () => {
    await seed(env, [['squads/s1', squadDoc(ALICE, members, { pinnedListingIds: ['l1', 'l2'] })]]);
    const ref = doc(as(BOB), `squads/s1/squad_votes/${BOB}`);
    await assertSucceeds(setDoc(ref, { voterId: BOB, listingId: 'l1', createdAt: 1 }));
    await assertSucceeds(setDoc(ref, { voterId: BOB, listingId: 'l2', createdAt: 2 }));
    await assertSucceeds(getDocs(collection(as(ALICE), 'squads/s1/squad_votes')));
  });

  it('denies a vote for someone else, an unpinned listing, or by a non-member', async () => {
    await seed(env, [['squads/s1', squadDoc(ALICE, [ALICE, BOB], { pinnedListingIds: ['l1'] })]]);
    await assertFails(setDoc(doc(as(ALICE), `squads/s1/squad_votes/${BOB}`),
      { voterId: BOB, listingId: 'l1', createdAt: 1 }));
    await assertFails(setDoc(doc(as(BOB), `squads/s1/squad_votes/${BOB}`),
      { voterId: BOB, listingId: 'l9', createdAt: 1 }));
    await assertFails(setDoc(doc(as(CAROL), `squads/s1/squad_votes/${CAROL}`),
      { voterId: CAROL, listingId: 'l1', createdAt: 1 }));
    await assertFails(getDocs(collection(as(CAROL), 'squads/s1/squad_votes')));
  });
});

describe('reviews', () => {
  const rid = (from, target) => `reviews/${from}_${target}`;
  const review = (from, target, extra = {}) => reviewDoc(from, target, { id: `${from}_${target}`, ...extra });

  it('allows the author to review another user with ratings 1 to 5', async () => {
    await assertSucceeds(setDoc(doc(as(ALICE), rid(ALICE, BOB)), review(ALICE, BOB)));
  });

  it('denies a review as another user, of oneself, or with a rating outside 1 to 5', async () => {
    await assertFails(setDoc(doc(as(CAROL), rid(ALICE, BOB)), review(ALICE, BOB)));
    await assertFails(setDoc(doc(as(ALICE), rid(ALICE, ALICE)), review(ALICE, ALICE)));
    await assertFails(setDoc(doc(as(ALICE), rid(ALICE, BOB)), review(ALICE, BOB, { respectRating: 6 })));
    await assertFails(setDoc(doc(as(ALICE), rid(ALICE, BOB)), review(ALICE, BOB, { cleanlinessRating: 0 })));
    await assertFails(setDoc(doc(as(ALICE), rid(ALICE, BOB)), review(ALICE, BOB, { reliabilityRating: 4.5 })));
  });

  it('denies a review whose id is not {fromUserId}_{targetUserId}', async () => {
    await assertFails(setDoc(doc(as(ALICE), 'reviews/rv1'), review(ALICE, BOB)));
    await assertFails(setDoc(doc(as(ALICE), rid(ALICE, CAROL)), review(ALICE, BOB)));
    await assertFails(setDoc(doc(as(ALICE), `reviews/${BOB}_${ALICE}`), review(ALICE, BOB)));
  });

  it('allows one review per reviewer-target pair and denies a second one', async () => {
    await assertSucceeds(setDoc(doc(as(ALICE), rid(ALICE, BOB)), review(ALICE, BOB)));
    await assertFails(setDoc(doc(as(ALICE), rid(ALICE, BOB)), review(ALICE, BOB, { comment: 'again' })));
    await assertSucceeds(setDoc(doc(as(ALICE), rid(ALICE, CAROL)), review(ALICE, CAROL)));
  });

  it('allows signed-in users to read reviews and denies anonymous readers', async () => {
    await seed(env, [[rid(ALICE, BOB), review(ALICE, BOB)]]);
    await assertSucceeds(getDoc(doc(as(CAROL), rid(ALICE, BOB))));
    await assertSucceeds(getDocs(query(collection(as(BOB), 'reviews'), where('targetUserId', '==', BOB))));
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), rid(ALICE, BOB))));
  });

  it('denies changing or deleting a review, even by its author', async () => {
    await seed(env, [[rid(ALICE, BOB), review(ALICE, BOB)]]);
    await assertFails(updateDoc(doc(as(ALICE), rid(ALICE, BOB)), { comment: 'edited' }));
    await assertFails(deleteDoc(doc(as(ALICE), rid(ALICE, BOB))));
  });
});

describe('assistant history', () => {
  it('allows the owner to read and write their history', async () => {
    const db = as(ALICE);
    await assertSucceeds(setDoc(doc(db, `ai_chats/${ALICE}/messages/m1`),
      { id: 'm1', sessionId: ALICE, role: 'user', content: 'Xin chào', createdAt: 1 }));
    await assertSucceeds(getDocs(collection(db, `ai_chats/${ALICE}/messages`)));
    await assertSucceeds(deleteDoc(doc(db, `ai_chats/${ALICE}/messages/m1`)));
  });

  it('denies other users reading or writing the history', async () => {
    await seed(env, [[`ai_chats/${ALICE}/messages/m1`, { id: 'm1', role: 'user', content: 'x', createdAt: 1 }]]);
    await assertFails(getDocs(collection(as(BOB), `ai_chats/${ALICE}/messages`)));
    await assertFails(setDoc(doc(as(BOB), `ai_chats/${ALICE}/messages/m2`), { id: 'm2', role: 'user', content: 'y' }));
  });
});

describe('missing documents (no existence leak)', () => {
  it('denies reading a missing appointment or squad', async () => {
    await assertFails(getDoc(doc(as(ALICE), 'appointments/none')));
    await assertFails(getDoc(doc(as(ALICE), 'squads/none')));
  });
});

describe('users: privileged fields', () => {
  const user = (extra = {}) => ({
    uid: ALICE, displayName: 'A', role: 'user', verificationStatus: 'unverified', badges: [], trustScore: 5.0,
    isProfileVisible: true, ...extra,
  });

  it('allows creating a user with the safe defaults, with or without the privileged fields', async () => {
    await assertSucceeds(setDoc(doc(as(ALICE), `users/${ALICE}`), user()));
    await env.clearFirestore();
    await assertSucceeds(setDoc(doc(as(ALICE), `users/${ALICE}`), { uid: ALICE, displayName: 'A' }));
  });

  it('denies creating a user with an elevated role, verification, badges or trust score', async () => {
    for (const extra of [
      { role: 'admin' }, { verificationStatus: 'verified' }, { badges: ['verified'] }, { trustScore: 10 },
    ]) {
      await assertFails(setDoc(doc(as(ALICE), `users/${ALICE}`), user(extra)));
    }
  });

  it('allows updating ordinary fields and denies changing, adding or removing privileged ones', async () => {
    await seed(env, [[`users/${ALICE}`, user()]]);
    await assertSucceeds(updateDoc(doc(as(ALICE), `users/${ALICE}`), { displayName: 'B', isProfileVisible: false }));
    await assertFails(updateDoc(doc(as(ALICE), `users/${ALICE}`), { role: 'admin' }));
    await assertFails(updateDoc(doc(as(ALICE), `users/${ALICE}`), { verificationStatus: 'verified' }));
    await assertFails(updateDoc(doc(as(ALICE), `users/${ALICE}`), { badges: ['verified'] }));
    await assertFails(updateDoc(doc(as(ALICE), `users/${ALICE}`), { trustScore: 9 }));
    await assertFails(setDoc(doc(as(ALICE), `users/${ALICE}`), { uid: ALICE, displayName: 'B' }));
  });

  it('denies adding a privileged field to a document that lacks it', async () => {
    await seed(env, [[`users/${ALICE}`, { uid: ALICE }]]);
    await assertFails(updateDoc(doc(as(ALICE), `users/${ALICE}`), { role: 'admin' }));
  });
});

describe('users, lifestyle profiles and default deny', () => {
  it('allows signed-in reads and owner writes of users and lifestyle profiles', async () => {
    await assertSucceeds(setDoc(doc(as(ALICE), `users/${ALICE}`), { uid: ALICE }));
    await assertSucceeds(setDoc(doc(as(ALICE), `lifestyle_profiles/${ALICE}`), { uid: ALICE }));
    await assertSucceeds(getDoc(doc(as(BOB), `users/${ALICE}`)));
    await assertSucceeds(getDocs(collection(as(BOB), 'users')));
  });

  it('denies writing another user or reading anonymously', async () => {
    await assertFails(setDoc(doc(as(BOB), `users/${ALICE}`), { uid: ALICE }));
    await assertFails(setDoc(doc(as(BOB), `lifestyle_profiles/${ALICE}`), { uid: ALICE }));
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), `users/${ALICE}`)));
  });

  it('denies collections without rules', async () => {
    await assertFails(setDoc(doc(as(ALICE), 'unknown/x'), { a: 1 }));
    await assertFails(getDoc(doc(as(ALICE), 'unknown/x')));
  });
});
