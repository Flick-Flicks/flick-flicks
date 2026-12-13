import { HttpsError } from "firebase-functions/v2/https";
import { demoSelection } from "./demo-movies";
import { discoverParams, normalizeFilters, type Filters } from "./filters";

export interface Movie {
  movieId: number;
  title: string;
  overview: string;
  posterPath: string | null;
}

const moviesPerRound = 50;
const lastDiscoverPage = 500; // Highest page accepted by TMDB.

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
  if (fixtureMode(token)) return demoSelection(filters, seen, moviesPerRound);

  const selection: Movie[] = [];
  for (let page = 1; page <= lastDiscoverPage; page++) {
    const result = await getPage(page);
    for (const movie of result.movies) {
      if (seen.has(movie.movieId)) continue;
      seen.add(movie.movieId);
      selection.push(movie);
      if (selection.length === moviesPerRound) return selection;
    }
    if (page >= result.totalPages) break;
  }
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
