import { after, afterEach, before, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  collection, deleteDoc, doc, getDoc, getDocs, increment, orderBy, query, setDoc, updateDoc, where, writeBatch,
} from 'firebase/firestore';
import { ALICE, BOB, CAROL, newEnv, seed } from './helpers.js';

let env;
before(async () => { env = await newEnv(); });
after(async () => { await env.cleanup(); });
afterEach(async () => { await env.clearFirestore(); });

const as = (uid) => env.authenticatedContext(uid).firestore();
const ADMIN = 'admin1';
const adminUser = [`users/${ADMIN}`, { uid: ADMIN, role: 'admin' }];
const plainUser = (uid) => [`users/${uid}`, { uid, role: 'user' }];

const listingDoc = (id, owner, extra = {}) => ({
  id, ownerId: owner, type: 'has_room', title: 'Phòng Q7', description: '', pricePerMonthVnd: 3_000_000,
  status: 'active', viewCount: 0, saveCount: 0, aiScamFlagged: false, createdAt: 1, updatedAt: 1, ...extra,
});
const seedListings = () => seed(env, [
  adminUser, plainUser(ALICE), plainUser(BOB),
  ['listings/l1', listingDoc('l1', ALICE)],
  ['listings/ld', listingDoc('ld', ALICE, { status: 'draft' })],
  ['listings/lh', listingDoc('lh', ALICE, { status: 'hidden' })],
  ['listings/lm', listingDoc('lm', ALICE, { status: 'matched' })],
]);

describe('listings read', () => {
  it('lets any signed-in user list active listings with the feed query', async () => {
    await seedListings();
    await assertSucceeds(getDocs(query(collection(as(BOB), 'listings'), where('status', '==', 'active'))));
  });

  it('denies an unfiltered list and unauthenticated reads to a regular user', async () => {
    await seedListings();
    await assertFails(getDocs(collection(as(BOB), 'listings')));
    await assertFails(getDocs(query(collection(as(BOB), 'listings'), where('status', '==', 'draft'))));
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), 'listings/l1')));
  });

  it('reads a published listing by id, and denies drafts and hidden ones to others', async () => {
    await seedListings();
    await assertSucceeds(getDoc(doc(as(BOB), 'listings/l1')));
    await assertSucceeds(getDoc(doc(as(BOB), 'listings/lm')));
    await assertFails(getDoc(doc(as(BOB), 'listings/ld')));
    await assertFails(getDoc(doc(as(BOB), 'listings/lh')));
  });

  it('lets the owner list own listings of every status', async () => {
    await seedListings();
    const snap = await assertSucceeds(getDocs(query(collection(as(ALICE), 'listings'), where('ownerId', '==', ALICE))));
    if (snap.size !== 4) throw new Error(`expected 4, got ${snap.size}`);
    await assertFails(getDocs(query(collection(as(BOB), 'listings'), where('ownerId', '==', ALICE))));
  });

  it('lets an admin list everything ordered by createdAt, and read drafts', async () => {
    await seedListings();
    await assertSucceeds(getDocs(query(collection(as(ADMIN), 'listings'), orderBy('createdAt', 'desc'))));
    await assertSucceeds(getDoc(doc(as(ADMIN), 'listings/ld')));
  });
});

describe('listings create', () => {
  it('allows the owner to create an active or draft listing', async () => {
    await seed(env, [plainUser(ALICE)]);
    await assertSucceeds(setDoc(doc(as(ALICE), 'listings/n1'), listingDoc('n1', ALICE)));
    await assertSucceeds(setDoc(doc(as(ALICE), 'listings/n2'), listingDoc('n2', ALICE, { status: 'draft' })));
  });

  it('denies another owner, a bad status, a mismatched id and pre-set counters', async () => {
    await assertFails(setDoc(doc(as(BOB), 'listings/n1'), listingDoc('n1', ALICE)));
    await assertFails(setDoc(doc(as(ALICE), 'listings/n1'), listingDoc('n1', ALICE, { status: 'hidden' })));
    await assertFails(setDoc(doc(as(ALICE), 'listings/n1'), listingDoc('n1', ALICE, { status: 'approved' })));
    await assertFails(setDoc(doc(as(ALICE), 'listings/n1'), listingDoc('other', ALICE)));
    await assertFails(setDoc(doc(as(ALICE), 'listings/n1'), listingDoc('n1', ALICE, { viewCount: 500 })));
    await assertFails(setDoc(doc(env.unauthenticatedContext().firestore(), 'listings/n1'), listingDoc('n1', ALICE)));
  });
});

describe('listings update and delete', () => {
  it('lets the owner rewrite the listing and change its status', async () => {
    await seedListings();
    await assertSucceeds(setDoc(doc(as(ALICE), 'listings/l1'), listingDoc('l1', ALICE, { title: 'Mới', updatedAt: 2 })));
    await assertSucceeds(updateDoc(doc(as(ALICE), 'listings/l1'), { status: 'hidden', updatedAt: 3 }));
    await assertSucceeds(updateDoc(doc(as(ALICE), 'listings/l1'), { status: 'active', updatedAt: 4 }));
  });

  it('denies the owner changing ownerId or setting an unknown status', async () => {
    await seedListings();
    await assertFails(updateDoc(doc(as(ALICE), 'listings/l1'), { ownerId: BOB }));
    await assertFails(updateDoc(doc(as(ALICE), 'listings/l1'), { status: 'approved' }));
  });

  it('lets another user bump only viewCount or saveCount by one', async () => {
    await seedListings();
    await assertSucceeds(updateDoc(doc(as(BOB), 'listings/l1'), { viewCount: increment(1) }));
    await assertSucceeds(updateDoc(doc(as(BOB), 'listings/l1'), { saveCount: increment(1) }));
    await assertSucceeds(updateDoc(doc(as(BOB), 'listings/l1'), { saveCount: increment(-1) }));
    await assertFails(updateDoc(doc(as(BOB), 'listings/l1'), { viewCount: increment(100) }));
    await assertFails(updateDoc(doc(as(BOB), 'listings/l1'), { viewCount: increment(1), title: 'x' }));
    await assertFails(updateDoc(doc(as(BOB), 'listings/l1'), { status: 'hidden' }));
    await assertFails(updateDoc(doc(as(BOB), 'listings/l1'), { ownerId: BOB }));
    await assertFails(updateDoc(doc(env.unauthenticatedContext().firestore(), 'listings/l1'), { viewCount: increment(1) }));
  });

  it('lets an admin change only the status', async () => {
    await seedListings();
    await assertSucceeds(updateDoc(doc(as(ADMIN), 'listings/l1'), { status: 'hidden' }));
    await assertFails(updateDoc(doc(as(ADMIN), 'listings/l1'), { title: 'x' }));
    await assertFails(updateDoc(doc(as(ADMIN), 'listings/l1'), { status: 'bogus' }));
  });

  it('allows delete for the owner and an admin only', async () => {
    await seedListings();
    await assertFails(deleteDoc(doc(as(BOB), 'listings/l1')));
    await assertSucceeds(deleteDoc(doc(as(ALICE), 'listings/l1')));
    await assertSucceeds(deleteDoc(doc(as(ADMIN), 'listings/lm')));
  });
});

describe('saved_listings', () => {
  const saved = (uid, lid, extra = {}) => ({ id: `${uid}_${lid}`, userId: uid, listingId: lid, note: '', savedAt: 1, ...extra });

  it('lets the owner toggle: get a missing doc, create, query, note, delete', async () => {
    await assertSucceeds(getDoc(doc(as(ALICE), 'saved_listings/alice_l1')));
    await assertSucceeds(setDoc(doc(as(ALICE), 'saved_listings/alice_l1'), saved(ALICE, 'l1')));
    await assertSucceeds(getDocs(query(collection(as(ALICE), 'saved_listings'), where('userId', '==', ALICE))));
    await assertSucceeds(updateDoc(doc(as(ALICE), 'saved_listings/alice_l1'), { note: 'gần trường' }));
    await assertSucceeds(deleteDoc(doc(as(ALICE), 'saved_listings/alice_l1')));
    await assertSucceeds(deleteDoc(doc(as(ALICE), 'saved_listings/alice_l9')));
  });

  it('denies other users reading, listing, writing or deleting someone else\'s saves', async () => {
    await seed(env, [['saved_listings/alice_l1', saved(ALICE, 'l1')]]);
    await assertFails(getDoc(doc(as(BOB), 'saved_listings/alice_l1')));
    await assertFails(getDoc(doc(as(BOB), 'saved_listings/alice_l2')));
    await assertFails(getDocs(query(collection(as(BOB), 'saved_listings'), where('userId', '==', ALICE))));
    await assertFails(getDocs(collection(as(BOB), 'saved_listings')));
    await assertFails(setDoc(doc(as(BOB), 'saved_listings/alice_l2'), saved(ALICE, 'l2')));
    await assertFails(setDoc(doc(as(BOB), 'saved_listings/bob_l1'), saved(ALICE, 'l1')));
    await assertFails(updateDoc(doc(as(BOB), 'saved_listings/alice_l1'), { note: 'x' }));
    await assertFails(deleteDoc(doc(as(BOB), 'saved_listings/alice_l1')));
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), 'saved_listings/alice_l1')));
  });

  it('denies a doc id that does not match userId_listingId and changes beyond the note', async () => {
    await assertFails(setDoc(doc(as(ALICE), 'saved_listings/random'), saved(ALICE, 'l1')));
    await seed(env, [['saved_listings/alice_l1', saved(ALICE, 'l1')]]);
    await assertFails(updateDoc(doc(as(ALICE), 'saved_listings/alice_l1'), { userId: BOB }));
  });
});

describe('saved_filters', () => {
  const filter = (id, uid) => ({ id, userId: uid, name: 'Q7', keyword: '', createdAt: 1 });

  it('lets the owner create, list and delete own filters', async () => {
    await assertSucceeds(setDoc(doc(as(ALICE), 'saved_filters/f1'), filter('f1', ALICE)));
    await assertSucceeds(getDocs(query(collection(as(ALICE), 'saved_filters'), where('userId', '==', ALICE))));
    await assertSucceeds(deleteDoc(doc(as(ALICE), 'saved_filters/f1')));
  });

  it('denies other users and unauthenticated access, and updates', async () => {
    await seed(env, [['saved_filters/f1', filter('f1', ALICE)]]);
    await assertFails(getDoc(doc(as(BOB), 'saved_filters/f1')));
    await assertFails(getDocs(query(collection(as(BOB), 'saved_filters'), where('userId', '==', ALICE))));
    await assertFails(setDoc(doc(as(BOB), 'saved_filters/f2'), filter('f2', ALICE)));
    await assertFails(deleteDoc(doc(as(BOB), 'saved_filters/f1')));
    await assertFails(updateDoc(doc(as(ALICE), 'saved_filters/f1'), { name: 'x' }));
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), 'saved_filters/f1')));
  });
});

describe('view_history', () => {
  const entry = (uid, lid) => ({ id: `${uid}_${lid}`, userId: uid, listingId: lid, viewedAt: 1 });

  it('lets the owner record, re-record, list, delete one and clear in a batch', async () => {
    const db = as(ALICE);
    await assertSucceeds(setDoc(doc(db, 'view_history/alice_l1'), entry(ALICE, 'l1')));
    await assertSucceeds(setDoc(doc(db, 'view_history/alice_l1'), { ...entry(ALICE, 'l1'), viewedAt: 2 }));
    await assertSucceeds(setDoc(doc(db, 'view_history/alice_l2'), entry(ALICE, 'l2')));
    const snap = await assertSucceeds(getDocs(query(collection(db, 'view_history'), where('userId', '==', ALICE))));
    await assertSucceeds(setDoc(doc(db, 'view_history/alice_l3'), entry(ALICE, 'l3')));
    await assertSucceeds(deleteDoc(doc(db, 'view_history/alice_l3')));
    const batch = writeBatch(db);
    snap.docs.forEach((d) => batch.delete(d.ref));
    await assertSucceeds(batch.commit());
  });

  it('denies other users and unauthenticated access', async () => {
    await seed(env, [['view_history/alice_l1', entry(ALICE, 'l1')]]);
    await assertFails(getDoc(doc(as(BOB), 'view_history/alice_l1')));
    await assertFails(getDocs(query(collection(as(BOB), 'view_history'), where('userId', '==', ALICE))));
    await assertFails(setDoc(doc(as(BOB), 'view_history/alice_l2'), entry(ALICE, 'l2')));
    await assertFails(setDoc(doc(as(ALICE), 'view_history/wrong'), entry(ALICE, 'l2')));
    await assertFails(deleteDoc(doc(as(BOB), 'view_history/alice_l1')));
    await assertFails(getDocs(query(collection(env.unauthenticatedContext().firestore(), 'view_history'), where('userId', '==', ALICE))));
  });
});

describe('matches admin read (dashboard metrics)', () => {
  it('lets an admin list all matches but not a regular user', async () => {
    await seed(env, [adminUser, plainUser(CAROL),
      ['matches/match_alice_bob', { id: 'match_alice_bob', userIds: [ALICE, BOB], createdAt: 1 }]]);
    await assertSucceeds(getDocs(collection(as(ADMIN), 'matches')));
    await assertFails(getDocs(collection(as(CAROL), 'matches')));
    await assertFails(updateDoc(doc(as(ADMIN), 'matches/match_alice_bob'), { createdAt: 2 }));
  });
});
