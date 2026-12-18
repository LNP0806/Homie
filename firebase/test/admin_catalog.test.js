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
