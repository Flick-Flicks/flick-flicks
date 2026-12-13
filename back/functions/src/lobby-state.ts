import { HttpsError, onCall } from "firebase-functions/v2/https";
import { caller, db, groupRef, invitations, readGroup } from "./common";

// A read independent of the mobile Firestore stream. Read all returned data at
// one revision, and never send another player's choices or the private tallies.
export const getLobbyState = onCall(async request => {
  const uid = caller(request);
  const ref = groupRef(request.data?.groupId);
  const known = request.data?.knownRevision;
  if (known != null && (!Number.isSafeInteger(known) || known < 0))
    throw new HttpsError("invalid-argument", "Révision invalide.");

  return db.runTransaction(async tx => {
    const group = readGroup(await tx.get(ref));
    if (!group.members.includes(uid))
      throw new HttpsError("permission-denied", "Tu ne participes pas à la soirée.");

    const revision = group.revision ?? 0;
    if (revision === known) return { revision };

    const { name, ownerUid, members, status, movies, totalVotes, matchedMovieId } = group;
    const round = group.round ?? 1;
    const result = {
      revision,
      group: { name, ownerUid, members, status, round, movies, totalVotes, matchedMovieId,
        filters: group.filters ?? {}, catalogSource: group.catalogSource ?? null,
        pendingCount: group.pendingCount ?? 0, revision },
    };
    if (status === "WAITING" && ownerUid === uid) {
      const sent = await tx.get(invitations.where("senderUid", "==", uid).where("groupId", "==", ref.id));
      return { ...result, sent: sent.docs.map(doc => ({
        recipientUid: doc.get("recipientUid"), status: doc.get("status"),
      })) };
    }
    if (status === "VOTING") {
      const bucket = round === 2 ? ref.collection("rounds").doc("2") : ref;
      const votes = await tx.get(bucket.collection("votes").doc(uid));
      return { ...result, votedIds: Object.keys(votes.data()?.choices ?? {}).map(Number) };
    }
    return result;
  }, { readOnly: true });
});
