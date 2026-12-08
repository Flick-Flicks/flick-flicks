import { createHash } from "node:crypto";
import { FieldValue } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { caller, db, groupRef, groups, profiles, readGroup, requireOwner, requireWaiting, type Group, type Status } from "./common";
import { normalizeFilters } from "./filters";
import { pendingInvitations } from "./social";
import { selection, tmdb } from "./catalog";
import { fixtureMode } from "./movies";
export { createProfile, searchUser, setFollow, inviteFriend, respondToInvitation } from "./social";
export { getCatalogOptions, updateGroupFilters, getMatchAvailability } from "./catalog";
export { setPushDevice, notifyInvitation } from "./push";

function nameOf(value: unknown): string {
  if (typeof value !== "string" || !value.trim() || value.trim().length > 80)
    throw new HttpsError("invalid-argument", "Le nom doit contenir de 1 à 80 caractères.");
  return value.trim();
}
function outcome(group: Pick<Group, "status" | "matchedMovieId">) {
  return { status: group.status, matchedMovieId: group.matchedMovieId };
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

export const startSession = onCall({ secrets: [tmdb] }, async request => {
  const uid = caller(request);
  const ref = groupRef(request.data?.groupId);
  const check = (group: Group) => {
    requireOwner(group, uid);
    if (group.members.length < 2) throw new HttpsError("failed-precondition", "Il faut au moins deux participants.");
  };
  const initial = readGroup(await ref.get());
  check(initial);
  if (initial.status !== "WAITING") return { ...outcome(initial), movieCount: initial.movies.length };
  // Avoid calling TMDB a second time if Firestore retries the transaction.
  const movies = await selection(normalizeFilters(initial.filters));
  if (!movies.length) throw new HttpsError("failed-precondition", "Aucun film ne correspond. Élargis les filtres.");
  return db.runTransaction(async tx => {
    const group = readGroup(await tx.get(ref));
    check(group);
    if (group.status !== "WAITING") return { ...outcome(group), movieCount: group.movies.length };
    if ((group.filterVersion ?? 0) !== (initial.filterVersion ?? 0))
      throw new HttpsError("aborted", "Les filtres ont changé. Relance la soirée.");
    const pending = await pendingInvitations(tx, ref.id);
    for (const invite of pending) tx.update(invite.ref, { status: "EXPIRED" });
    tx.update(ref, { status: "VOTING", round: 1, movies, pendingCount: 0, catalogSource: fixtureMode(tmdb.value()) ? "demo" : "tmdb" });
    return { status: "VOTING", matchedMovieId: null, movieCount: movies.length };
  });
});

export const startNextRound = onCall({ secrets: [tmdb] }, async request => {
  const uid = caller(request);
  const ref = groupRef(request.data?.groupId);
  const check = (group: Group) => {
    requireOwner(group, uid);
    if (group.round === 2) return { ...outcome(group), round: 2, movieCount: group.movies.length };
    if (group.status !== "FINISHED_NO_MATCH")
      throw new HttpsError("failed-precondition", "Le premier tour doit être terminé sans match.");
    return null;
  };
  const initial = readGroup(await ref.get());
  const previous = check(initial);
  if (previous) return previous;
  const filters = normalizeFilters(request.data?.filters === undefined ? initial.filters : request.data.filters);
  const source = fixtureMode(tmdb.value()) ? "demo" : "tmdb";
  if (initial.catalogSource && initial.catalogSource !== source)
    throw new HttpsError("failed-precondition", "Rétablis le catalogue du premier tour avant de relancer.");
  const movies = await selection(filters, initial.movies.map(movie => movie.movieId));
  if (!movies.length) throw new HttpsError("failed-precondition", "Aucun nouveau film. Élargis les filtres du deuxième tour.");
  return db.runTransaction(async tx => {
    const group = readGroup(await tx.get(ref));
    const started = check(group);
    if (started) return started;
    tx.update(ref, {round:2, movies, filters, catalogSource:source, totalVotes:0, matchedMovieId:null, status:"VOTING"});
    return {round:2, movieCount:movies.length, status:"VOTING", matchedMovieId:null};
  });
});

export const submitSwipe = onCall(async request => {
  const uid = caller(request);
  const ref = groupRef(request.data?.groupId);
  const { movieId, choice } = request.data;
  if (!Number.isSafeInteger(movieId) || movieId <= 0 || (choice !== "like" && choice !== "pass"))
    throw new HttpsError("invalid-argument", "Film ou choix invalide.");
  return db.runTransaction(async tx => {
    const group = readGroup(await tx.get(ref));
    if (!group.members.includes(uid)) throw new HttpsError("permission-denied", "Tu ne participes pas à la soirée.");
    const round = group.round === 2 ? ref.collection("rounds").doc("2") : ref;
    const votes = round.collection("votes").doc(uid);
    const tally = round.collection("tallies").doc(String(movieId));
    const mine = await tx.get(votes);
    const choices = mine.data()?.choices ?? {};
    const previous = choices[String(movieId)];
    if (previous === choice) return outcome(group);
    if (previous !== undefined) throw new HttpsError("already-exists", "Le vote est définitif.");
    if (group.status !== "VOTING") throw new HttpsError("failed-precondition", "Le vote est fermé.");
    if (!group.movies.some(movie => movie.movieId === movieId))
      throw new HttpsError("invalid-argument", "Film absent de la sélection.");
    const oldTally = await tx.get(tally);
    const likes = (oldTally.data()?.likes ?? 0) + (choice === "like" ? 1 : 0);
    const totalVotes = group.totalVotes + 1;
    let status: Status = "VOTING";
    let matchedMovieId: number | null = null;
    if (likes === group.members.length) {
      status = "MATCHED";
      matchedMovieId = movieId;
    } else if (totalVotes === group.members.length * group.movies.length) {
      status = "FINISHED_NO_MATCH";
    }
    tx.set(votes, { choices: { ...choices, [String(movieId)]: choice } });
    tx.set(tally, { likes });
    tx.update(ref, { totalVotes, status, matchedMovieId });
    return { status, matchedMovieId };
  });
});
