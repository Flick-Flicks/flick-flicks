import { HttpsError } from "firebase-functions/v2/https";
import { discoverParams, normalizeFilters, type Filters } from "./filters";

export interface Movie {
  movieId: number;
  title: string;
  overview: string;
  posterPath: string | null;
}

const demo = [
  { movieId: 1, title: "Le Dernier Tram", overview: "Deux amis ratent le dernier tram et traversent la ville à pied.", genres:[35,18], minutes:95, year:2024, language:"fr", rating:7.1, regions:["FR"] },
  { movieId: 2, title: "La Carte des étoiles", overview: "Une astronome retrouve une carte annotée dans son observatoire.", genres:[878], minutes:118, year:2025, language:"ko", rating:8.2, regions:["KR","FR"] },
  { movieId: 3, title: "Le Quai du matin", overview: "Une photographe retrouve son frère sur le quai d’une petite gare.", genres:[18], minutes:105, year:2023, language:"fr", rating:7.5, regions:["FR"] },
  { movieId: 4, title: "Signal de nuit", overview: "Une équipe de radio intercepte un signal venu de l’espace.", genres:[878], minutes:110, year:2024, language:"ko", rating:7.8, regions:["KR"] }
];

export function demoHasProvider(movieId: number, region: string) {
  return demo.some(m => m.movieId === movieId && m.regions.includes(region));
}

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

export async function loadMovies(token: string, filters: Filters = normalizeFilters(), excluded: number[] = [],
  getPage = (page: number) => discoverPage(token, filters, page)): Promise<Movie[]> {
  const seen = new Set(excluded);
  if (fixtureMode(token)) {
    return demo.filter(m => {
      return !seen.has(m.movieId) && (!filters.genres.length || filters.genres.some(g => m.genres.includes(g))) &&
        (!filters.maxMinutes || m.minutes <= filters.maxMinutes) && (!filters.yearFrom || m.year >= filters.yearFrom) &&
        (!filters.originalLanguage || m.language === filters.originalLanguage) &&
        (filters.minRating === null || m.rating >= filters.minRating) &&
        (!filters.providers.length || (m.regions.includes(filters.region) && filters.providers.includes(1)));
    }).slice(0, 2).map(({movieId,title,overview}) => ({movieId,title,overview,posterPath:null}));
  }
  const selection: Movie[] = [];
  // Up to ten films were seen in round one. Usually one or two pages suffice.
  for (let page = 1; page <= 5; page++) {
    const result = await getPage(page);
    for (const movie of result.movies) {
      if (seen.has(movie.movieId)) continue;
      seen.add(movie.movieId);
      selection.push(movie);
      if (selection.length === 10) return selection;
    }
    if (page >= result.totalPages) return selection;
  }
  if (!selection.length) throw new HttpsError("unavailable", "La recherche de nouveaux films est incomplète. Réessaie ou élargis les filtres.");
  return selection;
}

export async function discoverPage(token: string, filters: Filters, page: number) {
  const params = discoverParams(filters);
  params.set("page", String(page));
  const payload = await tmdbGet<{results?: Array<Record<string, unknown>>; total_pages?: number}>(token, "discover/movie", params);
  if (!Array.isArray(payload?.results)) throw new HttpsError("unavailable", "Réponse du catalogue invalide.");
  const movies: Movie[] = [];
  for (const item of payload.results) {
    if (!item || typeof item.id !== "number" || !Number.isSafeInteger(item.id) || item.id <= 0 ||
        typeof item.title !== "string" || !item.title.trim()) continue;
    movies.push({movieId: item.id, title: item.title, overview: typeof item.overview === "string" ? item.overview : "",
      posterPath: typeof item.poster_path === "string" ? item.poster_path : null});
  }
  return {movies, totalPages: payload.total_pages ?? page};
}
