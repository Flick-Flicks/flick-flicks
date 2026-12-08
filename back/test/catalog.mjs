import test from "node:test";
import assert from "node:assert/strict";
import { loadMovies } from "../functions/lib/movies.js";
import { loadAvailability } from "../functions/lib/availability.js";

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

test("Deuxième tour TMDB : saute les films déjà vus et continue à la page suivante", async t => {
  const pages = [];
  t.mock.method(globalThis, "fetch", async url => {
    const page = Number(url.searchParams.get("page"));
    pages.push(page);
    const ids = page === 1 ? [1, 2, 2, 3] : [3, 4, 5];
    return Response.json({total_pages:2, results:ids.map(id => ({id, title:"Film " + id}))});
  });
  const movies = await loadMovies("test-fictif", undefined, [1, 2]);
  assert.deepEqual(movies.map(m => m.movieId), [3, 4, 5]);
  assert.deepEqual(pages, [1, 2]);
});

test("Disponibilité TMDB : pays, abonnements, location, attribution et pays sans offre", async t => {
  const p = {provider_id:7, provider_name:"Cinéma"};
  const link = "https://www.themoviedb.org/movie/42/watch?locale=FR";
  t.mock.method(globalThis, "fetch", async url => {
    assert.equal(url.pathname, "/3/movie/42/watch/providers");
    return Response.json({results:{FR:{link, flatrate:[p,p,{}], rent:[p]}, KR:{buy:[{provider_id:9,provider_name:"Autre"}]}}});
  });
  assert.deepEqual(await loadAvailability(42,"FR","test-fictif",false), {movieId:42, region:"FR", link,
    providers:[{id:7,name:"Cinéma",type:"flatrate"},{id:7,name:"Cinéma",type:"rent"}], attribution:"JustWatch"});
  const missing = await loadAvailability(42,"SE","test-fictif",false);
  assert.deepEqual(missing.providers, []);
  assert.equal(missing.link, null);
});

test("Une réponse TMDB invalide ou en panne permet de réessayer la disponibilité", async t => {
  const mock = t.mock.method(globalThis, "fetch", async () => Response.json({}));
  await assert.rejects(loadAvailability(42,"FR","test-fictif",false), e => e.code === "unavailable");
  mock.mock.mockImplementation(async () => new Response(null,{status:503}));
  await assert.rejects(loadAvailability(42,"FR","test-fictif",false), e => e.code === "unavailable");
});
