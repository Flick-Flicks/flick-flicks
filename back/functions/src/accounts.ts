import { getAuth } from "firebase-admin/auth";
import type { DocumentReference } from "firebase-admin/firestore";
import { region } from "firebase-functions/v1";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { db, functionRegion, groups, invitations, profiles, readGroup, type Group, updateGroup } from "./common";
import { usernameOf } from "./social";

const handles = db.collection("handles");

function credentialsError() {
  return new HttpsError("unauthenticated", "The username or password is incorrect.");
}

export const signInWithUsername = onCall(async request => {
  const { username, password } = request.data ?? {};
  if (typeof username !== "string" || typeof password !== "string" || password.length < 1 || password.length > 4096)
    throw credentialsError();
  let canonicalName: string;
  try { canonicalName = usernameOf(username); }
  catch (error) {
    if (error instanceof HttpsError && error.code === "invalid-argument") throw credentialsError();
    throw error;
  }
  const uid = (await handles.doc(canonicalName).get()).get("uid");
  if (typeof uid !== "string") throw credentialsError();

  const auth = getAuth();
  const user = await auth.getUser(uid).catch((error: { code?: string }) => {
    if (error.code === "auth/user-not-found") throw credentialsError();
    throw error;
  });
  if (!user.email || user.disabled) throw credentialsError();

  const emulator = process.env.FIREBASE_AUTH_EMULATOR_HOST;
  const key = emulator ? "flick-local" : process.env.AUTH_PROJECT_API_KEY;
  if (!key) throw new HttpsError("unavailable", "Username sign-in is unavailable. Sign in with your email.");
  const origin = emulator ? `http://${emulator}/identitytoolkit.googleapis.com` : "https://identitytoolkit.googleapis.com";
  const url = new URL(origin + "/v1/accounts:signInWithPassword");
  url.searchParams.set("key", key);
  const response = await fetch(url, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email: user.email, password, returnSecureToken: true }),
    signal: AbortSignal.timeout(10_000),
  }).catch(() => { throw new HttpsError("unavailable", "Sign-in is temporarily unavailable."); });
  const result = await response.json() as { localId?: string; idToken?: string; error?: { message?: string } };
  if (response.status === 429 || result.error?.message?.startsWith("TOO_MANY_ATTEMPTS"))
    throw new HttpsError("resource-exhausted", "Too many attempts. Try again later.");
  if (!response.ok && ["INVALID_LOGIN_CREDENTIALS", "INVALID_PASSWORD", "EMAIL_NOT_FOUND", "USER_DISABLED"]
    .includes(result.error?.message ?? "")) throw credentialsError();
  if (!response.ok) throw new HttpsError("unavailable", "Sign-in is temporarily unavailable.");
  if (result.localId !== uid || !result.idToken) throw credentialsError();
  const verified = await auth.verifyIdToken(result.idToken).catch(() => { throw credentialsError(); });
  if (verified.uid !== uid || verified.firebase.sign_in_provider !== "password") throw credentialsError();
  return { token: await auth.createCustomToken(uid) };
});

async function removeInvitation(ref: DocumentReference) {
  await db.runTransaction(async tx => {
    const invitation = await tx.get(ref);
    if (!invitation.exists) return;
    if (invitation.get("status") === "PENDING") {
      const group = await tx.get(groups.doc(invitation.get("groupId")));
      if (group.exists) updateGroup(tx, group.ref, { pendingCount: Math.max(0, (group.get("pendingCount") ?? 1) - 1) });
    }
    tx.delete(ref);
  });
}

async function removeMembership(ref: DocumentReference, uid: string) {
  await db.runTransaction(async tx => {
    const snapshot = await tx.get(ref);
    if (!snapshot.exists) return;
    const group = readGroup(snapshot);
    if (!group.members.includes(uid)) return;
    const members = group.members.filter(member => member !== uid);
    const votes = ref.collection("votes").doc(uid);
    const secondRound = ref.collection("rounds").doc("2");
    const secondVotes = secondRound.collection("votes").doc(uid);
    const fields: Partial<Group> = { members, ownerUid: group.ownerUid === uid ? members[0] : group.ownerUid };

    if (group.status === "VOTING" && members.length >= 2) {
      const round = group.round === 2 ? secondRound : ref;
      const tallyRefs = group.movies.map(movie => round.collection("tallies").doc(String(movie.movieId)));
      const [removed, ...tallies] = await tx.getAll(group.round === 2 ? secondVotes : votes, ...tallyRefs);
      const choices = removed.get("choices") ?? {};
      let winner: number | null = null;
      for (const tally of tallies) {
        const liked = choices[tally.id] === "like";
        const remainingLikes = (tally.get("likes") ?? 0) - (liked ? 1 : 0);
        if (liked) tx.set(tally.ref, { likes: remainingLikes });
        if (winner === null && remainingLikes === members.length) winner = Number(tally.id);
      }
      fields.totalVotes = group.totalVotes - Object.keys(choices).length;
      fields.matchedMovieId = winner;
      fields.status = winner !== null ? "MATCHED"
        : fields.totalVotes === members.length * group.movies.length ? "FINISHED_NO_MATCH" : "VOTING";
    } else if (group.status === "VOTING") {
      fields.status = "FINISHED_NO_MATCH";
    }

    tx.delete(votes);
    tx.delete(secondVotes);
    if (members.length) updateGroup(tx, ref, fields);
    else tx.delete(ref);
  });
}

export const cleanDeletedAccount = region(functionRegion).runWith({ failurePolicy: true, timeoutSeconds: 120 }).auth.user().onDelete(async user => {
  const { uid } = user;
  const profile = profiles.doc(uid);
  await db.runTransaction(async tx => {
    const person = await tx.get(profile);
    const username = person.get("username");
    if (typeof username === "string") {
      const handle = await tx.get(handles.doc(username));
      if (handle.get("uid") === uid) tx.delete(handle.ref);
    }
    tx.delete(profile);
    tx.set(db.collection("deletedAccounts").doc(uid), {});
  });
  const [connections, sent, received, devices, memberOf] = await Promise.all([
    profile.collection("connections").get(),
    invitations.where("senderUid", "==", uid).get(),
    invitations.where("recipientUid", "==", uid).get(),
    db.collection("pushDevices").where("uid", "==", uid).get(),
    groups.where("members", "array-contains", uid).get(),
  ]);
  const writer = db.bulkWriter();
  const deletions = [];
  for (const entry of connections.docs) {
    deletions.push(writer.delete(entry.ref), writer.delete(profiles.doc(entry.id).collection("connections").doc(uid)));
  }
  const writes = writer.close();
  await Promise.all([
    writes,
    ...deletions,
    ...devices.docs.map(device => db.runTransaction(async tx => {
      const current = await tx.get(device.ref);
      if (current.get("uid") === uid) tx.delete(device.ref);
    })),
    ...sent.docs.concat(received.docs).map(invite => removeInvitation(invite.ref)),
    ...memberOf.docs.map(group => removeMembership(group.ref, uid)),
  ]);
});
