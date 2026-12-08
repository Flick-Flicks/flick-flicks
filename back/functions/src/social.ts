import { FieldValue, type Transaction } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { caller, db, profiles } from "./common";

export function usernameOf(raw: unknown): string {
  if (typeof raw !== "string" || !/^(?=.*[a-z])[a-z0-9_]{3,24}$/i.test(raw.trim()))
    throw new HttpsError("invalid-argument", "Pseudo : 3 à 24 lettres, chiffres ou _, dont une lettre.");
  return raw.trim().toLowerCase();
}
const handles = db.collection("handles");
const connection = (uid: string, other: string) => profiles.doc(uid).collection("connections").doc(other);
async function targetUid(tx: Transaction, rawName: unknown): Promise<string> {
  const target = await tx.get(handles.doc(usernameOf(rawName)));
  if (!target.exists) throw new HttpsError("not-found", "Pseudo introuvable.");
  return target.get("uid");
}

export const createProfile = onCall(async request => {
  const uid = caller(request);
  const username = usernameOf(request.data?.username);
  return db.runTransaction(async tx => {
    const [profile, handle] = await tx.getAll(profiles.doc(uid), handles.doc(username));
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
    if (!following && !followsYou) {
      tx.delete(mine); tx.delete(theirs);
    } else {
      tx.set(mine, { username, following, followsYou });
      tx.set(theirs, { username: profile.get("username"), following: followsYou, followsYou: following });
    }
    return { username, following, followsYou, friends: following && followsYou };
  });
});
