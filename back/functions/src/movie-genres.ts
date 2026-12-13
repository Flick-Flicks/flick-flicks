import { type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";
import { tmdbGet } from "./movies";

export const catalogLanguages = ["fr-FR", "en-US"] as const;
type CatalogLanguage = typeof catalogLanguages[number];
export interface CatalogOption {
  id: number;
  name: string;
}
interface MovieGenreCatalog {
  language: CatalogLanguage;
  genres: CatalogOption[];
  source: "tmdb" | "snapshot";
  checkedAt: number;
}
const maxAgeMs = 24 * 60 * 60 * 1000;

// Snapshot of GET /3/genre/movie/list, for the emulator without a TMDB token.
const snapshot: ReadonlyArray<readonly [number, string, string]> = [
  [28, "Action", "Action"],
  [12, "Aventure", "Adventure"],
  [16, "Animation", "Animation"],
  [35, "Comédie", "Comedy"],
  [80, "Crime", "Crime"],
  [99, "Documentaire", "Documentary"],
  [18, "Drame", "Drama"],
  [10751, "Familial", "Family"],
  [14, "Fantastique", "Fantasy"],
  [36, "Histoire", "History"],
  [27, "Horreur", "Horror"],
  [10402, "Musique", "Music"],
  [9648, "Mystère", "Mystery"],
  [10749, "Romance", "Romance"],
  [878, "Science-Fiction", "Science Fiction"],
  [10770, "Téléfilm", "TV Movie"],
  [53, "Thriller", "Thriller"],
  [10752, "Guerre", "War"],
  [37, "Western", "Western"],
];

export function catalogLanguage(value: unknown = "fr-FR"): CatalogLanguage {
  if (value === "fr-FR" || value === "en-US") return value;
  throw new HttpsError("invalid-argument", "Langue de catalogue inconnue.");
}

function validateGenres(data: unknown): CatalogOption[] {
  const invalid = () => new HttpsError("unavailable", "Liste des genres TMDB invalide.");
  if (!Array.isArray(data) || !data.length) throw invalid();
  const ids = new Set<number>();
  return data.map(genre => {
    if (!genre || !Number.isSafeInteger(genre.id) || genre.id <= 0 || ids.has(genre.id) ||
        typeof genre.name !== "string" || !genre.name.trim()) throw invalid();
    ids.add(genre.id);
    return { id: genre.id, name: genre.name.trim() };
  });
}

export async function fetchMovieGenres(token: string, language: CatalogLanguage) {
  const result = await tmdbGet<{genres?: unknown}>(token, "genre/movie/list", new URLSearchParams({language}));
  return validateGenres(result?.genres);
}

// The app always requests the whole list. One document publishes each translation atomically.
export async function readMovieGenreCatalog(
  db: Firestore, token: string, language: CatalogLanguage, useSnapshot: boolean, forceRefresh = false
): Promise<MovieGenreCatalog> {
  const ref = db.collection("movieCatalog").doc(`genres-${language}`);
  const checkedAt = Date.now();
  const current = (await ref.get()).data() as MovieGenreCatalog | undefined;
  if (current && (useSnapshot || (!forceRefresh && current.source === "tmdb" && checkedAt - current.checkedAt < maxAgeMs))) {
    return current;
  }

  let genres: CatalogOption[];
  if (useSnapshot) {
    genres = snapshot.map(([id, fr, en]) => ({ id, name: language === "fr-FR" ? fr : en }));
  } else {
    try {
      genres = await fetchMovieGenres(token, language);
    } catch (error) {
      if (!forceRefresh && current?.source === "tmdb" && error instanceof HttpsError && error.code === "unavailable") return current;
      throw error;
    }
  }

  const catalog: MovieGenreCatalog = { language, genres, source: useSnapshot ? "snapshot" : "tmdb", checkedAt };
  return db.runTransaction(async transaction => {
    const latest = (await transaction.get(ref)).data() as MovieGenreCatalog | undefined;
    if (latest && (useSnapshot || (latest.source === "tmdb" && latest.checkedAt >= checkedAt))) return latest;
    transaction.set(ref, catalog);
    return catalog;
  });
}
