import test from "node:test";
import assert from "node:assert/strict";
import { normalizeFilters, discoverParams } from "../functions/lib/filters.js";
import { usernameOf } from "../functions/lib/social.js";
import { invitationMessage, invalidToken } from "../functions/lib/push.js";

test("Pseudo canonique et refus des identifiants purement numériques ou contenant un chemin",()=>{
  assert.equal(usernameOf("  CiNe_Fan42  "),"cine_fan42");
  for(const s of ["42","123456","a/b","ab","a".repeat(25),{},null]) assert.throws(()=>usernameOf(s));
});
test("Les filtres sont validés, normalisés et sérialisés sans ambiguïté",()=>{
  const filters=normalizeFilters({genres:[35,18,18],maxMinutes:105,minRating:7.5,yearFrom:2020,originalLanguage:"KO",region:"kr",providers:[9,8]});
  const p=discoverParams(filters);
  assert.equal(p.get("with_genres"),"18|35");
  assert.equal(p.get("watch_region"),"KR"); assert.equal(p.get("with_watch_providers"),"8|9");
  assert.equal(p.get("with_watch_monetization_types"),"flatrate"); assert.equal(p.get("vote_count.gte"),"50");
  assert.equal(p.get("with_runtime.lte"),"105"); assert.equal(p.get("primary_release_date.gte"),"2020-01-01");
  assert.equal(p.get("with_original_language"),"ko"); assert.equal(p.get("vote_average.gte"),"7.5");
  for(const f of [{regions:["FR"]},{genres:["35"]},{providers:[-1]},{maxMinutes:0},{minRating:11},{region:"France"},{originalLanguage:"korean"},null])
    assert.throws(()=>normalizeFilters(f));
});
test("La notification Android contient une cible stable et le lien vers l’invitation",()=>{
  const msg=invitationMessage("appareil-essai","invitation-1","g1");
  assert.equal(msg.android.notification.tag,"invitation-1"); assert.equal(msg.token,"appareil-essai");
  assert.equal(msg.android.notification.channelId,"lobby_invitations");
  assert.deepEqual(msg.data,{type:"groupInvitation",invitationId:"invitation-1",groupId:"g1"});
  assert.ok(msg.notification.title && msg.notification.body);
  assert.equal(invalidToken("messaging/registration-token-not-registered"),true);
  assert.equal(invalidToken("messaging/internal-error"),false);
});
