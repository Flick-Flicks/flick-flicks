import { readFileSync } from "node:fs";
import { parseEnv } from "node:util";
import { catalogLanguages, readMovieGenreCatalog } from "../functions/lib/movie-genres.js";

const config = JSON.parse(readFileSync(new URL("../firebase.json", import.meta.url), "utf8"));
const { host, port } = config.emulators.firestore;
process.env.FIRESTORE_EMULATOR_HOST = `${host}:${port}`;
process.env.GCLOUD_PROJECT = "demo-flick-flicks";
const { db } = await import("../functions/lib/common.js");
const localSecrets = parseEnv(readFileSync(new URL("../functions/.secret.local", import.meta.url), "utf8"));
const token = process.env.TMDB_READ_TOKEN || localSecrets.TMDB_READ_TOKEN;
try {
  for (const language of catalogLanguages) {
    const catalog = await readMovieGenreCatalog(db, token, language, token === "fixture-only", true);
    console.log(`movieCatalog/genres-${language} — ${catalog.genres.length} genres (${catalog.source})`);
  }
} finally {
  await db.terminate();
}
