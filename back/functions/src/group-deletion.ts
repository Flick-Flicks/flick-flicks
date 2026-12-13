import { FieldValue } from "firebase-admin/firestore";
import { onDocumentCreated } from "firebase-functions/v2/firestore";
import { onCall } from "firebase-functions/v2/https";
import { caller, db, groupRef, readGroup, requireOwner } from "./common";
import { pendingInvitations } from "./social";

export const deletedGroups = db.collection("deletedGroups");

export const deleteGroup = onCall(async request => {
  const uid = caller(request);
  const ref = groupRef(request.data?.groupId);
  const deletion = deletedGroups.doc(ref.id);
  return db.runTransaction(async tx => {
    const [snapshot, previous] = await tx.getAll(ref, deletion);
    if (!snapshot.exists && previous.get("ownerUid") === uid) return { deleted: true };
    const group = readGroup(snapshot);
    requireOwner(group, uid);
    const pending = await pendingInvitations(tx, ref.id);
    for (const invitation of pending) tx.update(invitation.ref, { status: "EXPIRED" });
    const legacyCode = snapshot.get("inviteCode");
    if (typeof legacyCode === "string" && legacyCode) tx.delete(db.collection("invites").doc(legacyCode));
    tx.create(deletion, { ownerUid: uid, deletedAt: FieldValue.serverTimestamp() });
    tx.delete(ref);
    return { deleted: true };
  });
});

// Removing membership and expiring invitations is atomic above. Descendants can span
// both rounds and exceed a single batch. A durable event retries their cleanup.
export const cleanDeletedGroup = onDocumentCreated({ document: "deletedGroups/{id}", retry: true }, async event => {
  await db.recursiveDelete(groupRef(event.params.id));
});
