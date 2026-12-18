import { after, afterEach, before, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  arrayRemove, arrayUnion, collection, deleteDoc, doc, getDoc, getDocs, limit, orderBy, query, setDoc, updateDoc, where,
} from 'firebase/firestore';
import { ALICE, BOB, CAROL, newEnv, seed } from './helpers.js';

let env;
before(async () => { env = await newEnv(); });
after(async () => { await env.cleanup(); });
afterEach(async () => { await env.clearFirestore(); });

const as = (uid) => env.authenticatedContext(uid).firestore();
const anon = () => env.unauthenticatedContext().firestore();
const H = 'h1';
const household = (members = [ALICE, BOB], extra = {}) => ({
  id: H, name: 'Phòng 12', address: 'Q7', landlordContact: '', rentDueDay: 5, memberIds: members, pinnedRules: [], createdAt: 1, ...extra,
});
const seedHousehold = (extra = []) => seed(env, [[`households/${H}`, household()], ...extra]);
const sub = (name, id) => `households/${H}/${name}/${id}`;

describe('households', () => {
  it('lets a member find the household with the board query, denies outsiders', async () => {
    await seedHousehold();
    const mine = (uid) => query(collection(as(uid), 'households'), where('memberIds', 'array-contains', uid), limit(1));
    await assertSucceeds(getDocs(mine(ALICE)));
    await assertSucceeds(getDoc(doc(as(BOB), `households/${H}`)));
    await assertFails(getDoc(doc(as(CAROL), `households/${H}`)));
    await assertFails(getDocs(query(collection(as(CAROL), 'households'), where('memberIds', 'array-contains', ALICE))));
    await assertFails(getDocs(collection(as(CAROL), 'households')));
    await assertFails(getDoc(doc(anon(), `households/${H}`)));
  });

  it('lets a user create a household that lists themselves, only', async () => {
    await assertSucceeds(setDoc(doc(as(ALICE), `households/${H}`), household([ALICE])));
    await assertFails(setDoc(doc(as(CAROL), `households/${H}`), household([ALICE, BOB])));
    await assertFails(setDoc(doc(anon(), `households/${H}`), household([ALICE])));
  });

  it('lets members edit info and rules, denies outsiders', async () => {
    await seedHousehold();
    await assertSucceeds(updateDoc(doc(as(BOB), `households/${H}`),
      { name: 'Mới', address: 'Q1', landlordContact: '0123', rentDueDay: 10 }));
    await assertSucceeds(updateDoc(doc(as(ALICE), `households/${H}`), { pinnedRules: arrayUnion('Giữ yên lặng') }));
    await assertSucceeds(updateDoc(doc(as(ALICE), `households/${H}`), { pinnedRules: arrayRemove('Giữ yên lặng') }));
    await assertFails(updateDoc(doc(as(CAROL), `households/${H}`), { name: 'Hack' }));
    await assertFails(updateDoc(doc(as(ALICE), `households/${H}`), { rentDueDay: 40 }));
    await assertFails(updateDoc(doc(as(ALICE), `households/${H}`), { createdAt: 2 }));
  });

  it('lets a member invite one user, denies an outsider joining or inviting several', async () => {
    await seedHousehold();
    await assertFails(updateDoc(doc(as(CAROL), `households/${H}`), { memberIds: arrayUnion(CAROL) }));
    await assertFails(updateDoc(doc(as(ALICE), `households/${H}`), { memberIds: arrayUnion(CAROL, 'dave') }));
    await assertSucceeds(updateDoc(doc(as(ALICE), `households/${H}`), { memberIds: arrayUnion(CAROL) }));
    await assertSucceeds(getDoc(doc(as(CAROL), `households/${H}`)));
  });

  it('lets a member leave themself, denies removing someone else or the owner kicking', async () => {
    await seedHousehold();
    await assertFails(updateDoc(doc(as(ALICE), `households/${H}`), { memberIds: arrayRemove(BOB) }));
    await assertFails(updateDoc(doc(as(CAROL), `households/${H}`), { memberIds: arrayRemove(BOB) }));
    await assertSucceeds(updateDoc(doc(as(BOB), `households/${H}`), { memberIds: arrayRemove(BOB) }));
    await assertFails(getDoc(doc(as(BOB), `households/${H}`)));
  });

  it('denies deleting a household', async () => {
    await seedHousehold();
    await assertFails(deleteDoc(doc(as(ALICE), `households/${H}`)));
  });
});

describe('household subcollections: access for every one', () => {
  const docs = {
    agreements: { id: 'x1', householdId: H, version: 1, monthlyRentVnd: 5_000_000, depositVnd: 0, utilitySplitRule: 'Chia đều',
      signaturesByUser: {}, status: 'draft', updatedAt: 1 },
    expenses: { id: 'x1', householdId: H, title: 'Điện', category: 'electricity', amountVnd: 100, paidByUserId: ALICE,
      splitType: 'equal', sharesByUser: { [ALICE]: 50, [BOB]: 50 }, isSettled: false, createdAt: 1 },
    settlements: { id: 'x1', householdId: H, fromUserId: BOB, toUserId: ALICE, amountVnd: 50, settledAt: 1 },
    chores: { id: 'x1', householdId: H, title: 'Rửa bát', assignedUserId: ALICE, rotationOrder: [ALICE, BOB], dayOfWeek: 2,
      isCompleted: false, updatedAt: 1 },
    chore_logs: { id: 'x1', householdId: H, choreId: 'c', choreTitle: 'Rửa bát', completedByUserId: ALICE, completedAt: 1 },
    notes: { id: 'x1', householdId: H, authorId: ALICE, content: 'Hi', isPinned: false, createdAt: 1 },
    shopping_items: { id: 'x1', householdId: H, name: 'Giấy', quantity: '1', isChecked: false, addedByUserId: ALICE, createdAt: 1 },
    polls: { id: 'x1', householdId: H, question: 'Ăn gì?', options: ['A', 'B'], votesByUser: {}, createdAt: 1 },
  };

  for (const [name, data] of Object.entries(docs)) {
    it(`${name}: members read and list, outsiders and anonymous do not`, async () => {
      await seedHousehold([[sub(name, 'x1'), data]]);
      await assertSucceeds(getDoc(doc(as(BOB), sub(name, 'x1'))));
      await assertSucceeds(getDocs(collection(as(BOB), `households/${H}/${name}`)));
      await assertFails(getDoc(doc(as(CAROL), sub(name, 'x1'))));
      await assertFails(getDocs(collection(as(CAROL), `households/${H}/${name}`)));
      await assertFails(getDoc(doc(anon(), sub(name, 'x1'))));
    });

    it(`${name}: an outsider cannot create`, async () => {
      await seedHousehold();
      await assertFails(setDoc(doc(as(CAROL), sub(name, 'x1')), { ...data, completedByUserId: CAROL, authorId: CAROL, addedByUserId: CAROL }));
    });
  }

  it('runs the exact ordered queries the app uses', async () => {
    await seedHousehold();
    const q = (name, field) => query(collection(as(ALICE), `households/${H}/${name}`), orderBy(field, 'desc'));
    await assertSucceeds(getDocs(q('agreements', 'version')));
    await assertSucceeds(getDocs(q('expenses', 'createdAt')));
    await assertSucceeds(getDocs(q('settlements', 'settledAt')));
    await assertSucceeds(getDocs(q('chores', 'dayOfWeek')));
    await assertSucceeds(getDocs(q('chore_logs', 'completedAt')));
    await assertSucceeds(getDocs(q('notes', 'createdAt')));
    await assertSucceeds(getDocs(q('shopping_items', 'createdAt')));
    await assertSucceeds(getDocs(q('polls', 'createdAt')));
  });
});

describe('agreements', () => {
  const agreement = (extra = {}) => ({
    id: 'a1', householdId: H, version: 1, monthlyRentVnd: 5_000_000, depositVnd: 1_000_000, utilitySplitRule: 'Chia đều',
    quietHours: '22:30', overnightGuestPolicy: 'x', petPolicy: 'x', signaturesByUser: {}, status: 'draft', updatedAt: 1, ...extra,
  });
  const path = sub('agreements', 'a1');

  it('lets a member create a draft or a pending next version, denies self-activation or bad terms', async () => {
    await seedHousehold();
    await assertSucceeds(setDoc(doc(as(ALICE), path), agreement()));
    await assertSucceeds(setDoc(doc(as(ALICE), sub('agreements', 'a2')), agreement({ id: 'a2', version: 2, status: 'pending_signatures' })));
    await assertFails(setDoc(doc(as(ALICE), sub('agreements', 'a3')), agreement({ id: 'a3', status: 'active' })));
    await assertFails(setDoc(doc(as(ALICE), sub('agreements', 'a4')), agreement({ id: 'a4', signaturesByUser: { [ALICE]: 'sig' } })));
    await assertFails(setDoc(doc(as(ALICE), sub('agreements', 'a5')), agreement({ id: 'a5', monthlyRentVnd: 0 })));
    await assertFails(setDoc(doc(as(CAROL), sub('agreements', 'a6')), agreement({ id: 'a6' })));
  });

  it('lets a member edit the terms of a draft and resets signatures; denies on active', async () => {
    await seedHousehold([[path, agreement({ status: 'pending_signatures', signaturesByUser: { [ALICE]: 'sig' } })],
      [sub('agreements', 'act'), agreement({ id: 'act', status: 'active', signaturesByUser: { [ALICE]: 's', [BOB]: 's' } })]]);
    await assertSucceeds(setDoc(doc(as(BOB), path), agreement({ status: 'pending_signatures', monthlyRentVnd: 6_000_000, updatedAt: 2 })));
    await assertFails(setDoc(doc(as(BOB), sub('agreements', 'act')), agreement({ id: 'act', status: 'pending_signatures', monthlyRentVnd: 1 })));
    await assertFails(setDoc(doc(as(CAROL), path), agreement({ status: 'pending_signatures', monthlyRentVnd: 6_000_000 })));
  });

  it('lets each member sign only for themself; active only when everyone signed', async () => {
    await seedHousehold([[path, agreement({ status: 'pending_signatures' })]]);
    const sig = (uid, sigs, status) => updateDoc(doc(as(uid), path), { signaturesByUser: sigs, status, updatedAt: 2 });
    await assertFails(sig(ALICE, { [BOB]: 'forged' }, 'pending_signatures'));
    await assertFails(sig(ALICE, { [ALICE]: 'sig' }, 'active'));
    await assertSucceeds(sig(ALICE, { [ALICE]: 'sig' }, 'pending_signatures'));
    await assertFails(sig(CAROL, { [ALICE]: 'sig', [CAROL]: 'sig' }, 'pending_signatures'));
    await assertSucceeds(sig(BOB, { [ALICE]: 'sig', [BOB]: 'sig2' }, 'active'));
    await assertFails(sig(BOB, { [ALICE]: 'tampered', [BOB]: 'sig2' }, 'active'));
  });

  it('denies deleting an agreement', async () => {
    await seedHousehold([[path, agreement()]]);
    await assertFails(deleteDoc(doc(as(ALICE), path)));
  });
});

describe('expenses and settlements', () => {
  const expense = (extra = {}) => ({
    id: 'e1', householdId: H, title: 'Điện', category: 'electricity', amountVnd: 100, paidByUserId: BOB, splitType: 'equal',
    sharesByUser: { [ALICE]: 50, [BOB]: 50 }, isSettled: false, createdAt: 1, ...extra,
  });

  it('lets a member add an expense paid by any member, denies foreign payer or shares', async () => {
    await seedHousehold();
    await assertSucceeds(setDoc(doc(as(ALICE), sub('expenses', 'e1')), expense()));
    await assertFails(setDoc(doc(as(ALICE), sub('expenses', 'e2')), expense({ id: 'e2', paidByUserId: CAROL })));
    await assertFails(setDoc(doc(as(ALICE), sub('expenses', 'e3')), expense({ id: 'e3', sharesByUser: { [CAROL]: 100 } })));
    await assertFails(setDoc(doc(as(ALICE), sub('expenses', 'e4')), expense({ id: 'e4', amountVnd: 0 })));
    await assertFails(setDoc(doc(as(ALICE), sub('expenses', 'e5')), expense({ id: 'e5', isSettled: true })));
  });

  it('lets a member delete an expense, denies outsiders and updates', async () => {
    await seedHousehold([[sub('expenses', 'e1'), expense()]]);
    await assertFails(updateDoc(doc(as(ALICE), sub('expenses', 'e1')), { amountVnd: 1 }));
    await assertFails(deleteDoc(doc(as(CAROL), sub('expenses', 'e1'))));
    await assertSucceeds(deleteDoc(doc(as(BOB), sub('expenses', 'e1'))));
  });

  it('lets a member record a settlement between two members, immutable afterwards', async () => {
    await seedHousehold();
    const s = (extra = {}) => ({ id: 's1', householdId: H, fromUserId: BOB, toUserId: ALICE, amountVnd: 50, settledAt: 1, ...extra });
    await assertSucceeds(setDoc(doc(as(ALICE), sub('settlements', 's1')), s()));
    await assertFails(setDoc(doc(as(ALICE), sub('settlements', 's2')), s({ id: 's2', toUserId: BOB })));
    await assertFails(setDoc(doc(as(ALICE), sub('settlements', 's3')), s({ id: 's3', toUserId: CAROL })));
    await assertFails(setDoc(doc(as(CAROL), sub('settlements', 's4')), s({ id: 's4' })));
    await assertFails(updateDoc(doc(as(ALICE), sub('settlements', 's1')), { amountVnd: 1 }));
    await assertFails(deleteDoc(doc(as(ALICE), sub('settlements', 's1'))));
  });
});

describe('chores and chore_logs', () => {
  const chore = (extra = {}) => ({
    id: 'c1', householdId: H, title: 'Rửa bát', assignedUserId: ALICE, rotationOrder: [ALICE, BOB], dayOfWeek: 2,
    isCompleted: false, proofImageUrl: null, updatedAt: 1, ...extra,
  });

  it('lets a member create a chore, denies a bad day, start assignee or outsider', async () => {
    await seedHousehold();
    await assertSucceeds(setDoc(doc(as(ALICE), sub('chores', 'c1')), chore()));
    await assertFails(setDoc(doc(as(ALICE), sub('chores', 'c2')), chore({ id: 'c2', dayOfWeek: 9 })));
    await assertFails(setDoc(doc(as(ALICE), sub('chores', 'c3')), chore({ id: 'c3', assignedUserId: BOB })));
    await assertFails(setDoc(doc(as(CAROL), sub('chores', 'c4')), chore({ id: 'c4' })));
  });

  it('completes a chore (rotation + log in one commit), denies foreign assignee or log author', async () => {
    await seedHousehold([[sub('chores', 'c1'), chore()]]);
    const rotate = { assignedUserId: BOB, proofImageUrl: 'http://p', updatedAt: 2 };
    await assertFails(updateDoc(doc(as(ALICE), sub('chores', 'c1')), { assignedUserId: CAROL }));
    await assertFails(updateDoc(doc(as(ALICE), sub('chores', 'c1')), { title: 'x' }));
    await assertFails(updateDoc(doc(as(CAROL), sub('chores', 'c1')), rotate));
    await assertSucceeds(updateDoc(doc(as(ALICE), sub('chores', 'c1')), rotate));
    const log = (uid) => ({ id: 'l1', householdId: H, choreId: 'c1', choreTitle: 'x', completedByUserId: uid, completedAt: 2 });
    await assertFails(setDoc(doc(as(ALICE), sub('chore_logs', 'l1')), log(BOB)));
    await assertSucceeds(setDoc(doc(as(ALICE), sub('chore_logs', 'l1')), log(ALICE)));
    await assertFails(updateDoc(doc(as(ALICE), sub('chore_logs', 'l1')), { choreTitle: 'y' }));
    await assertFails(deleteDoc(doc(as(ALICE), sub('chore_logs', 'l1'))));
  });

  it('lets a member delete a chore, denies outsiders', async () => {
    await seedHousehold([[sub('chores', 'c1'), chore()]]);
    await assertFails(deleteDoc(doc(as(CAROL), sub('chores', 'c1'))));
    await assertSucceeds(deleteDoc(doc(as(BOB), sub('chores', 'c1'))));
  });
});

describe('notes, shopping_items, polls', () => {
  const note = (uid, extra = {}) => ({ id: 'n1', householdId: H, authorId: uid, content: 'Hi', isPinned: false, createdAt: 1, ...extra });
  const item = (uid, extra = {}) => ({ id: 'i1', householdId: H, name: 'Giấy', quantity: '1', isChecked: false, addedByUserId: uid, createdAt: 1, ...extra });
  const poll = (extra = {}) => ({ id: 'p1', householdId: H, question: 'Ăn gì?', options: ['A', 'B', 'C'], votesByUser: {}, createdAt: 1, ...extra });

  it('notes: author must be the caller; members delete; no edits', async () => {
    await seedHousehold();
    await assertSucceeds(setDoc(doc(as(ALICE), sub('notes', 'n1')), note(ALICE)));
    await assertFails(setDoc(doc(as(ALICE), sub('notes', 'n2')), note(BOB, { id: 'n2' })));
    await assertFails(setDoc(doc(as(CAROL), sub('notes', 'n3')), note(CAROL, { id: 'n3' })));
    await assertFails(updateDoc(doc(as(ALICE), sub('notes', 'n1')), { content: 'edit' }));
    await assertSucceeds(deleteDoc(doc(as(BOB), sub('notes', 'n1'))));
  });

  it('shopping_items: adder must be the caller; members toggle isChecked only; outsiders denied', async () => {
    await seedHousehold();
    await assertSucceeds(setDoc(doc(as(ALICE), sub('shopping_items', 'i1')), item(ALICE)));
    await assertFails(setDoc(doc(as(ALICE), sub('shopping_items', 'i2')), item(BOB, { id: 'i2' })));
    await assertSucceeds(updateDoc(doc(as(BOB), sub('shopping_items', 'i1')), { isChecked: true }));
    await assertFails(updateDoc(doc(as(BOB), sub('shopping_items', 'i1')), { name: 'x' }));
    await assertFails(updateDoc(doc(as(CAROL), sub('shopping_items', 'i1')), { isChecked: false }));
    await assertFails(deleteDoc(doc(as(CAROL), sub('shopping_items', 'i1'))));
    await assertSucceeds(deleteDoc(doc(as(BOB), sub('shopping_items', 'i1'))));
  });

  it('polls: members create, vote only for themself on an existing option', async () => {
    await seedHousehold();
    await assertSucceeds(setDoc(doc(as(ALICE), sub('polls', 'p1')), poll()));
    await assertFails(setDoc(doc(as(ALICE), sub('polls', 'p2')), poll({ id: 'p2', options: ['A'] })));
    await assertFails(setDoc(doc(as(ALICE), sub('polls', 'p3')), poll({ id: 'p3', votesByUser: { [ALICE]: 0 } })));
    await assertSucceeds(updateDoc(doc(as(BOB), sub('polls', 'p1')), { [`votesByUser.${BOB}`]: 2 }));
    await assertSucceeds(updateDoc(doc(as(BOB), sub('polls', 'p1')), { [`votesByUser.${BOB}`]: 0 }));
    await assertFails(updateDoc(doc(as(BOB), sub('polls', 'p1')), { [`votesByUser.${ALICE}`]: 1 }));
    await assertFails(updateDoc(doc(as(BOB), sub('polls', 'p1')), { [`votesByUser.${BOB}`]: 3 }));
    await assertFails(updateDoc(doc(as(CAROL), sub('polls', 'p1')), { [`votesByUser.${CAROL}`]: 1 }));
    await assertFails(deleteDoc(doc(as(ALICE), sub('polls', 'p1'))));
  });
});
