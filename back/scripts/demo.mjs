// Only the demo project and local emulators are addressed by this script.
import { initializeApp, deleteApp } from "firebase/app";
import { getAuth, connectAuthEmulator, createUserWithEmailAndPassword, signInWithEmailAndPassword } from "firebase/auth";
import { getFunctions, connectFunctionsEmulator, httpsCallable } from "firebase/functions";
import { getFirestore, connectFirestoreEmulator, collection, doc, query, where, getDocFromServer, getDocsFromServer, terminate } from "firebase/firestore";
const apps = [];
async function localAccount(name) {
  const app = initializeApp({ projectId: "demo-flick-flicks", apiKey: "demo-api-key", appId: "1:123:web:demo" }, name);
  apps.push(app);
  const auth = getAuth(app);
  connectAuthEmulator(auth, "http://127.0.0.1:9099", { disableWarnings: true });
  const email = name + "@flick.test";
  const password = "Cinema123!";
  try { await createUserWithEmailAndPassword(auth, email, password); }
  catch (e) {
    if (e.code !== "auth/email-already-in-use") throw e;
    await signInWithEmailAndPassword(auth, email, password);
  }
  const fn = getFunctions(app);
  connectFunctionsEmulator(fn, "127.0.0.1", 5001);
  const db = getFirestore(app);
  connectFirestoreEmulator(db, "127.0.0.1", 8181);
  const call = async (name, input) => (await httpsCallable(fn, name)(input)).data;
  const uid = auth.currentUser.uid;
  const profile = await getDocFromServer(doc(db,"profiles",uid));
  const username = profile.exists() ? profile.get("username") : (await call("createProfile",{username:name})).username;
  return { app, db, uid, username, call };
}
async function demonstrateRounds(alice, sam) {
  const {groupId} = await alice.call("createGroup", {name:"Deuxième chance", requestId:"demo-second-round-v1"});
  const groupRef = doc(alice.db,"groups",groupId);
  const readGroup = async () => (await getDocFromServer(groupRef)).data();
  let group = await readGroup();
  if (group.status === "WAITING") {
    if (!group.members.includes(sam.uid)) {
      const {invitationId} = await alice.call("inviteFriend",{groupId,username:sam.username});
      await sam.call("respondToInvitation",{invitationId,accept:true});
    }
    await alice.call("updateGroupFilters",{groupId,filters:{genres:[35],region:"FR"}});
    await alice.call("startSession",{groupId});
    group = await readGroup();
  }
  const swipeBoth = (movieId, choice) => Promise.all([alice,sam].map(c =>
    c.call("submitSwipe",{groupId,movieId,choice})));
  if ((group.round ?? 1) === 1 && group.status === "VOTING") {
    for (const movie of group.movies) await swipeBoth(movie.movieId,"pass");
    group = await readGroup();
  }
  if (group.status === "FINISHED_NO_MATCH" && group.round !== 2) {
    await alice.call("startNextRound",{groupId,filters:{region:"FR"}});
    group = await readGroup();
  }
  if (group.round === 2 && group.status === "VOTING") await swipeBoth(group.movies[0].movieId,"like");
  group = await readGroup();
  if (group.round !== 2 || group.status !== "MATCHED") throw new Error("La démo attendait un match au deuxième tour.");
  const offers = await sam.call("getMatchAvailability",{groupId});
  console.log(JSON.stringify({groupId,round:group.round,status:group.status,
    film:group.movies.find(m => m.movieId === offers.movieId)?.title, ...offers},null,2));
}

async function pendingInvite(alice, sam) {
  const db = alice.db;
  const rooms = await getDocsFromServer(query(collection(db, "groups"), where("members", "array-contains", alice.uid)));
  const name = "Soirée entre amis";
  const inbox = await getDocsFromServer(query(collection(sam.db,"invitations"),where("recipientUid","==",sam.uid)));
  const reusable = rooms.docs.find(d => d.get("ownerUid") === alice.uid && d.get("status") === "WAITING" &&
    d.get("name") === name && !d.get("members").includes(sam.uid) &&
    !inbox.docs.some(i => i.get("groupId") === d.id && i.get("status") !== "PENDING"));
  const groupId = reusable?.id ?? (await alice.call("createGroup", { name })).groupId;
  const invitation = await alice.call("inviteFriend",{groupId,username:sam.username});
  console.log("Invitation de @" + alice.username + " pour @" + sam.username + " :", invitation.status, invitation.invitationId);
}

try {
  const alice = await localAccount("alice");
  const sam = await localAccount("sam");
  await Promise.all([alice.call("setFollow",{username:sam.username,following:true}),sam.call("setFollow",{username:alice.username,following:true})]);
  if (process.argv.includes("--round")) await demonstrateRounds(alice,sam);
  else await pendingInvite(alice,sam);
  await Promise.all([terminate(alice.db),terminate(sam.db)]);
} finally { await Promise.all(apps.map(deleteApp)); }
