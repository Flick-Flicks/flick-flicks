import { createHash } from "node:crypto";
import { FieldValue, type Transaction } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { caller, db, groupRef, invitations, profiles, readGroup, requireOwner, requireWaiting, updateGroup } from "./common";

export function usernameOf(raw: unknown): string {
  if (typeof raw !== "string" || !/^(?=.*[a-z])[a-z0-9_]{3,24}$/i.test(raw.trim()))
    throw new HttpsError("invalid-argument", "Pseudo : 3 à 24 lettres, chiffres ou _, dont une lettre.");
  return raw.trim().toLowerCase();
}
const handles = db.collection("handles");
const connection = (uid: string, other: string) => profiles.doc(uid).collection("connections").doc(other);
function inviteRef(groupId: string, uid: string) {
  return invitations.doc(createHash("sha256").update(JSON.stringify([groupId, uid])).digest("hex"));
}
async function targetUid(tx: Transaction, rawName: unknown): Promise<string> {
  const target = await tx.get(handles.doc(usernameOf(rawName)));
  if (!target.exists) throw new HttpsError("not-found", "Pseudo introuvable.");
  return target.get("uid");
}

export const createProfile = onCall(async request => {
  const uid = caller(request);
  const username = usernameOf(request.data?.username);
  return db.runTransaction(async tx => {
    const [profile, handle, deleted] = await tx.getAll(profiles.doc(uid), handles.doc(username), db.collection("deletedAccounts").doc(uid));
    if (deleted.exists) throw new HttpsError("unauthenticated", "Ce compte a été supprimé.");
    if (profile.exists) {
      if (profile.get("username") !== username) throw new HttpsError("failed-precondition", "Ce compte a déjà un pseudo.");
      return { username };
    }
    if (handle.exists) throw new HttpsError("already-exists", "Ce pseudo est déjà pris.");
    tx.create(handle.ref, { uid });
    tx.create(profile.ref, { username, createdAt: FieldValue.serverTimestamp() });
    return { username };
  });
});

export const searchUser = onCall(async request => {
  const uid = caller(request);
  const username = usernameOf(request.data?.username);
  return db.runTransaction(async tx => {
    const to = await targetUid(tx, username);
    const edge = await tx.get(connection(uid, to));
    return { username, isSelf: uid === to, following: edge.get("following") === true, followsYou: edge.get("followsYou") === true };
  });
});

export const setFollow = onCall(async request => {
  const uid = caller(request);
  const username = usernameOf(request.data?.username);
  const following = request.data?.following;
  if (typeof following !== "boolean") throw new HttpsError("invalid-argument", "following doit être un booléen.");
  return db.runTransaction(async tx => {
    const to = await targetUid(tx, username);
    if (to === uid) throw new HttpsError("invalid-argument", "Impossible de se suivre soi-même.");
    const mine = connection(uid, to), theirs = connection(to, uid);
    const [profile, edge] = await tx.getAll(profiles.doc(uid), mine);
    if (!profile.exists) throw new HttpsError("failed-precondition", "Crée d’abord ton profil.");
    const followsYou = edge.get("followsYou") === true;
    if (!following) {
      if (edge.get("following") !== true) return { username, following, followsYou, friends: false };
      tx.delete(mine);
      tx.delete(theirs);
      return { username, following, followsYou: false, friends: false };
    }
    tx.set(mine, { username, following, followsYou });
    tx.set(theirs, { username: profile.get("username"), following: followsYou, followsYou: following });
    return { username, following, followsYou, friends: following && followsYou };
  });
});

export const respondToFriendRequest = onCall(async request => {
  const uid = caller(request);
  const accept = request.data?.accept;
  if (typeof accept !== "boolean") throw new HttpsError("invalid-argument", "Invalid response.");
  const username = usernameOf(request.data?.username);
  return db.runTransaction(async tx => {
    const other = await targetUid(tx, username);
    if (uid === other) throw new HttpsError("invalid-argument", "Invalid request.");
    const mine = connection(uid, other), theirs = connection(other, uid);
    const [edge, peer] = await tx.getAll(mine, theirs);
    if (edge.get("following") || !edge.get("followsYou") || !peer.get("following")) {
      return { pending: false };
    }
    if (accept) {
      tx.update(mine, { following: true });
      tx.update(theirs, { followsYou: true });
    } else {
      tx.delete(mine);
      tx.delete(theirs);
    }
    return { pending: false };
  });
});

export const inviteFriend = onCall(async request => {
  const uid = caller(request);
  const ref = groupRef(request.data?.groupId);
  return db.runTransaction(async tx => {
    const group = readGroup(await tx.get(ref));
    requireOwner(group, uid);
    requireWaiting(group);
    const to = await targetUid(tx, request.data?.username);
    const doc = inviteRef(ref.id, to);
    const [edge, invite, profile] = await tx.getAll(connection(uid, to), doc, profiles.doc(uid));
    if (!(edge.get("following") && edge.get("followsYou")))
      throw new HttpsError("permission-denied", "Vous devez vous suivre mutuellement.");
    if (invite.exists) return { invitationId: doc.id, status: invite.get("status") };
    if (group.members.includes(to)) throw new HttpsError("already-exists", "Cette personne est déjà membre.");
    // Starting or cancelling a room must expire all outstanding invitations in one transaction.
    if ((group.pendingCount ?? 0) >= 200) throw new HttpsError("resource-exhausted", "Trop d’invitations en attente.");
    tx.create(doc, { groupId: ref.id, groupName: group.name, senderUid: uid, senderUsername: profile.get("username"),
      recipientUid: to, status: "PENDING", createdAt: FieldValue.serverTimestamp() });
    updateGroup(tx, ref, { pendingCount: FieldValue.increment(1) });
    return { invitationId: doc.id, status: "PENDING" };
  });
});

export const respondToInvitation = onCall(async request => {
  const uid = caller(request);
  const { invitationId, accept } = request.data ?? {};
  if (typeof invitationId !== "string" || !/^[a-f0-9]{64}$/.test(invitationId) || typeof accept !== "boolean")
    throw new HttpsError("invalid-argument", "Invitation ou réponse invalide.");
  const doc = invitations.doc(invitationId);
  return db.runTransaction(async tx => {
    const invite = await tx.get(doc);
    if (!invite.exists || invite.get("recipientUid") !== uid)
      throw new HttpsError("permission-denied", "Cette invitation ne t’appartient pas.");
    const status = accept ? "ACCEPTED" : "DECLINED";
    const groupId = invite.get("groupId");
    if (invite.get("status") === status) {
      if (accept && !(await tx.get(groupRef(groupId))).exists) {
        throw new HttpsError("failed-precondition", "Cette soirée a été supprimée.");
      }
      return { groupId, status };
    }
    if (invite.get("status") !== "PENDING") throw new HttpsError("failed-precondition", "Cette invitation est terminée.");
    const ref = groupRef(groupId);
    const group = readGroup(await tx.get(ref));
    requireWaiting(group);
    if (accept) {
      const edge = await tx.get(connection(uid, invite.get("senderUid")));
      if (!(edge.get("following") && edge.get("followsYou")))
        throw new HttpsError("failed-precondition", "Vous devez encore être amis.");
    }
    updateGroup(tx, ref, { pendingCount: FieldValue.increment(-1), ...(accept ? { members: FieldValue.arrayUnion(uid) } : {}) });
    tx.update(doc, { status, respondedAt: FieldValue.serverTimestamp() });
    return { groupId, status };
  });
});

export async function pendingInvitations(tx: Transaction, groupId: string) {
  return (await tx.get(invitations.where("groupId", "==", groupId).where("status", "==", "PENDING"))).docs;
}
