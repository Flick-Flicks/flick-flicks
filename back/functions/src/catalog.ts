import { createHash } from "node:crypto";
import { defineSecret } from "firebase-functions/params";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { caller, db, groupRef, readGroup, requireOwner, requireWaiting } from "./common";
import { normalizeFilters, regionOf, type Filters } from "./filters";
import { discoverPage, loadMovies, fixtureMode, tmdbGet } from "./movies";
import { loadAvailability } from "./availability";

export const tmdb = defineSecret("TMDB_READ_TOKEN");
async function cached<T>(key: string, ttl: number, load: () => Promise<T>): Promise<T> {
  const ref = db.collection("catalogCache").doc(createHash("sha256").update(key).digest("hex"));
  const stored = await ref.get();
  if (stored.exists && stored.get("until") > Date.now()) return stored.get("value") as T;
  const value = await load();
  await ref.set({ value, until: Date.now()+ttl });
  return value;
}
export function selection(f: Filters, excluded: number[] = []) {
  const token = tmdb.value();
  return loadMovies(token, f, excluded, page => cached(
    "discover/fr/v2/" + JSON.stringify(f) + "/" + page, 900_000, () => discoverPage(token, f, page)));
}
export const getMatchAvailability = onCall({ secrets: [tmdb] }, async request => {
  const uid = caller(request);
  const group = readGroup(await groupRef(request.data?.groupId).get());
  if (!group.members.includes(uid)) throw new HttpsError("permission-denied", "Tu ne participes pas à cette soirée.");
  const movieId = group.matchedMovieId;
  if (group.status !== "MATCHED" || !movieId) throw new HttpsError("failed-precondition", "La soirée attend un match.");
  const region = regionOf(group.filters?.region);
  const token = tmdb.value();
  const demo = group.catalogSource ? group.catalogSource === "demo" : fixtureMode(token);
  if (demo) return loadAvailability(movieId, region, token, true);
  return cached("availability/v1/" + movieId + "/" + region, 86_400_000,
    () => loadAvailability(movieId, region, token, false));
});
interface Option { id: number; name: string }
export const getCatalogOptions = onCall({ secrets: [tmdb] }, async request => {
  caller(request);
  const region = regionOf(request.data?.region);
  const token = tmdb.value();
  if (fixtureMode(token)) return { region, genres: [{id:35,name:"Comédie"},{id:18,name:"Drame"},{id:878,name:"Science-fiction"}],
    providers: ["FR","KR"].includes(region) ? [{id:1,name:"Ciné Démo"}] : [] };
  const [genres, providers] = await Promise.all([
    cached<Option[]>("genres/fr/v1", 86_400_000, async () => {
      const data = await tmdbGet<{genres: Option[]}>(token, "genre/movie/list", new URLSearchParams({language:"fr-FR"}));
      if (!Array.isArray(data.genres)) throw new HttpsError("unavailable", "Liste des genres indisponible.");
      return data.genres.map((g: {id:number;name:string}) => ({id:g.id,name:g.name}));
    }),
    cached<Option[]>("providers/fr/v1/" + region, 86_400_000, async () => {
      const data = await tmdbGet<{results: {provider_id:number;provider_name:string}[]}>(token, "watch/providers/movie", new URLSearchParams({language:"fr-FR",watch_region:region}));
      if (!Array.isArray(data.results)) throw new HttpsError("unavailable", "Liste des plateformes indisponible.");
      return data.results.map((p: {provider_id:number;provider_name:string}) => ({id:p.provider_id,name:p.provider_name}));
    })
  ]);
  return { region, genres, providers };
});
export const updateGroupFilters = onCall(async request => {
  const uid = caller(request);
  const ref = groupRef(request.data?.groupId);
  if (request.data?.filters === undefined) throw new HttpsError("invalid-argument","Indique les filtres ou {}.");
  const filters = normalizeFilters(request.data.filters);
  return db.runTransaction(async tx => {
    const group = readGroup(await tx.get(ref));
    requireOwner(group, uid); requireWaiting(group);
    tx.update(ref, { filters, filterVersion: (group.filterVersion ?? 0)+1 });
    return { filters };
  });
});
