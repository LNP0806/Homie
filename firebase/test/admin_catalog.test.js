import { after, afterEach, before, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { collection, deleteDoc, doc, getDocs, setDoc, updateDoc } from 'firebase/firestore';
import { ALICE, newEnv, seed } from './helpers.js';

let env;
before(async () => { env = await newEnv(); });
after(async () => { await env.cleanup(); });
afterEach(async () => { await env.clearFirestore(); });

const as = (uid) => env.authenticatedContext(uid).firestore();
const ADMIN = 'admin1';
const seedUsers = () => seed(env, [
  [`users/${ADMIN}`, { uid: ADMIN, role: 'admin' }],
  [`users/${ALICE}`, { uid: ALICE, role: 'user' }],
]);

for (const [name, data] of [
  ['categories', { id: 'c1', type: 'amenity', name: 'Wifi', isActive: true }],
  ['templates', { id: 'c1', name: 'Mẫu 1', description: '', defaultUtilitySplitRule: 'Chia đều' }],
]) {
  describe(name, () => {
    it('lets every signed-in user list the collection, denies unauthenticated', async () => {
      await seedUsers();
      await seed(env, [[`${name}/c1`, data]]);
      await assertSucceeds(getDocs(collection(as(ALICE), name)));
      await assertSucceeds(getDocs(collection(as(ADMIN), name)));
      await assertFails(getDocs(collection(env.unauthenticatedContext().firestore(), name)));
    });

    it('lets only an admin create, update and delete', async () => {
      await seedUsers();
      await assertFails(setDoc(doc(as(ALICE), `${name}/c1`), data));
      await assertSucceeds(setDoc(doc(as(ADMIN), `${name}/c1`), data));
      await assertFails(updateDoc(doc(as(ALICE), `${name}/c1`), { name: 'x' }));
      await assertSucceeds(updateDoc(doc(as(ADMIN), `${name}/c1`), { name: 'x' }));
      await assertFails(deleteDoc(doc(as(ALICE), `${name}/c1`)));
      await assertSucceeds(deleteDoc(doc(as(ADMIN), `${name}/c1`)));
      await assertFails(setDoc(doc(env.unauthenticatedContext().firestore(), `${name}/c2`), data));
    });
  });
}

describe('users: admin managing another user', () => {
  const ref = (uid, target) => doc(as(uid), `users/${target}`);

  it('lets an admin approve or reject KYC, toggle role and visibility on another user', async () => {
    await seedUsers();
    await assertSucceeds(updateDoc(ref(ADMIN, ALICE), { verificationStatus: 'verified', badges: ['Đã xác minh'] }));
    await assertSucceeds(updateDoc(ref(ADMIN, ALICE), { verificationStatus: 'rejected' }));
    await assertSucceeds(updateDoc(ref(ADMIN, ALICE), { role: 'admin' }));
    await assertSucceeds(updateDoc(ref(ADMIN, ALICE), { isProfileVisible: false, updatedAt: 5 }));
  });

  it('denies an admin changing anything else on another user, or deleting the document', async () => {
    await seedUsers();
    await assertFails(updateDoc(ref(ADMIN, ALICE), { trustScore: 1 }));
    await assertFails(updateDoc(ref(ADMIN, ALICE), { displayName: 'X' }));
    await assertFails(updateDoc(ref(ADMIN, ALICE), { role: 'user', email: 'x@y.z' }));
    await assertFails(deleteDoc(ref(ADMIN, ALICE)));
  });

  it('denies a non-admin changing another user, and a user promoting or verifying themself', async () => {
    await seedUsers();
    await seed(env, [['users/bob1', { uid: 'bob1', role: 'user' }]]);
    await assertFails(updateDoc(ref('bob1', ALICE), { isProfileVisible: false }));
    await assertFails(updateDoc(ref('bob1', ALICE), { verificationStatus: 'verified' }));
    await assertFails(updateDoc(ref(ALICE, ALICE), { role: 'admin' }));
    await assertFails(updateDoc(ref(ALICE, ALICE), { verificationStatus: 'verified' }));
    await assertFails(updateDoc(ref(ALICE, ALICE), { badges: ['Đã xác minh'] }));
  });

  it('lets an admin update a verification request, denies the owner', async () => {
    await seedUsers();
    await seed(env, [['verifications/v1', { id: 'v1', userId: ALICE, status: 'pending' }]]);
    await assertFails(updateDoc(doc(as(ALICE), 'verifications/v1'), { status: 'verified' }));
    await assertSucceeds(updateDoc(doc(as(ADMIN), 'verifications/v1'),
      { status: 'verified', rejectionReason: '', reviewedByAdminId: ADMIN }));
  });

  it('does not crash isAdmin() when caller has no users/{uid} document yet', async () => {
    await seed(env, [['categories/c1', { id: 'c1', type: 'amenity', name: 'Wifi', isActive: true }]]);
    await assertFails(setDoc(doc(as('ghost_user'), 'categories/c2'), { id: 'c2', type: 'amenity', name: 'A', isActive: true }));
    await assertFails(updateDoc(doc(as('ghost_user'), 'categories/c1'), { name: 'Hacked' }));
  });
});
