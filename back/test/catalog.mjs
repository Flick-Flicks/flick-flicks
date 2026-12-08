import test from "node:test";
import assert from "node:assert/strict";
import { loadMovies } from "../functions/lib/movies.js";

test("Le catalogue TMDB filtre les fiches incomplètes, déduplique et limite la sélection à dix films", async t => {
  const movie = n => ({ id: n, title: "Film " + n, overview: "Résumé", poster_path: "/affiche.jpg" });
  t.mock.method(globalThis, "fetch", async (url, options) => {
    assert.equal(url.hostname, "api.themoviedb.org");
    assert.equal(options.headers.Authorization, "Bearer test-fictif");
    return Response.json({ results: [null, movie(1), movie(1), ...Array.from({ length: 12 }, (_, i) => movie(i + 2))] });
  });
  const films = await loadMovies("test-fictif");
  assert.deepEqual(films.map(f => f.movieId), [1,2,3,4,5,6,7,8,9,10]);
  assert.equal(films[0].posterPath, "/affiche.jpg");
});
test("Une panne de catalogue remonte une erreur temporaire", async t => {
  t.mock.method(globalThis, "fetch", async () => new Response(null, { status: 503 }));
  await assert.rejects(loadMovies("test-fictif"), e => e.code === "unavailable");
});
