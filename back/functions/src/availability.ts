import { HttpsError } from "firebase-functions/v2/https";
import { demoHasProvider } from "./demo-movies";
import { tmdbGet } from "./movies";

const offerTypes = ["flatrate", "free", "ads", "rent", "buy"] as const;
export async function loadAvailability(movieId: number, region: string, token: string, demo: boolean) {
  if (demo) {
    const providers = demoHasProvider(movieId, region) ? [{id:1, name:"Ciné Démo", type:"flatrate"}] : [];
    return {movieId, region, providers, link:null, attribution:"Demo catalogue"};
  }
  const data = await tmdbGet<{results?: Record<string, Record<string, unknown>>}>(
    token, "movie/" + movieId + "/watch/providers", new URLSearchParams());
  if (!data?.results || typeof data.results !== "object" || Array.isArray(data.results))
    throw new HttpsError("unavailable", "Les disponibilités du film sont indisponibles.");
  const local = data.results[region];
  const providers = [];
  for (const type of offerTypes) {
    const seen = new Set<number>();
    const offers = local?.[type];
    if (!Array.isArray(offers)) continue;
    for (const offer of offers) {
      if (!offer || !Number.isSafeInteger(offer.provider_id) || offer.provider_id <= 0 ||
          typeof offer.provider_name !== "string" || !offer.provider_name.trim() || seen.has(offer.provider_id)) continue;
      seen.add(offer.provider_id);
      providers.push({id:offer.provider_id, name:offer.provider_name, type});
    }
  }
  const link = typeof local?.link === "string" && /^https:\/\/(www\.)?themoviedb\.org\//i.test(local.link) ? local.link : null;
  return {movieId, region, providers, link, attribution:"JustWatch"};
}
