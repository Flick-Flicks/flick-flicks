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
    const old = await tx.get(ref);
    if (enabled) tx.set(ref, { uid, token, updatedAt: FieldValue.serverTimestamp() });
    else if (old.get("uid") === uid) tx.delete(ref);
  });
  return { enabled };
});

export function invitationMessage(token: string, invitationId: string, groupId: string): Message {
  return { token, notification: { title: "Flick-Flicks", body: "Tu as reçu une invitation à une soirée." },
    data: { type: "groupInvitation", invitationId, groupId },
    android: { priority: "high", ttl: 3600_000, notification: { tag: invitationId } } };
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
