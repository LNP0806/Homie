// Seeds two matched users (email/password) and their 1-1 conversation into the LOCAL Firebase emulators
// (project demo-homie) so two Android emulators can call each other. Run `npm run emulators` first.
// Usage: npm run seed:calls
import assert from 'node:assert/strict';

const PROJECT = 'demo-homie';
const AUTH = process.env.AUTH_EMULATOR ?? 'http://127.0.0.1:9099';
const FIRESTORE = process.env.FIRESTORE_EMULATOR ?? 'http://127.0.0.1:8080';
const PASSWORD = 'secret123';

const USERS = [
  { uid: 'calla01', email: 'an.call@homie.test', displayName: 'An Nguyen', gender: 'female', birthYear: 2002 },
  { uid: 'callb01', email: 'binh.call@homie.test', displayName: 'Binh Tran', gender: 'male', birthYear: 2001 },
];

/** Converts a JS value to the Firestore REST typed-value format. */
function toValue(v) {
  if (v === null) return { nullValue: null };
  if (typeof v === 'string') return { stringValue: v };
  if (typeof v === 'boolean') return { booleanValue: v };
  if (typeof v === 'number') return Number.isInteger(v) ? { integerValue: String(v) } : { doubleValue: v };
  if (Array.isArray(v)) return { arrayValue: { values: v.map(toValue) } };
  return { mapValue: { fields: toFields(v) } };
}
const toFields = (obj) => Object.fromEntries(Object.entries(obj).map(([k, v]) => [k, toValue(v)]));

/** Writes a document as the emulator "owner" (bypasses security rules). */
async function put(path, data) {
  const res = await fetch(`${FIRESTORE}/v1/projects/${PROJECT}/databases/(default)/documents/${path}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer owner' },
    body: JSON.stringify({ fields: toFields(data) }),
  });
  assert.ok(res.ok, `PATCH ${path} failed: ${res.status} ${await res.text()}`);
}

async function createUser({ uid, email }) {
  // Admin endpoint of the Auth emulator (Bearer owner) so the uid can be fixed.
  const res = await fetch(`${AUTH}/identitytoolkit.googleapis.com/v1/projects/${PROJECT}/accounts`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer owner' },
    body: JSON.stringify({ localId: uid, email, password: PASSWORD, emailVerified: true }),
  });
  const body = await res.json();
  // Re-running the script is fine: the user already exists.
  assert.ok(res.ok || body?.error?.message === 'EMAIL_EXISTS' || body?.error?.message === 'DUPLICATE_LOCAL_ID',
    `signUp ${email} failed: ${JSON.stringify(body)}`);
}

const now = Date.now();
const [a, b] = USERS.map((u) => u.uid).sort();

for (const u of USERS) {
  await createUser(u);
  await put(`users/${u.uid}`, {
    uid: u.uid, email: u.email, phoneNumber: '', displayName: u.displayName, gender: u.gender, birthYear: u.birthYear,
    avatarUrl: '', photoUrls: [], bio: 'Tài khoản thử nghiệm cuộc gọi', schoolOrCompany: '', hobbies: [],
    role: 'user', verificationStatus: 'verified', badges: [], trustScore: 5.0, isProfileVisible: true,
    fcmToken: '', createdAt: now, updatedAt: now,
  });
  await put(`lifestyle_profiles/${u.uid}`, { uid: u.uid });
}
await put(`matches/match_${a}_${b}`, {
  id: `match_${a}_${b}`, userIds: [a, b], listingId: null, compatibilityScore: 85, createdAt: now,
});
await put(`conversations/conv_${a}_${b}`, {
  id: `conv_${a}_${b}`, participantIds: [a, b], isGroup: false, squadId: null, title: '',
  lastMessage: '', lastMessageTimestamp: now, unreadCountByUser: {},
});

console.log('Seeded. Sign in with:');
for (const u of USERS) console.log(`  ${u.displayName}: ${u.email} / ${PASSWORD}  (uid ${u.uid})`);
console.log(`Conversation: conv_${a}_${b}`);
