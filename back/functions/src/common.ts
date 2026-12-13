import { setGlobalOptions } from "firebase-functions/v2";
import { initializeApp } from "firebase-admin/app";
import { FieldValue, getFirestore, type DocumentReference, type DocumentSnapshot, type Transaction, type UpdateData } from "firebase-admin/firestore";
import { HttpsError, type CallableRequest } from "firebase-functions/v2/https";
import type { Movie } from "./movies";
import type { Filters } from "./filters";

export const functionRegion = process.env.FUNCTIONS_EMULATOR === "true" ? "us-central1" : "asia-northeast3";
setGlobalOptions({ region: functionRegion });

initializeApp();
export const db = getFirestore();
export const groups = db.collection("groups");
export const profiles = db.collection("profiles");
export const invitations = db.collection("invitations");

export type Status = "WAITING" | "VOTING" | "MATCHED" | "FINISHED_NO_MATCH";
export interface Group {
  name: string; ownerUid: string; members: string[];
  status: Status; movies: Movie[]; totalVotes: number; matchedMovieId: number | null;
  revision?: number;
  filters?: Filters; filterVersion?: number; pendingCount?: number; round?: number;
  catalogSource?: "demo" | "tmdb";
}
// Every mutation advances the same counter as the data, including on pre-revision groups.
export function updateGroup(tx: Transaction, ref: DocumentReference, changes: UpdateData<Group>) {
  tx.update(ref, { ...changes, revision: FieldValue.increment(1) });
}

export function caller(request: CallableRequest): string {
  if (!request.auth) throw new HttpsError("unauthenticated", "Connecte-toi pour continuer.");
  return request.auth.uid;
}
export function groupRef(id: unknown) {
  if (typeof id !== "string" || !/^[A-Za-z0-9_-]{1,100}$/.test(id))
    throw new HttpsError("invalid-argument", "Identifiant de soirée invalide.");
  return groups.doc(id);
}
export function readGroup(snapshot: DocumentSnapshot): Group {
  if (!snapshot.exists) throw new HttpsError("not-found", "Soirée introuvable.");
  return snapshot.data() as Group;
}
export function requireOwner(group: Group, uid: string) {
  if (group.ownerUid !== uid) throw new HttpsError("permission-denied", "Action réservée au propriétaire.");
}
export function requireWaiting(group: Group) {
  if (group.status !== "WAITING") throw new HttpsError("failed-precondition", "La soirée a déjà commencé.");
}
