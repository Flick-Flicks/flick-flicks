import test from "node:test";
import assert from "node:assert/strict";
import { loadMovies } from "../functions/lib/movies.js";
import { loadAvailability } from "../functions/lib/availability.js";
import { catalogLanguage, fetchMovieGenres } from "../functions/lib/movie-genres.js";

test("Les genres utilisent les identifiants officiels et la langue demandée sur TMDB", async t => {
  const genres = [{id:18, name:"Drama"}, {id:53, name:"Thriller"}];
  t.mock.method(globalThis, "fetch", async url => {
    assert.equal(url.pathname, "/3/genre/movie/list");
    assert.equal(url.searchParams.get("language"), "en-US");
    return Response.json({genres});
  });
  assert.equal(catalogLanguage(), "fr-FR");
  assert.throws(() => catalogLanguage("../../"), {code:"invalid-argument"});
  assert.deepEqual(await fetchMovieGenres("test-fictif", "en-US"), genres);
});

test("Un catalogue TMDB vide, incomplet ou avec des doublons ne remplace pas les genres", async t => {
  const mock = t.mock.method(globalThis, "fetch", async () => Response.json({}));
  for (const genres of [[], [{id:12}], [{id:12, name:"Aventure"}, {id:12, name:"Adventure"}]]) {
    mock.mock.mockImplementation(async () => Response.json({genres}));
    await assert.rejects(fetchMovieGenres("test-fictif", "fr-FR"), {code:"unavailable"});
  }
});

test("TMDB assemble 50 films uniques sur plusieurs pages en ignorant les fiches incomplètes", async t => {
  const pages = [];
  t.mock.method(globalThis, "fetch", async (url, options) => {
    assert.equal(url.hostname, "api.themoviedb.org");
    assert.equal(options.headers.Authorization, "Bearer test-fictif");
    const page = Number(url.searchParams.get("page"));
    pages.push(page);
    const movies = Array.from({length: 20}, (_, i) => {
      const id = (page - 1) * 19 + i + 1; // Adjacent pages share one title.
      return {id, title: "Film " + id, overview: "Résumé", poster_path: "/affiche.jpg"};
    });
    return Response.json({total_pages: 10, results: [null, {id: 900}, ...movies]});
  });
  const films = await loadMovies("test-fictif");
  assert.deepEqual(pages, [1, 2, 3]);
  assert.deepEqual(films.map(f => f.movieId), Array.from({length: 50}, (_, i) => i + 1));
  assert.equal(films[0].posterPath, "/affiche.jpg");
});

test("Le deuxième tour trouve 50 nouveaux films même au-delà des cinq premières pages", async () => {
  const firstRound = Array.from({length: 50}, (_, i) => i + 1);
  const visited = [];
  const films = await loadMovies("test-fictif", undefined, firstRound, async page => {
    visited.push(page);
    const movies = Array.from({length: 18}, (_, i) => {
      const movieId = (page - 1) * 18 + i + 1;
      return {movieId, title: "Film " + movieId, overview: "", posterPath: null};
    });
    return {totalPages: 1000, movies};
  });
  assert.deepEqual(visited, [1, 2, 3, 4, 5, 6]);
  assert.deepEqual(films.map(f => f.movieId), Array.from({length: 50}, (_, i) => i + 51));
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
