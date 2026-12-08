import { HttpsError } from "firebase-functions/v2/https";

export interface Filters {
  genres: number[]; maxMinutes: number | null; yearFrom: number | null;
  originalLanguage: string | null; minRating: number | null; region: string; providers: number[];
}
const invalid = (field: string) => new HttpsError("invalid-argument", "Filtre invalide : " + field);
function ids(value: unknown, field: string): number[] {
  if (value === undefined) return [];
  if (!Array.isArray(value) || value.length > 20 || value.some(id => !Number.isSafeInteger(id) || id <= 0)) throw invalid(field);
  return [...new Set<number>(value)].sort((a,b) => a-b);
}
function numberIn(value: unknown, field: string, min: number, max: number, integer = true): number | null {
  if (value == null) return null;
  if (typeof value !== "number" || !Number.isFinite(value) || value < min || value > max || (integer && !Number.isInteger(value))) throw invalid(field);
  return value;
}
export function regionOf(v: unknown = "FR") {
  if (typeof v !== "string" || !/^[a-z]{2}$/i.test(v)) throw invalid("region");
  return v.toUpperCase();
}
export function normalizeFilters(raw: unknown = {}): Filters {
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) throw invalid("filters");
  const f = raw as Record<string, unknown>;
  const allowed = ["genres","maxMinutes","yearFrom","originalLanguage","minRating","region","providers"];
  if (Object.keys(f).some(k => !allowed.includes(k))) throw invalid("paramètre inconnu");
  if (f.originalLanguage != null && (typeof f.originalLanguage !== "string" || !/^[a-z]{2}$/i.test(f.originalLanguage))) throw invalid("originalLanguage");
  return {
    genres: ids(f.genres,"genres"), maxMinutes: numberIn(f.maxMinutes,"maxMinutes",1,600),
    yearFrom: numberIn(f.yearFrom,"yearFrom",1880, new Date().getUTCFullYear()+5),
    originalLanguage: typeof f.originalLanguage === "string" ? f.originalLanguage.toLowerCase() : null,
    minRating: numberIn(f.minRating,"minRating",0,10,false), region: regionOf(f.region), providers: ids(f.providers,"providers")
  };
}
export function discoverParams(f: Filters) {
  const p = new URLSearchParams({ language: "fr-FR", include_adult: "false", sort_by: "popularity.desc", page: "1", region: f.region });
  if (f.genres.length) p.set("with_genres", f.genres.join("|"));
  if (f.maxMinutes !== null) { p.set("with_runtime.gte", "1"); p.set("with_runtime.lte", String(f.maxMinutes)); }
  if (f.yearFrom !== null) p.set("primary_release_date.gte", f.yearFrom + "-01-01");
  if (f.originalLanguage) p.set("with_original_language", f.originalLanguage);
  if (f.minRating !== null) { p.set("vote_average.gte", String(f.minRating)); p.set("vote_count.gte", "50"); }
  if (f.providers.length) { p.set("with_watch_providers", f.providers.join("|")); p.set("watch_region", f.region); p.set("with_watch_monetization_types","flatrate"); }
  return p;
}
