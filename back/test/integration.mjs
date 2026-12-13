import { after, before, test } from "node:test";
import assert from "node:assert/strict";
import { deleteApp, initializeApp } from "firebase/app";
import { connectAuthEmulator, createUserWithEmailAndPassword, deleteUser, getAuth, signInWithCustomToken, signInWithEmailAndPassword, signOut } from "firebase/auth";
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
async function session(filters = {}) {
  const { groupId } = await alice.call("createGroup", { name: "Deux cinéphiles", filters });
  await respond(sam, (await invite(groupId)).invitationId);
  await alice.call("startSession", { groupId });
  return { groupId, movies: (await read(alice, groupId)).movies };
}

test("Création, invitation, adhésion en direct, renommage et suppression", async () => {
  const args = {name:"Ciné vendredi", requestId:randomUUID(), filters:{genres:[18], region:"kr"}};
  const created = await alice.call("createGroup", args);
  assert.deepEqual(await alice.call("createGroup", {...args, filters:{}}), created);
  assert.equal(created.inviteCode, undefined);
  const {groupId} = created;
  const initialGroup = await read(alice, groupId);
  assert.deepEqual(initialGroup.filters.genres, [18]);
  assert.equal(initialGroup.filters.region, "KR");
  assert.equal(initialGroup.filterVersion, 0);
  await rejected(read(sam,groupId),"permission-denied");
  const {invitationId} = await invite(groupId);
  assert.equal((await invite(groupId)).invitationId,invitationId);
  const event = watch(alice,groupId,g=>g?.members.length===2);
  await respond(sam,invitationId);
  await event;
  await respond(sam,invitationId);
  assert.equal((await read(sam,groupId)).members.length,2);
  const list = query(collection(sam.db, "groups"), where("members","array-contains",sam.auth.currentUser.uid));
  assert.ok((await getDocsFromServer(list)).docs.some(d=>d.id===groupId));
  const renamed = watch(sam,groupId,g=>g?.name==="Ciné samedi");
  await alice.call("renameGroup",{groupId,name:"Ciné samedi"});
  await renamed;
  await alice.call("deleteGroup",{groupId});
  assert.deepEqual(await alice.call("deleteGroup",{groupId}), {deleted:true});
  await rejected(alice.call("createGroup", args), "functions/failed-precondition");
  await rejected(respond(sam, invitationId), "functions/failed-precondition");
});
test("Rattrapage du lobby par révision, adhésion et votes privés", async () => {
  const {groupId} = await alice.call("createGroup", {name:"Synchronisation"});
  const fetchRoom = (c, knownRevision) => c.call("getLobbyState", {groupId, knownRevision});
  await rejected(fetchRoom(client("offline")), "functions/unauthenticated");
  await rejected(fetchRoom(alice, -1), "functions/invalid-argument");
  const initial = await fetchRoom(alice);
  assert.equal(initial.group.revision, initial.revision);
  assert.deepEqual(await fetchRoom(alice, initial.revision), {revision:initial.revision});
  const invitation = await invite(groupId);
  const pending = await fetchRoom(alice, initial.revision);
  assert.ok(pending.revision > initial.revision);
  assert.equal(pending.group.pendingCount, 1);
  assert.equal(pending.sent[0].status, "PENDING");
  await rejected(fetchRoom(sam, pending.revision), "functions/permission-denied");
  await respond(sam, invitation.invitationId);
  const joined = await fetchRoom(alice, pending.revision);
  assert.ok(joined.revision > pending.revision);
  assert.equal(joined.group.pendingCount, 0);
  assert.equal(joined.group.members.length, 2);
  assert.deepEqual(joined.sent, [{recipientUid:sam.auth.currentUser.uid, status:"ACCEPTED"}]);
  assert.equal((await fetchRoom(sam)).sent, undefined);
  await rejected(fetchRoom(guest), "functions/permission-denied");

  await alice.call("startSession", {groupId});
  const started = await fetchRoom(sam, joined.revision);
  assert.equal(started.group.status, "VOTING");
  const first = started.group.movies[0].movieId;
  await vote(alice, groupId, first, "like");
  const mine = await fetchRoom(alice, started.revision);
  assert.deepEqual(mine.votedIds, [first]);
  assert.deepEqual((await fetchRoom(sam)).votedIds, []);
  await vote(sam, groupId, first, "like");
  const matched = await fetchRoom(alice, mine.revision);
  assert.equal(matched.group.status, "MATCHED");
  assert.equal(matched.group.matchedMovieId, first);
  await alice.call("deleteGroup", {groupId});
  await rejected(fetchRoom(sam, matched.revision), "functions/not-found");
});
test("Accès authentifié, rôles et verrouillage du groupe", async () => {
  const anon = client("anonymous");
  await rejected(anon.call("createGroup",{name:"Anon"}),"functions/unauthenticated");
  await rejected(alice.call("createGroup",{name:"  "}),"functions/invalid-argument");
  await rejected(alice.call("createGroup",{name:"Filtre invalide", filters:{genres:[-1]}}),"functions/invalid-argument");
  const {groupId} = await alice.call("createGroup",{name:"Privé"});
  await rejected(alice.call("startSession",{groupId}),"functions/failed-precondition");
  await respond(sam,(await invite(groupId)).invitationId);
  for (const name of ["renameGroup","deleteGroup","startSession","updateGroupFilters"])
    await rejected(sam.call(name,{groupId,name:"Refus",filters:{}}),"functions/permission-denied");
  await Promise.all([alice.call("startSession",{groupId}),alice.call("startSession",{groupId})]);
  assert.deepEqual((await read(sam,groupId)).movies,(await read(alice,groupId)).movies);
  await rejected(sam.call("deleteGroup",{groupId}),"functions/permission-denied");
  await alice.call("deleteGroup",{groupId});
  await rejected(read(sam, groupId), "permission-denied");
});
test("Votes simultanés, un seul match visible sur les deux appareils, rejeu du dernier vote", async () => {
  const { groupId, movies } = await session();
  const film = movies[0].movieId;
  const events = [alice, sam].map(c => watch(c, groupId, g => g?.status === "MATCHED"));
  await Promise.all([vote(alice, groupId, film, "like"), vote(sam, groupId, film, "like")]);
  for (const group of await Promise.all(events)) {
    assert.equal(group.matchedMovieId, film);
    assert.equal(group.totalVotes, 2);
  }
  assert.equal((await vote(sam, groupId, film, "like")).status, "MATCHED");
  assert.equal((await read(sam, groupId)).totalVotes, 2);
  await rejected(vote(alice, groupId, movies[1].movieId, "like"), "functions/failed-precondition");
});
test("Vote privé, doublon, choix définitif, reconnexion et fin sans unanimité", async () => {
  const { groupId, movies } = await session({originalLanguage:"ko", yearFrom:2024});
  assert.equal(movies.length, 2);
  const [first, second] = movies.map(m => m.movieId);
  await rejected(vote(alice, groupId, 9999, "like"), "functions/invalid-argument");
  await rejected(vote(alice, groupId, first, "maybe"), "functions/invalid-argument");
  await Promise.all([vote(alice, groupId, first, "like"), vote(alice, groupId, first, "like")]);
  assert.equal((await read(alice, groupId)).totalVotes, 1);
  await rejected(vote(alice, groupId, first, "pass"), "functions/already-exists");
  assert.equal((await vote(sam, groupId, first, "pass")).status, "VOTING");
  const uid = alice.auth.currentUser.uid;
  await signOut(alice.auth);
  const reopened = client("reopened");
  await signInWithEmailAndPassword(reopened.auth, alice.email, password);
  assert.equal((await getDocFromServer(doc(reopened.db, "groups", groupId, "votes", uid))).get("choices")[first], "like");
  assert.equal((await read(reopened, groupId)).status, "VOTING");
  await vote(reopened, groupId, second, "pass");
  assert.deepEqual(await vote(sam, groupId, second, "like"), { status: "FINISHED_NO_MATCH", matchedMovieId: null });
  await signInWithEmailAndPassword(alice.auth, alice.email, password);
});
test("Règles Firestore, votes et invitations privés, protections côté serveur", async () => {
  const { groupId, movies } = await session();
  await vote(alice, groupId, movies[0].movieId, "like");
  await rejected(read(guest, groupId), "permission-denied");
  await rejected(vote(guest, groupId, movies[0].movieId, "like"), "functions/permission-denied");
  await rejected(getDocFromServer(doc(sam.db, "groups", groupId, "votes", alice.auth.currentUser.uid)), "permission-denied");
  await rejected(getDocsFromServer(collection(guest.db, "invites")), "permission-denied");
  await rejected(getDocFromServer(doc(guest.db, "invites", "ABCD2222")), "permission-denied");
  await rejected(getDocsFromServer(collection(guest.db, "groups")), "permission-denied");
  await rejected(getDocFromServer(doc(sam.db, "groups", groupId, "tallies", String(movies[0].movieId))), "permission-denied");
  await rejected(setDoc(doc(alice.db, "groups", groupId), { status: "MATCHED" }, { merge: true }), "permission-denied");
  await rejected(setDoc(doc(sam.db, "groups", groupId, "votes", sam.auth.currentUser.uid), { choices: {} }), "permission-denied");
});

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
test("Invitation personnelle : suivi mutuel, notification dans la boîte privée, refus et rejeu", async () => {
  const {groupId} = await alice.call("createGroup",{name:"Amis"});
  await follow(alice,guest);
  await rejected(invite(groupId,guest),"functions/permission-denied");
  const relation = await follow(guest,alice);
  assert.equal(relation.friends,true);
  const inbox = query(collection(guest.db,"invitations"),where("recipientUid","==",guest.auth.currentUser.uid));
  const delivered = new Promise((resolve,reject) => {
    const timeout=setTimeout(()=>{stop();reject(new Error("Invitation non reçue"));},20000);
    const stop=onSnapshot(inbox,snap=>{
      const received=snap.docs.find(d=>d.get("groupId")===groupId);
      if(received) {clearTimeout(timeout);stop();resolve(received.data());}
    },error=>{clearTimeout(timeout);reject(error);});
  });
  const {invitationId} = await invite(groupId,guest);
  assert.equal((await delivered).senderUsername,alice.username);
  const sent = query(collection(alice.db, "invitations"),
    where("senderUid", "==", alice.auth.currentUser.uid), where("groupId", "==", groupId));
  const sentStatus = async () => (await getDocsFromServer(sent)).docs.map(snapshot => snapshot.get("status"));
  assert.deepEqual(await sentStatus(), ["PENDING"]);
  await rejected(getDocsFromServer(collection(alice.db, "invitations")), "permission-denied");
  await rejected(setDoc(doc(alice.db,"invitations",invitationId),{status:"ACCEPTED"},{merge:true}),"permission-denied");
  await rejected(getDocFromServer(doc(sam.db,"invitations",invitationId)),"permission-denied");
  await rejected(respond(sam,invitationId),"functions/permission-denied");
  await rejected(setDoc(doc(guest.db,"invitations",invitationId),{status:"ACCEPTED"},{merge:true}),"permission-denied");
  await follow(alice,guest,false);
  await rejected(respond(guest,invitationId),"functions/failed-precondition");
  assert.equal((await respond(guest,invitationId,false)).status,"DECLINED");
  assert.deepEqual(await sentStatus(), ["DECLINED"]);
  await respond(guest,invitationId,false);
  await rejected(respond(guest,invitationId),"functions/failed-precondition");
  await rejected(read(guest,groupId),"permission-denied");
  await follow(alice,guest);
});
test("Une invitation expire quand la soirée démarre ou est annulée", async () => {
  await Promise.all([follow(alice,guest),follow(guest,alice)]);
  for (const action of ["deleteGroup","startSession"]) {
    const {groupId}=await alice.call("createGroup",{name:"Expiration"});
    const {invitationId}=await invite(groupId,guest);
    await respond(sam,(await invite(groupId)).invitationId);
    await alice.call("renameGroup",{groupId,name:"Nouveau titre"});
    const ref=doc(guest.db,"invitations",invitationId);
    assert.equal((await getDocFromServer(ref)).get("groupName"),"Nouveau titre");
    await alice.call(action,{groupId});
    assert.equal((await getDocFromServer(ref)).get("status"),"EXPIRED");
    await rejected(respond(guest,invitationId),"functions/failed-precondition");
  }
});
test("Filtres : aucune sélection, correction, films communs et verrouillage au démarrage", async () => {
  const {groupId}=await alice.call("createGroup",{name:"Catalogue"});
  await respond(sam,(await invite(groupId)).invitationId);
  const options=await alice.call("getCatalogOptions",{region:"fr"});
  assert.equal(options.genres.length, 19);
  assert.equal(options.genres.find(g => g.id === 35)?.name, "Comédie");
  const english = await sam.call("getCatalogOptions", {region:"KR", language:"en-US"});
  assert.equal(english.genres.find(g => g.id === 35)?.name, "Comedy");
  assert.deepEqual(options.genres.map(g => g.id), english.genres.map(g => g.id));
  await rejected(sam.call("getCatalogOptions", {language:"invalid"}), "functions/invalid-argument");
  await rejected(setDoc(doc(sam.db, "movieCatalog", "genres-en-US"), {genres:[]}), "permission-denied");
  await alice.call("updateGroupFilters",{groupId,filters:{maxMinutes:5}});
  await rejected(alice.call("startSession",{groupId}),"functions/failed-precondition");
  assert.equal((await read(sam,groupId)).status,"WAITING");
  await alice.call("updateGroupFilters",{groupId,filters:{genres:[35,35],maxMinutes:100,yearFrom:2024,region:"fr",providers:[1]}});
  assert.equal((await alice.call("startSession",{groupId})).movieCount,1);
  assert.deepEqual((await read(sam,groupId)).movies.map(m=>m.movieId),[1]);
  await rejected(alice.call("updateGroupFilters",{groupId,filters:{}}),"functions/failed-precondition");
});
test("Push : jeton privé, remise simulée au seul destinataire et désinscription", async () => {
  const {createHash}=await import("node:crypto");
  const token="fixture-token-"+randomUUID();
  const key=createHash("sha256").update(token).digest("hex");
  const serverDoc = async path => fetch("http://"+process.env.FIRESTORE_EMULATOR_HOST+"/v1/projects/"+projectId+"/databases/(default)/documents/"+path,
    {headers:{Authorization:"Bearer owner"}});
  await sam.call("setPushDevice",{token,enabled:true});
  await alice.call("setPushDevice",{token,enabled:false});
  const device=await (await serverDoc("pushDevices/"+key)).json();
  assert.equal(device.fields.uid.stringValue,sam.auth.currentUser.uid);
  await rejected(getDocFromServer(doc(sam.db,"pushDevices",key)),"permission-denied");
  const {groupId}=await alice.call("createGroup",{name:"Notification"});
  const {invitationId}=await invite(groupId);
  let receipt;
  for(let i=0;i<100;i++) {
    const res=await serverDoc("invitations/"+invitationId+"/pushReceipts/"+key);
    if(res.ok){receipt=await res.json();break;}
    await new Promise(r=>setTimeout(r,200));
  }
  assert.equal(receipt?.fields.messageId.stringValue,"emulated-delivery");
  // An injected transport exercises FCM failure modes that the emulator cannot generate.
  process.env.GCLOUD_PROJECT = projectId;
  const {deliverInvitation} = await import("../functions/lib/push.js");
  const staleToken = "stale-" + randomUUID();
  await sam.call("setPushDevice",{token:staleToken,enabled:true});
  const staleKey = createHash("sha256").update(staleToken).digest("hex");
  await assert.rejects(deliverInvitation(invitationId,async msg=>{
    assert.equal(msg.token,staleToken);
    throw Object.assign(new Error("Retry"),{code:"messaging/internal-error"});
  }),/Retry/);
  assert.equal((await serverDoc("pushDevices/"+staleKey)).status,200);
  await deliverInvitation(invitationId,async msg=>{
    assert.equal(msg.token,staleToken);
    throw Object.assign(new Error("Uninstalled"),{code:"messaging/registration-token-not-registered"});
  });
  assert.equal((await serverDoc("pushDevices/"+staleKey)).status,404);
  await sam.call("setPushDevice",{token,enabled:false});
  assert.equal((await serverDoc("pushDevices/"+key)).status,404);
});
test("Deux réponses opposées concurrentes n’ajoutent le membre qu’après une acceptation gagnante", async () => {
  const {groupId}=await alice.call("createGroup",{name:"Concurrence"});
  const attempts=await Promise.all([invite(groupId),invite(groupId)]);
  assert.equal(attempts[0].invitationId,attempts[1].invitationId);
  const id=attempts[0].invitationId;
  const outcomes=await Promise.allSettled([respond(sam,id),respond(sam,id,false)]);
  assert.equal(outcomes.filter(r=>r.status==="fulfilled").length,1);
  const state=(await getDocFromServer(doc(sam.db,"invitations",id))).get("status");
  const group=await read(alice,groupId);
  assert.equal(group.members.includes(sam.auth.currentUser.uid),state==="ACCEPTED");
  assert.equal(group.pendingCount,0);
});

test("Deuxième tour : filtres élargis, mêmes membres, votes privés isolés, un seul résultat après deux relances", async () => {
  const {groupId} = await alice.call("createGroup", {name:"Deuxième chance"});
  await respond(sam, (await invite(groupId)).invitationId);
  const next = (c, extra = {}) => c.call("startNextRound", {groupId, ...extra});
  await rejected(next(alice), "functions/failed-precondition");
  await alice.call("updateGroupFilters", {groupId,filters:{genres:[35],yearFrom:2024}});
  await alice.call("startSession", {groupId});
  await rejected(next(alice), "functions/failed-precondition");
  const first = await read(alice, groupId);
  const oldFilm = first.movies[0].movieId;
  await vote(alice,groupId,oldFilm,"like");
  await vote(sam,groupId,oldFilm,"pass");
  await rejected(next(sam), "functions/permission-denied");
  await rejected(next(alice), "functions/failed-precondition");
  assert.equal((await read(sam,groupId)).status, "FINISHED_NO_MATCH");
  const reruns = await Promise.all([next(alice,{filters:{}}),next(alice,{filters:{}})]);
  assert.deepEqual(reruns[0],reruns[1]);
  const second = await read(sam,groupId);
  assert.equal(second.round,2);
  assert.equal(second.movies.length,50);
  assert.equal(second.totalVotes,0);
  assert.deepEqual(second.members,first.members);
  assert.ok(second.movies.every(m => m.movieId !== oldFilm));
  await rejected(vote(alice,groupId,oldFilm,"like"),"functions/invalid-argument");
  const film = second.movies[0].movieId;
  await vote(alice,groupId,film,"like");
  const votePath = ["groups",groupId,"rounds","2","votes",alice.auth.currentUser.uid];
  assert.deepEqual((await getDocFromServer(doc(alice.db,...votePath))).get("choices"),{[film]:"like"});
  await rejected(getDocFromServer(doc(sam.db,...votePath)),"permission-denied");
  await rejected(setDoc(doc(alice.db,...votePath),{choices:{}}),"permission-denied");
  assert.equal((await vote(sam,groupId,film,"like")).status,"MATCHED");
  assert.equal((await next(alice)).matchedMovieId,film);
  assert.equal((await read(alice,groupId)).totalVotes,2);
  await alice.call("deleteGroup", { groupId });
  const paths = [
    "groups/" + groupId,
    "groups/" + groupId + "/votes/" + alice.auth.currentUser.uid,
    "groups/" + groupId + "/tallies/" + oldFilm,
    votePath.join("/"),
    "groups/" + groupId + "/rounds/2/tallies/" + film,
  ];
  const root = `http://${dbHost}:${dbPort}/v1/projects/${projectId}/databases/(default)/documents/`;
  const deadline = Date.now() + 40_000;
  let statuses;
  do {
    statuses = await Promise.all(paths.map(async path =>
      (await fetch(root + path, {headers: {Authorization: "Bearer owner"}})).status));
    if (statuses.every(status => status === 404)) break;
    await new Promise(resolve => setTimeout(resolve, 200));
  } while (Date.now() < deadline);
  assert.deepEqual(statuses, paths.map(() => 404), "Le nettoyage retire les votes et les décomptes des deux tours.");
});

test("Deuxième tour sans changement de critères, puis fin sans troisième tour", async () => {
  const {groupId,movies} = await session();
  const rejectMovies = async list => {
    assert.equal(list.length, 50);
    for (const movie of list) {
      await vote(alice, groupId, movie.movieId, "pass");
      await vote(sam, groupId, movie.movieId, "pass");
    }
  };
  await rejectMovies(movies);
  await alice.call("startNextRound",{groupId});
  const second = await read(alice,groupId);
  assert.ok(second.movies.length > 0);
  assert.ok(second.movies.every(m => !movies.some(old => old.movieId === m.movieId)));
  await rejectMovies(second.movies);
  const replay = await alice.call("startNextRound",{groupId});
  assert.equal(replay.round,2);
  assert.equal(replay.status,"FINISHED_NO_MATCH");
});

test("Disponibilité du gagnant : réservée aux membres après le match et limitée au pays de la soirée", async () => {
  for (const region of ["FR","SE"]) {
    const {groupId} = await alice.call("createGroup",{name:"Plateformes " + region});
    const lookup = c => c.call("getMatchAvailability",{groupId});
    await respond(sam,(await invite(groupId)).invitationId);
    await rejected(lookup(alice),"functions/failed-precondition");
    await alice.call("updateGroupFilters",{groupId,filters:{region}});
    await alice.call("startSession",{groupId});
    const film = (await read(alice,groupId)).movies[0].movieId;
    await Promise.all([alice,sam].map(c => vote(c,groupId,film,"like")));
    await rejected(lookup(guest),"functions/permission-denied");
    const offers = await lookup(sam);
    assert.equal(offers.movieId,film);
    assert.equal(offers.region,region);
    assert.deepEqual(offers.providers,region === "FR" ? [{id:1,name:"Ciné Démo",type:"flatrate"}] : []);
    assert.deepEqual(await lookup(alice),offers);
  }
});


test("Connexion par pseudo sans divulgation de l’e-mail et suppression d’un membre actif", async () => {
  const owner = client("departing");
  await createUserWithEmailAndPassword(owner.auth, owner.email, password);
  const uid = owner.auth.currentUser.uid;
  await owner.call("createProfile", {username:owner.username});
  await signOut(owner.auth);
  await rejected(owner.call("signInWithUsername", {username:owner.username, password:"wrong-password"}),
    "functions/unauthenticated");
  await rejected(owner.call("signInWithUsername", {username:"missing" + randomUUID().slice(0,8), password}),
    "functions/unauthenticated");
  const credentials = await owner.call("signInWithUsername", {username:owner.username.toUpperCase(), password});
  assert.deepEqual(Object.keys(credentials), ["token"]);
  await signInWithCustomToken(owner.auth, credentials.token);
  assert.equal(owner.auth.currentUser.uid, uid);

  await Promise.all([follow(owner,alice), follow(alice,owner), follow(owner,sam), follow(sam,owner)]);
  const {groupId} = await owner.call("createGroup", {name:"Soirée après un départ"});
  for (const member of [alice, sam]) {
    const {invitationId} = await owner.call("inviteFriend", {groupId, username:member.username});
    await respond(member, invitationId);
  }
  await owner.call("startSession", {groupId});
  const movieId = (await read(alice, groupId)).movies[0].movieId;
  await vote(owner, groupId, movieId, "pass");
  await Promise.all([vote(alice,groupId,movieId,"like"), vote(sam,groupId,movieId,"like")]);
  const resolved = watch(alice, groupId, group => group?.status === "MATCHED");
  await deleteUser(owner.auth.currentUser);
  const matched = await resolved;
  assert.equal(matched.matchedMovieId, movieId);
  assert.equal(matched.ownerUid, alice.auth.currentUser.uid);
  assert.deepEqual(matched.members, [alice.auth.currentUser.uid, sam.auth.currentUser.uid]);
  await rejected(alice.call("searchUser", {username:owner.username}), "functions/not-found");
});

test("Friend requests can be declined, sent again and accepted without duplicate effects", async () => {
  const sender = client("sender"), receiver = client("receiver");
  for (const c of [sender, receiver]) {
    await createUserWithEmailAndPassword(c.auth, c.email, password);
    await c.call("createProfile", {username:c.username});
  }
  const respond = accept => receiver.call("respondToFriendRequest", {username:sender.username, accept});
  const edge = () => sender.call("searchUser", {username:receiver.username});
  await follow(sender, receiver);
  await respond(false);
  await respond(false);
  assert.equal((await edge()).following, false);
  await follow(sender, receiver);
  await respond(true);
  await respond(false);
  const accepted = await edge();
  assert.ok(accepted.following && accepted.followsYou);
});

test("Unfollowing a friend clears both connections until someone sends a new request", async () => {
  const sender = client("sender"), receiver = client("receiver");
  for (const c of [sender, receiver]) {
    await createUserWithEmailAndPassword(c.auth, c.email, password);
    await c.call("createProfile", {username: c.username});
  }
  const connection = (owner, peer) => getDocFromServer(
    doc(owner.db, "profiles", owner.auth.currentUser.uid, "connections", peer.auth.currentUser.uid)
  );
  async function assertDisconnected() {
    assert.equal((await connection(sender, receiver)).exists(), false);
    assert.equal((await connection(receiver, sender)).exists(), false);
  }

  await follow(sender, receiver);
  await receiver.call("respondToFriendRequest", {username: sender.username, accept: true});
  assert.equal((await connection(sender, receiver)).get("followsYou"), true);
  assert.deepEqual(await follow(receiver, sender, false), {
    username: sender.username, following: false, followsYou: false, friends: false
  });
  await assertDisconnected();
  await follow(receiver, sender, false);
  await assertDisconnected();

  await follow(sender, receiver);
  assert.deepEqual(await follow(receiver, sender, false), {
    username: sender.username, following: false, followsYou: true, friends: false
  });
  assert.deepEqual((await connection(receiver, sender)).data(), {
    username: sender.username, following: false, followsYou: true
  });
  await follow(sender, receiver, false);
  await assertDisconnected();
});
