import { after, before, test } from "node:test";
import assert from "node:assert/strict";
import { deleteApp, initializeApp } from "firebase/app";
import { connectAuthEmulator, createUserWithEmailAndPassword, getAuth, signInWithEmailAndPassword, signOut } from "firebase/auth";
import { collection, connectFirestoreEmulator, doc, getDocFromServer, getDocsFromServer, getFirestore, onSnapshot, query, setDoc, terminate, where } from "firebase/firestore";
import { connectFunctionsEmulator, getFunctions, httpsCallable } from "firebase/functions";
import { randomUUID } from "node:crypto";

const clients = [];
const projectId = process.env.FLICK_TEST_PROJECT || "demo-flick-flicks-tests";
const origin = (name, fallback) => (process.env[name] || fallback).split(":");
const [dbHost, dbPort] = origin("FIRESTORE_EMULATOR_HOST", "127.0.0.1:8181");
const [fnHost, fnPort] = origin("FLICK_TEST_FUNCTIONS_HOST", "127.0.0.1:5001");
const password = "Flick-test-12345";
const client = (label) => {
  const app = initializeApp({ projectId, apiKey: "demo-api-key", appId: "1:123:web:demo" }, randomUUID());
  const auth = getAuth(app);
  const db = getFirestore(app);
  const functions = getFunctions(app);
  connectAuthEmulator(auth, "http://" + (process.env.FIREBASE_AUTH_EMULATOR_HOST || "127.0.0.1:9099"), { disableWarnings: true });
  connectFirestoreEmulator(db, dbHost, Number(dbPort));
  connectFunctionsEmulator(functions, fnHost, Number(fnPort));
  const c = { app, auth, db, email: label + "." + randomUUID() + "@example.test",
    call: async (name, args) => (await httpsCallable(functions, name)(args)).data };
  clients.push(c);
  c.username = label + randomUUID().slice(0,8);
  return c;
};
let alice, sam, guest;
before(async () => {
  assert.ok(process.env.FIRESTORE_EMULATOR_HOST, "Lancer avec npm test, dans les émulateurs");
  [alice, sam, guest] = ["alice", "sam", "guest"].map(client);
  await Promise.all(clients.map(c => createUserWithEmailAndPassword(c.auth, c.email, password)));
  await Promise.all(clients.map(c => c.call("createProfile", { username: c.username })));
  await Promise.all([follow(alice, sam), follow(sam, alice)]);
});
after(async () => {
  await Promise.all(clients.map(async c => { await terminate(c.db); await deleteApp(c.app); }));
});
const read = async (c, id) => (await getDocFromServer(doc(c.db, "groups", id))).data();
const rejected = (promise, code) => assert.rejects(promise, e => e.code === code);
const vote = (c, groupId, movieId, choice) => c.call("submitSwipe", { groupId, movieId, choice });
function watch(c, id, condition) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => { stop(); reject(new Error("Écoute Firestore expirée")); }, 30000);
    const stop = onSnapshot(doc(c.db, "groups", id), snap => {
      if (condition(snap.data())) { clearTimeout(timer); stop(); resolve(snap.data()); }
    }, error => { clearTimeout(timer); reject(error); });
  });
}
const follow = (a,b,following=true) => a.call("setFollow", {username:b.username, following});
const invite = (groupId, to=sam) => alice.call("inviteFriend", {groupId, username:to.username});
const respond = (c, invitationId, accept=true) => c.call("respondToInvitation", {invitationId, accept});
async function session() {
  const { groupId } = await alice.call("createGroup", { name: "Deux cinéphiles" });
  await respond(sam, (await invite(groupId)).invitationId);
  await alice.call("startSession", { groupId });
  return { groupId, movies: (await read(alice, groupId)).movies };
}

test("Profils : un seul propriétaire par pseudo, recherche exacte sans divulguer l’e-mail", async () => {
  const a = client("first"), b = client("second");
  await Promise.all([a,b].map(c => createUserWithEmailAndPassword(c.auth,c.email,password)));
  const name = "Test_" + randomUUID().slice(0,8);
  const results = await Promise.allSettled([a.call("createProfile",{username:name}), b.call("createProfile",{username:name.toUpperCase()})]);
  assert.equal(results.filter(r=>r.status==="fulfilled").length,1);
  assert.equal(results.find(r=>r.status==="rejected").reason.code,"functions/already-exists");
  const found = await alice.call("searchUser",{username:" "+ name.toUpperCase() +" "});
  assert.deepEqual(found,{username:name.toLowerCase(),isSelf:false,following:false,followsYou:false});
  await rejected(alice.call("searchUser",{username:"absent_"+randomUUID().slice(0,8)}),"functions/not-found");
  await rejected(alice.call("setFollow",{username:alice.username,following:true}),"functions/invalid-argument");
  await rejected(getDocsFromServer(collection(alice.db,"handles")),"permission-denied");
  await rejected(setDoc(doc(guest.db,"profiles",guest.auth.currentUser.uid),{username:"hijack"}),"permission-denied");
});
