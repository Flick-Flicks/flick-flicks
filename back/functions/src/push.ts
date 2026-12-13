import { createHash } from "node:crypto";
import { getMessaging, type Message } from "firebase-admin/messaging";
import { FieldValue } from "firebase-admin/firestore";
import { onDocumentCreated } from "firebase-functions/v2/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { caller, db } from "./common";

const devices = db.collection("pushDevices");
export const setPushDevice = onCall(async request => {
  const uid = caller(request);
  const { token, enabled } = request.data ?? {};
  if (typeof token !== "string" || token.length < 20 || token.length > 4096 || /\s/.test(token) || typeof enabled !== "boolean")
    throw new HttpsError("invalid-argument", "Jeton de l’appareil ou action invalide.");
  const ref = devices.doc(createHash("sha256").update(token).digest("hex"));
  await db.runTransaction(async tx => {
    const [old, deleted] = await tx.getAll(ref, db.collection("deletedAccounts").doc(uid));
    if (deleted.exists) throw new HttpsError("unauthenticated", "Ce compte a été supprimé.");
    if (enabled) tx.set(ref, { uid, token, updatedAt: FieldValue.serverTimestamp() });
    else if (old.get("uid") === uid) tx.delete(ref);
  });
  return { enabled };
});

export function invitationMessage(token: string, invitationId: string, groupId: string): Message {
  return { token, notification: { title: "Flick-Flicks", body: "You received a lobby invitation." },
    data: { type: "groupInvitation", invitationId, groupId },
    android: { priority: "high", ttl: 3600_000, notification: { tag: invitationId, channelId: "lobby_invitations" } } };
}
export function invalidToken(code: unknown) {
  return code === "messaging/registration-token-not-registered" || code === "messaging/invalid-registration-token";
}

// Injected transport lets the emulator exercise delivery decisions without contacting FCM.
export async function deliverInvitation(id: string, send: (message: Message) => Promise<string>) {
  const ref = db.collection("invitations").doc(id);
  const snap = await ref.get();
  if (!snap.exists || snap.get("status") !== "PENDING") return;
  const uid = snap.get("recipientUid");
  const registered = await devices.where("uid", "==", uid).get();
  for (const device of registered.docs) {
    const receipt = ref.collection("pushReceipts").doc(device.id);
    const [sent, liveDevice, liveInvite] = await db.getAll(receipt, device.ref, ref);
    if (sent.exists || liveDevice.get("uid") !== uid || liveInvite.get("status") !== "PENDING") continue;
    try {
      const messageId = await send(invitationMessage(device.get("token"), id, snap.get("groupId")));
      await receipt.set({ messageId, sentAt: FieldValue.serverTimestamp() });
    } catch (err) {
      if (!invalidToken((err as {code?:string}).code)) throw err;
      await db.runTransaction(async tx => {
        const current = await tx.get(device.ref);
        if (current.get("uid") === uid && current.updateTime?.isEqual(liveDevice.updateTime!)) tx.delete(device.ref);
      });
    }
  }
}
export const notifyInvitation = onDocumentCreated({ document: "invitations/{id}", retry: true }, async event => {
  const send = process.env.FUNCTIONS_EMULATOR === "true"
    ? async () => "emulated-delivery"
    : (message: Message) => getMessaging().send(message);
  await deliverInvitation(event.params.id, send);
});

export const notifyFriendRequest = onDocumentCreated({
  document: "profiles/{uid}/connections/{sender}", retry: true,
}, async event => {
  const edge = event.data;
  if (!edge || edge.get("following") || !edge.get("followsYou")) return;
  const { uid, sender } = event.params;
  const registered = await devices.where("uid", "==", uid).get();
  for (const device of registered.docs) {
    const [current, live] = await db.getAll(edge.ref, device.ref);
    if (!current.createTime?.isEqual(edge.createTime) || current.get("following") ||
        !current.get("followsYou") || live.get("uid") !== uid) continue;
    if (process.env.FUNCTIONS_EMULATOR === "true") continue;
    try {
      await getMessaging().send({
        token: live.get("token"), android: { priority: "high", ttl: 3600_000 },
        data: { type: "friendRequest", recipientUid: uid, senderUid: sender, eventId: event.id },
      });
    } catch (error) {
      if (!invalidToken((error as {code?:string}).code)) throw error;
      await db.runTransaction(async tx => {
        const latest = await tx.get(live.ref);
        if (latest.updateTime?.isEqual(live.updateTime!)) tx.delete(live.ref);
      });
    }
  }
});
