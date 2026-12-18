import { after, afterEach, before, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  addDoc, collection, doc, getDoc, getDocs, query, serverTimestamp, setDoc, updateDoc, where, writeBatch,
} from 'firebase/firestore';
import {
  ALICE, BOB, CAROL, callDoc, callLogMessage, convDoc, convId, matchEntry, newEnv, seed,
} from './helpers.js';

let env;
before(async () => { env = await newEnv(); });
after(async () => { await env.cleanup(); });
afterEach(async () => { await env.clearFirestore(); });

const as = (uid) => env.authenticatedContext(uid).firestore();
const cid = convId(ALICE, BOB);
const base = [matchEntry(ALICE, BOB), [`conversations/${cid}`, convDoc(ALICE, BOB)]];
const newCall = (caller, callee, extra = {}) => ({ ...callDoc(caller, callee, extra), createdAt: serverTimestamp() });
const END = { endedBy: ALICE, endReason: 'hung_up', endedAt: serverTimestamp(), durationSec: 0, logWritten: true };
// An accepted call was answered a minute ago (answeredAt is what bounds the duration a client may claim).
const answeredAgo = (seconds = 60) => new Date(Date.now() - seconds * 1000);
const acceptedCall = (extra = {}) => callDoc(ALICE, BOB, { status: 'accepted', answeredAt: answeredAgo(), ...extra });

describe('calls: create', () => {
  it('allows the caller to create a ringing call in their conversation', async () => {
    await seed(env, base);
    await assertSucceeds(setDoc(doc(as(ALICE), 'calls/c1'), newCall(ALICE, BOB)));
  });

  it('denies creating as someone else, to oneself, or already accepted', async () => {
    await seed(env, base);
    await assertFails(setDoc(doc(as(CAROL), 'calls/c1'), newCall(ALICE, BOB)));
    await assertFails(setDoc(doc(as(ALICE), 'calls/c1'), newCall(ALICE, ALICE)));
    await assertFails(setDoc(doc(as(ALICE), 'calls/c1'), newCall(ALICE, BOB, { status: 'accepted' })));
  });

  it('denies a call outside the conversation of the pair', async () => {
    await seed(env, base);
    await assertFails(setDoc(doc(as(ALICE), 'calls/c1'), newCall(ALICE, CAROL, { conversationId: cid })));
    await assertFails(setDoc(doc(as(ALICE), 'calls/c1'), newCall(ALICE, BOB, { conversationId: 'conv_missing' })));
  });

  it('denies a call when the pair is no longer matched', async () => {
    await seed(env, [[`conversations/${cid}`, convDoc(ALICE, BOB)]]);
    await assertFails(setDoc(doc(as(ALICE), 'calls/c1'), newCall(ALICE, BOB)));
  });

  it('denies a call when either user blocked the other', async () => {
    await seed(env, [...base, [`blocks/${BOB}_${ALICE}`, { blockerId: BOB, blockedUserId: ALICE }]]);
    await assertFails(setDoc(doc(as(ALICE), 'calls/c1'), newCall(ALICE, BOB)));
    await env.clearFirestore();
    await seed(env, [...base, [`blocks/${ALICE}_${BOB}`, { blockerId: ALICE, blockedUserId: BOB }]]);
    await assertFails(setDoc(doc(as(ALICE), 'calls/c1'), newCall(ALICE, BOB)));
  });

  it('denies a client-chosen creation time or a log already written', async () => {
    await seed(env, base);
    await assertFails(setDoc(doc(as(ALICE), 'calls/c1'), callDoc(ALICE, BOB)));
    await assertFails(setDoc(doc(as(ALICE), 'calls/c1'), newCall(ALICE, BOB, { logWritten: true })));
  });
});

describe('calls: read', () => {
  it('allows the two participants and denies an outsider', async () => {
    await seed(env, [['calls/c1', callDoc(ALICE, BOB)]]);
    await assertSucceeds(getDoc(doc(as(ALICE), 'calls/c1')));
    await assertSucceeds(getDoc(doc(as(BOB), 'calls/c1')));
    await assertFails(getDoc(doc(as(CAROL), 'calls/c1')));
  });

  it('allows the callee to list their ringing calls and denies listing someone else\'s', async () => {
    await seed(env, [['calls/c1', callDoc(ALICE, BOB)]]);
    const ringing = (uid) => query(collection(as(uid), 'calls'), where('calleeId', '==', uid), where('status', '==', 'ringing'));
    await assertSucceeds(getDocs(ringing(BOB)));
    await assertFails(getDocs(query(collection(as(CAROL), 'calls'), where('calleeId', '==', BOB))));
  });
});

describe('calls: callee transitions', () => {
  it('allows accepting with an answer and denies the caller doing so', async () => {
    await seed(env, [['calls/c1', callDoc(ALICE, BOB)]]);
    const accept = { status: 'accepted', answerSdp: 'v=0 answer', calleeCameraOn: true, answeredAt: serverTimestamp() };
    await assertFails(updateDoc(doc(as(ALICE), 'calls/c1'), accept));
    await assertSucceeds(updateDoc(doc(as(BOB), 'calls/c1'), accept));
  });

  it('denies accepting with a client-chosen answer time (it bounds the claimable duration)', async () => {
    await seed(env, [['calls/c1', callDoc(ALICE, BOB)]]);
    await assertFails(updateDoc(doc(as(BOB), 'calls/c1'),
      { status: 'accepted', answerSdp: 'v=0 answer', calleeCameraOn: false, answeredAt: answeredAgo(36000) }));
  });

  it('allows declining and busy, denies cancelled/missed by the callee', async () => {
    await seed(env, [['calls/c1', callDoc(ALICE, BOB)], ['calls/c2', callDoc(ALICE, BOB)], ['calls/c3', callDoc(ALICE, BOB)]]);
    const end = (status) => ({ ...END, endedBy: BOB, status });
    await assertSucceeds(updateDoc(doc(as(BOB), 'calls/c1'), end('declined')));
    await assertSucceeds(updateDoc(doc(as(BOB), 'calls/c2'), end('busy')));
    await assertFails(updateDoc(doc(as(BOB), 'calls/c3'), end('missed')));
    await assertFails(updateDoc(doc(as(BOB), 'calls/c3'), end('cancelled')));
  });

  it('allows ending an accepted call, denies it naming someone else as endedBy', async () => {
    await seed(env, [['calls/c1', acceptedCall()]]);
    await assertFails(updateDoc(doc(as(BOB), 'calls/c1'), { ...END, endedBy: ALICE, status: 'ended' }));
    await assertSucceeds(updateDoc(doc(as(BOB), 'calls/c1'), { ...END, endedBy: BOB, status: 'ended' }));
  });

  it('denies any change once the call is terminal and denies changing the parties', async () => {
    await seed(env, [['calls/c1', callDoc(ALICE, BOB, { status: 'ended', logWritten: true, endedBy: ALICE, answeredAt: answeredAgo() })], ['calls/c2', callDoc(ALICE, BOB)]]);
    await assertFails(updateDoc(doc(as(BOB), 'calls/c1'), { ...END, endedBy: BOB, status: 'ended' }));
    await assertFails(updateDoc(doc(as(BOB), 'calls/c1'), { calleeCameraOn: true }));
    await assertFails(updateDoc(doc(as(BOB), 'calls/c2'), { calleeId: CAROL }));
  });

  it('denies an outsider any update', async () => {
    await seed(env, [['calls/c1', callDoc(ALICE, BOB)]]);
    await assertFails(updateDoc(doc(as(CAROL), 'calls/c1'), { ...END, endedBy: CAROL, status: 'declined' }));
  });
});

describe('calls: caller transitions', () => {
  it('allows missing or cancelling a ringing call, denies declined by the caller', async () => {
    await seed(env, [['calls/c1', callDoc(ALICE, BOB)], ['calls/c2', callDoc(ALICE, BOB)], ['calls/c3', callDoc(ALICE, BOB)]]);
    await assertSucceeds(updateDoc(doc(as(ALICE), 'calls/c1'), { ...END, status: 'missed' }));
    await assertSucceeds(updateDoc(doc(as(ALICE), 'calls/c2'), { ...END, status: 'cancelled', logWritten: false }));
    await assertFails(updateDoc(doc(as(ALICE), 'calls/c3'), { ...END, status: 'declined' }));
  });

  it('allows ending an accepted call and denies missing one that was accepted', async () => {
    await seed(env, [['calls/c1', acceptedCall()], ['calls/c2', acceptedCall()]]);
    await assertFails(updateDoc(doc(as(ALICE), 'calls/c2'), { ...END, status: 'missed' }));
    await assertSucceeds(updateDoc(doc(as(ALICE), 'calls/c1'), { ...END, status: 'ended' }));
  });

  it('allows a new offer while ringing only', async () => {
    await seed(env, [['calls/c1', callDoc(ALICE, BOB)], ['calls/c2', acceptedCall()]]);
    await assertSucceeds(updateDoc(doc(as(ALICE), 'calls/c1'), { offerSdp: 'v=0 new' }));
    await assertFails(updateDoc(doc(as(ALICE), 'calls/c2'), { offerSdp: 'v=0 new' }));
  });

  it('lets each side switch only its own camera flag', async () => {
    await seed(env, [['calls/c1', acceptedCall()]]);
    await assertSucceeds(updateDoc(doc(as(ALICE), 'calls/c1'), { callerCameraOn: true }));
    await assertFails(updateDoc(doc(as(ALICE), 'calls/c1'), { calleeCameraOn: true }));
    await assertSucceeds(updateDoc(doc(as(BOB), 'calls/c1'), { calleeCameraOn: true }));
    await assertFails(updateDoc(doc(as(BOB), 'calls/c1'), { callerCameraOn: false }));
  });
});

describe('calls: claimed duration', () => {
  it('allows a duration within the time since the call was answered, denies more', async () => {
    await seed(env, [['calls/c1', acceptedCall()], ['calls/c2', acceptedCall()]]);
    await assertSucceeds(updateDoc(doc(as(ALICE), 'calls/c1'), { ...END, status: 'ended', durationSec: 58 }));
    await assertFails(updateDoc(doc(as(ALICE), 'calls/c2'), { ...END, status: 'ended', durationSec: 3600 }));
  });

  it('denies a duration on a call nobody answered, and a negative one', async () => {
    await seed(env, [['calls/c1', callDoc(ALICE, BOB)], ['calls/c2', callDoc(ALICE, BOB)], ['calls/c3', acceptedCall()]]);
    await assertFails(updateDoc(doc(as(ALICE), 'calls/c1'), { ...END, status: 'missed', durationSec: 30 }));
    await assertFails(updateDoc(doc(as(BOB), 'calls/c2'), { ...END, endedBy: BOB, status: 'declined', durationSec: 30 }));
    await assertFails(updateDoc(doc(as(ALICE), 'calls/c3'), { ...END, status: 'ended', durationSec: -1 }));
  });
});

describe('calls: ICE candidates', () => {
  const cand = { sdpMid: '0', sdpMLineIndex: 0, sdp: 'candidate:1 1 udp 1 1.2.3.4 5 typ host' };
  const seedCall = (extra = {}) => seed(env, [['calls/c1', callDoc(ALICE, BOB, extra)]]);

  it('lets the caller write callerCandidates only and the callee calleeCandidates only', async () => {
    await seedCall();
    await assertSucceeds(addDoc(collection(as(ALICE), 'calls/c1/callerCandidates'), cand));
    await assertFails(addDoc(collection(as(BOB), 'calls/c1/callerCandidates'), cand));
    await assertSucceeds(addDoc(collection(as(BOB), 'calls/c1/calleeCandidates'), cand));
    await assertFails(addDoc(collection(as(ALICE), 'calls/c1/calleeCandidates'), cand));
  });

  it('lets both participants read candidates and denies an outsider', async () => {
    await seedCall();
    await seed(env, [['calls/c1/callerCandidates/k1', cand]]);
    await assertSucceeds(getDocs(collection(as(ALICE), 'calls/c1/callerCandidates')));
    await assertSucceeds(getDocs(collection(as(BOB), 'calls/c1/callerCandidates')));
    await assertFails(getDocs(collection(as(CAROL), 'calls/c1/callerCandidates')));
  });

  it('denies writing candidates to a finished call or changing one', async () => {
    await seedCall({ status: 'ended', logWritten: true });
    await assertFails(addDoc(collection(as(ALICE), 'calls/c1/callerCandidates'), cand));
    await env.clearFirestore();
    await seedCall();
    await seed(env, [['calls/c1/callerCandidates/k1', cand]]);
    await assertFails(updateDoc(doc(as(ALICE), 'calls/c1/callerCandidates/k1'), { sdp: 'x' }));
  });
});

describe('call-log chat messages', () => {
  const msgPath = (callId) => `conversations/${cid}/messages/call_${callId}`;

  it('allows a participant to write the log row together with the call ending', async () => {
    await seed(env, [...base, ['calls/c1', acceptedCall()]]);
    const db = as(ALICE);
    const batch = writeBatch(db);
    batch.update(doc(db, 'calls/c1'), { ...END, status: 'ended' });
    batch.set(doc(db, msgPath('c1')), callLogMessage('c1', cid, ALICE));
    await assertSucceeds(batch.commit());
  });

  it('denies a call-log row without the call being finished, with the wrong id, or by an outsider', async () => {
    await seed(env, [...base, ['calls/c1', acceptedCall()]]);
    await assertFails(setDoc(doc(as(ALICE), msgPath('c1')), callLogMessage('c1', cid, ALICE)));
    await assertFails(setDoc(doc(as(ALICE), `conversations/${cid}/messages/other`), callLogMessage('c1', cid, ALICE)));
    await assertFails(setDoc(doc(as(CAROL), msgPath('c1')), callLogMessage('c1', cid, CAROL)));
  });

  it('denies a second row for the same call (create over an existing row is an update)', async () => {
    await seed(env, [...base, ['calls/c1', callDoc(ALICE, BOB, { status: 'ended', logWritten: true, endedBy: ALICE, answeredAt: answeredAgo() })],
      [msgPath('c1'), callLogMessage('c1', cid, ALICE)]]);
    await assertFails(setDoc(doc(as(BOB), msgPath('c1')), callLogMessage('c1', cid, BOB)));
  });

  it('denies a call row that names no call of this conversation', async () => {
    await seed(env, [...base, ['calls/c1', callDoc(ALICE, BOB, { status: 'ended', logWritten: true, endedBy: ALICE, answeredAt: answeredAgo(), conversationId: 'conv_other' })]]);
    await assertFails(setDoc(doc(as(ALICE), msgPath('c1')), callLogMessage('c1', cid, ALICE)));
  });

  // The row restates the call document: each field a client could spoof is checked against it.
  const finishWith = async (message, call = acceptedCall(), end = { ...END, status: 'ended', durationSec: 30 }) => {
    await seed(env, [...base, ['calls/c1', call]]);
    const db = as(ALICE);
    const batch = writeBatch(db);
    batch.update(doc(db, 'calls/c1'), end);
    batch.set(doc(db, msgPath('c1')), message);
    return batch.commit();
  };
  const row = (extra = {}) => callLogMessage('c1', cid, ALICE, { durationSec: 30, content: 'Cuộc gọi thoại · 0:30', ...extra });

  it('allows the row that restates the call', async () => {
    await assertSucceeds(finishWith(row()));
  });

  it('allows a sub-second accepted call as completed, denies it as missed', async () => {
    await assertSucceeds(finishWith(row({ durationSec: 0, content: 'Cuộc gọi thoại · 0:00' }), acceptedCall(), { ...END, status: 'ended' }));
    await env.clearFirestore();
    await assertFails(finishWith(row({ durationSec: 0, outcome: 'missed' }), acceptedCall(), { ...END, status: 'ended' }));
  });

  it('denies a row with another call type, outcome or duration than the call', async () => {
    await assertFails(finishWith(row({ callType: 'video' })));
    await env.clearFirestore();
    await assertFails(finishWith(row({ outcome: 'missed' })));
    await env.clearFirestore();
    await assertFails(finishWith(row({ durationSec: 600 })));
  });

  it('denies a completed row for a call nobody answered', async () => {
    await assertFails(finishWith(row({ durationSec: 0 }), callDoc(ALICE, BOB), { ...END, status: 'missed' }));
    await env.clearFirestore();
    await assertSucceeds(finishWith(
      row({ durationSec: 0, outcome: 'missed', content: 'Cuộc gọi nhỡ' }), callDoc(ALICE, BOB), { ...END, status: 'missed' },
    ));
  });

  it('denies a row with oversized content', async () => {
    await assertFails(finishWith(row({ content: 'x'.repeat(500) })));
  });

  it('denies a row written by someone who did not end the call', async () => {
    await seed(env, [...base, ['calls/c1', acceptedCall()]]);
    const db = as(ALICE);
    const batch = writeBatch(db);
    batch.update(doc(db, 'calls/c1'), { ...END, status: 'ended', durationSec: 30 });
    batch.set(doc(db, msgPath('c1')), row({ senderId: BOB }));
    await assertFails(batch.commit());
  });
});
