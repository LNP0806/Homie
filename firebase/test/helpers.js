import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, resolve } from 'node:path';
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';

const rulesPath = resolve(dirname(fileURLToPath(import.meta.url)), '../../firestore.rules');

export const ALICE = 'alice';
export const BOB = 'bob';
export const CAROL = 'carol';

export const pair = (a, b) => (a < b ? `${a}_${b}` : `${b}_${a}`);
export const matchId = (a, b) => `match_${pair(a, b)}`;
export const convId = (a, b) => `conv_${pair(a, b)}`;

export async function newEnv() {
  return initializeTestEnvironment({
    projectId: 'demo-homie',
    firestore: { rules: readFileSync(rulesPath, 'utf8') },
  });
}

/** Writes documents with Security Rules disabled: `docs` is a list of [path, data]. */
export async function seed(env, docs) {
  const { doc, setDoc } = await import('firebase/firestore');
  await env.withSecurityRulesDisabled(async (ctx) => {
    for (const [path, data] of docs) await setDoc(doc(ctx.firestore(), path), data);
  });
}

export const swipe = (from, to, action = 'like') => [
  `swipes/${from}_${to}`,
  { id: `${from}_${to}`, fromUserId: from, toUserId: to, action, createdAt: 1 },
];

export const matchDoc = (a, b, extra = {}) => ({
  id: matchId(a, b),
  userIds: [a, b].sort(),
  compatibilityScore: 80,
  createdAt: 1,
  ...extra,
});

export const matchEntry = (a, b) => [`matches/${matchId(a, b)}`, matchDoc(a, b)];

export const convDoc = (a, b) => ({
  id: convId(a, b),
  participantIds: [a, b].sort(),
  isGroup: false,
  title: '',
  lastMessage: '',
  lastMessageTimestamp: 1,
});

export const requestDoc = (from, to, status = 'pending') => ({
  id: 'r1',
  fromUserId: from,
  toUserId: to,
  compatibilityScore: 70,
  message: '',
  status,
  createdAt: 1,
});

export const messageDoc = (conversationId, senderId, extra = {}) => ({
  id: 'm1',
  conversationId,
  senderId,
  type: 'text',
  content: 'Chào bạn',
  isRecalled: false,
  seenBy: [senderId],
  createdAt: 1,
  ...extra,
});

export const appointmentDoc = (host, guest, status = 'pending', extra = {}) => ({
  id: 'a1',
  listingId: '',
  hostUserId: host,
  guestUserId: guest,
  scheduledAt: Date.now() + 86_400_000,
  location: 'Quận 7',
  note: '',
  status,
  checkedIn: false,
  outcomeNote: '',
  ...extra,
});

export const squadDoc = (leader, members, extra = {}) => ({
  id: 's1',
  name: 'Nhóm Q7',
  leaderId: leader,
  memberIds: members,
  pinnedListingIds: [],
  status: 'searching',
  createdAt: 1,
  ...extra,
});

export const reviewDoc = (from, target, extra = {}) => ({
  id: 'rv1',
  fromUserId: from,
  targetUserId: target,
  cleanlinessRating: 5,
  punctualityRating: 4,
  respectRating: 5,
  communicationRating: 3,
  reliabilityRating: 1,
  comment: 'Ổn',
  createdAt: 1,
  ...extra,
});

export const callDoc = (caller, callee, extra = {}) => ({
  id: 'c1',
  callerId: caller,
  calleeId: callee,
  conversationId: convId(caller, callee),
  pairKey: pair(caller, callee),
  type: 'voice',
  status: 'ringing',
  offerSdp: 'v=0 offer',
  answerSdp: '',
  callerCameraOn: false,
  calleeCameraOn: false,
  answeredAt: null,
  endedAt: null,
  endedBy: '',
  endReason: '',
  durationSec: 0,
  logWritten: false,
  createdAt: 1,
  ...extra,
});

export const callLogMessage = (callId, conversationId, sender, extra = {}) => ({
  id: `call_${callId}`,
  conversationId,
  senderId: sender,
  type: 'call',
  content: 'Cuộc gọi thoại · 0:00',
  callId,
  callType: 'voice',
  outcome: 'completed',
  durationSec: 0,
  isRecalled: false,
  seenBy: [sender],
  createdAt: 1,
  ...extra,
});
