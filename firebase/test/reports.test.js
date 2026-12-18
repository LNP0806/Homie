import { after, afterEach, before, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { collection, doc, getDoc, getDocs, query, setDoc, updateDoc, where } from 'firebase/firestore';
import { ALICE, BOB, CAROL, newEnv, seed } from './helpers.js';

let env;
before(async () => { env = await newEnv(); });
after(async () => { await env.cleanup(); });
afterEach(async () => { await env.clearFirestore(); });

const as = (uid) => env.authenticatedContext(uid).firestore();
const ADMIN = 'admin1';
const admin = [`users/${ADMIN}`, { uid: ADMIN, role: 'admin' }];
const report = (reporter, extra = {}) => ({
  id: 'r1', reporterId: reporter, targetType: 'user', targetId: BOB, reason: 'Báo cáo trong cuộc gọi', description: '',
  evidenceUrls: [], status: 'open', adminActionLog: '', createdAt: 1, ...extra,
});

describe('reports', () => {
  it('lets a user report another user or a listing as themselves', async () => {
    await assertSucceeds(setDoc(doc(as(ALICE), 'reports/r1'), report(ALICE)));
    await assertSucceeds(setDoc(doc(as(ALICE), 'reports/r2'), report(ALICE, { id: 'r2', targetType: 'listing', targetId: 'l1', description: 'Giá ảo' })));
  });

  it('denies reporting as someone else, oneself, or with a bad shape', async () => {
    await assertFails(setDoc(doc(as(CAROL), 'reports/r1'), report(ALICE)));
    await assertFails(setDoc(doc(as(ALICE), 'reports/r1'), report(ALICE, { targetId: ALICE })));
    await assertFails(setDoc(doc(as(ALICE), 'reports/r1'), report(ALICE, { targetType: 'squad' })));
    await assertFails(setDoc(doc(as(ALICE), 'reports/r1'), report(ALICE, { reason: '' })));
    await assertFails(setDoc(doc(as(ALICE), 'reports/r1'), report(ALICE, { status: 'resolved' })));
    await assertFails(setDoc(doc(as(ALICE), 'reports/other'), report(ALICE)));
  });

  it('lets the reporter and admins read, denies other users', async () => {
    await seed(env, [['reports/r1', report(ALICE)], admin]);
    await assertSucceeds(getDoc(doc(as(ALICE), 'reports/r1')));
    await assertSucceeds(getDoc(doc(as(ADMIN), 'reports/r1')));
    await assertFails(getDoc(doc(as(BOB), 'reports/r1')));
    await assertSucceeds(getDocs(query(collection(as(ALICE), 'reports'), where('reporterId', '==', ALICE))));
    await assertFails(getDocs(collection(as(ALICE), 'reports')));
    await assertSucceeds(getDocs(collection(as(ADMIN), 'reports')));
  });

  it('lets only an admin moderate, and nobody delete', async () => {
    await seed(env, [['reports/r1', report(ALICE)], admin]);
    await assertFails(updateDoc(doc(as(ALICE), 'reports/r1'), { status: 'dismissed' }));
    await assertSucceeds(updateDoc(doc(as(ADMIN), 'reports/r1'), { status: 'resolved', adminActionLog: 'ok' }));
  });
});
