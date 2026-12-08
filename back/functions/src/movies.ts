import { HttpsError } from "firebase-functions/v2/https";
import { discoverParams, normalizeFilters, type Filters } from "./filters";

export interface Movie {
  movieId: number;
  title: string;
  overview: string;
  posterPath: string | null;
}

// Deux cartes suffisent pour démontrer un match et une soirée sans accord.
const demo: Movie[] = [
  { movieId: 1, title: "Le Dernier Tram", overview: "Deux amis ratent le dernier tram et traversent la ville à pied.", posterPath: null },
  { movieId: 2, title: "La Carte des étoiles", overview: "Une astronome retrouve une carte annotée dans son observatoire.", posterPath: null }
];

export const fixtureMode = (token: string) => process.env.FUNCTIONS_EMULATOR === "true" &&
  (token === "fixture-only" || process.env.GCLOUD_PROJECT === "demo-flick-flicks-tests");

export async function tmdbGet<T>(token: string, route: string, params: URLSearchParams): Promise<T> {
  if (!token || token === "fixture-only") {
    throw new HttpsError("failed-precondition", "Le catalogue TMDB doit être configuré.");
  }
  try {
    const url = new URL("https://api.themoviedb.org/3/" + route);
    url.search = params.toString();
    const response = await fetch(url, {
      headers: { Authorization: `Bearer ${token}` }, signal: AbortSignal.timeout(8000)
    });
    if (!response.ok) throw new Error("Service TMDB indisponible");
    return await response.json() as T;
  } catch {
    throw new HttpsError("unavailable", "Le catalogue est indisponible. Réessaie plus tard.");
  }
}

export async function loadMovies(token: string, filters: Filters = normalizeFilters()): Promise<Movie[]> {
  if (fixtureMode(token)) {
    const metadata = [
      { genres:[35,18], minutes:95, year:2024, language:"fr", rating:7.1, regions:["FR"] },
      { genres:[878], minutes:118, year:2025, language:"ko", rating:8.2, regions:["KR","FR"] }
    ];
    return demo.filter((_, i) => {
      const m = metadata[i];
      return (!filters.genres.length || filters.genres.some(g => m.genres.includes(g))) &&
        (!filters.maxMinutes || m.minutes <= filters.maxMinutes) && (!filters.yearFrom || m.year >= filters.yearFrom) &&
        (!filters.originalLanguage || m.language === filters.originalLanguage) &&
        (filters.minRating === null || m.rating >= filters.minRating) &&
        (!filters.providers.length || (m.regions.includes(filters.region) && filters.providers.includes(1)));
    });
  }
    const payload = await tmdbGet<{results?: Array<Record<string,unknown>>}>(token, "discover/movie", discoverParams(filters));
    if (!Array.isArray(payload?.results)) throw new HttpsError("unavailable", "Réponse du catalogue invalide.");
    const movies = new Map<number, Movie>();
    for (const item of payload.results ?? []) {
      if (!item || typeof item.id !== "number" || !Number.isSafeInteger(item.id) || item.id <= 0 ||
          typeof item.title !== "string" || !item.title.trim()) continue;
      movies.set(item.id, {
        movieId: item.id, title: item.title, overview: typeof item.overview === "string" ? item.overview : "",
        posterPath: typeof item.poster_path === "string" ? item.poster_path : null
      });
      if (movies.size === 10) break;
    }
    return [...movies.values()];
}
