import { createHash } from "node:crypto";
import { FieldValue } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { caller, db, groupRef, groups, profiles, readGroup, requireOwner, requireWaiting, type Group, type Status } from "./common";
import { normalizeFilters } from "./filters";
import { pendingInvitations } from "./social";
export { createProfile, searchUser, setFollow, inviteFriend, respondToInvitation } from "./social";
export { getCatalogOptions, updateGroupFilters } from "./catalog";

function nameOf(value: unknown): string {
  if (typeof value !== "string" || !value.trim() || value.trim().length > 80)
    throw new HttpsError("invalid-argument", "Le nom doit contenir de 1 à 80 caractères.");
  return value.trim();
}
export const createGroup = onCall(async request => {
  const uid = caller(request);
  const name = nameOf(request.data?.name);
  const requestId = request.data?.requestId;
  if (requestId !== undefined && (typeof requestId !== "string" || !/^[\w-]{8,80}$/.test(requestId)))
    throw new HttpsError("invalid-argument", "Identifiant de requête invalide.");
  const ref = requestId ? groups.doc(createHash("sha256").update(JSON.stringify([uid, requestId])).digest("hex")) : groups.doc();
  return db.runTransaction(async tx => {
    const [previous, profile] = await tx.getAll(ref, profiles.doc(uid));
    if (!profile.exists) throw new HttpsError("failed-precondition", "Choisis ton pseudo avant de créer une soirée.");
    if (previous.exists) return { groupId: ref.id };
    const group: Group = {
      name, ownerUid: uid, members: [uid], status: "WAITING", filters: normalizeFilters(),
      filterVersion: 0, pendingCount: 0, movies: [], totalVotes: 0, matchedMovieId: null
    };
    tx.create(ref, { ...group, createdAt: FieldValue.serverTimestamp() });
    return { groupId: ref.id };
  });
});

export const renameGroup = onCall(async request => {
  const uid = caller(request);
  const ref = groupRef(request.data?.groupId);
  const name = nameOf(request.data?.name);
  return db.runTransaction(async tx => {
    const group = readGroup(await tx.get(ref));
    requireOwner(group, uid);
    requireWaiting(group);
    const pending = await pendingInvitations(tx, ref.id);
    for (const invite of pending) tx.update(invite.ref, { groupName: name });
    tx.update(ref, { name });
    return { name };
  });
});

export const deleteGroup = onCall(async request => {
  const uid = caller(request);
  const ref = groupRef(request.data?.groupId);
  return db.runTransaction(async tx => {
    const group = readGroup(await tx.get(ref));
    requireOwner(group, uid);
    requireWaiting(group);
    // No votes or tallies exist until a session has started.
    const pending = await pendingInvitations(tx, ref.id);
    for (const invite of pending) tx.update(invite.ref, { status: "EXPIRED" });
    const legacyCode = (group as Group & { inviteCode?: string }).inviteCode;
    if (legacyCode) tx.delete(db.collection("invites").doc(legacyCode));
    tx.delete(ref);
    return { deleted: true };
  });
});
