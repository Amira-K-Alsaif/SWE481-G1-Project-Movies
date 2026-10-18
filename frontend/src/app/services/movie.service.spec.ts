import { TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { MovieService } from "./movie.service";
import { environment } from "../../environments/environment";
import {
  GENRES,
  MARLON_BRANDO,
  MATCH_POINT,
} from "../../testing/movie-fixtures";

/**
 * Unit tests for MovieService. There is one test per method; each test goes
 * through all the cases of that method (default values, given values, errors).
 * Every method must call the documented `/api/v1/movie/...` endpoint.
 */
describe("MovieService", () => {
  const api = `${environment.backendBaseUrl}/api/v1/movie`;
  let service: MovieService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(MovieService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
  });

  it("loadGenres: requests GET /genres and keeps the genres it fetched", () => {
    service.loadGenres();
    const req = http.expectOne(`${api}/genres`);
    expect(req.request.method).withContext("HTTP method").toBe("GET");
    req.flush(GENRES);
    expect(service.genres).withContext("genres kept").toEqual(GENRES);
  });

  it("getMovieDetails: requests GET /movie/:id, returns the movie and passes a 404 on", () => {
    let result: unknown;
    service.getMovieDetails(MATCH_POINT.id).subscribe((m) => (result = m));
    const found = http.expectOne(`${api}/movie/tt0416320`);
    expect(found.request.method)
      .withContext("existing movie: HTTP method")
      .toBe("GET");
    found.flush(MATCH_POINT);
    expect(result).withContext("existing movie: result").toEqual(MATCH_POINT);

    let status = 0;
    service.getMovieDetails("tt0000000").subscribe({
      error: (e: { status: number }) => (status = e.status),
    });
    http
      .expectOne(`${api}/movie/tt0000000`)
      .flush(
        { success: false, error: "Movie not found" },
        { status: 404, statusText: "Not Found" },
      );
    expect(status).withContext("unknown movie: status").toBe(404);
  });

  it("getStarDetails: requests GET /star/:id, returns the star and passes a 404 on", () => {
    let result: unknown;
    service.getStarDetails(MARLON_BRANDO.id).subscribe((s) => (result = s));
    const found = http.expectOne(`${api}/star/nm0000008`);
    expect(found.request.method)
      .withContext("existing star: HTTP method")
      .toBe("GET");
    found.flush(MARLON_BRANDO);
    expect(result).withContext("existing star: result").toEqual(MARLON_BRANDO);

    let status = 0;
    service.getStarDetails("nm9999999").subscribe({
      error: (e: { status: number }) => (status = e.status),
    });
    http
      .expectOne(`${api}/star/nm9999999`)
      .flush(
        { error: "Star not found" },
        { status: 404, statusText: "Not Found" },
      );
    expect(status).withContext("unknown star: status").toBe(404);
  });

  it("getMoviesByGenre: uses the default paging, and sends the requested page, size and sorting", () => {
    service.getMoviesByGenre(18).subscribe();
    const byDefault = http.expectOne(
      `${api}/genre/18?page=1&pageSize=12&sortBy=title&sortOrder=asc`,
    );
    expect(byDefault.request.method)
      .withContext("default paging: HTTP method")
      .toBe("GET");
    byDefault.flush({ movies: [], totalCount: 0 });

    service.getMoviesByGenre(18, 3, 25, "rating", "desc").subscribe();
    http
      .expectOne(
        `${api}/genre/18?page=3&pageSize=25&sortBy=rating&sortOrder=desc`,
      )
      .flush({ movies: [], totalCount: 0 });
  });

  it("getMoviesByLetter: requests GET /title/:letter with the default paging", () => {
    service.getMoviesByLetter("A").subscribe();
    const req = http.expectOne(
      `${api}/title/A?page=1&pageSize=12&sortBy=title&sortOrder=asc`,
    );
    expect(req.request.method).withContext("HTTP method").toBe("GET");
    req.flush({ movies: [], totalCount: 0 });
  });

  it("getMovies: posts the search criteria under a `search` key", () => {
    const search = {
      title: "Match",
      year: 2005,
      director: "Woody",
      star: "Scarlett",
      page: 1,
      pageSize: 12,
      sortBy: "title",
      sortOrder: "asc",
    };
    service.getMovies(search).subscribe();
    const req = http.expectOne(`${api}/search`);
    expect(req.request.method).withContext("HTTP method").toBe("POST");
    expect(req.request.body).withContext("request body").toEqual({ search });
    req.flush({ movies: [MATCH_POINT], totalCount: 1 });
  });

  it("fullTextSearch: url-encodes the query, sends the paging and passes a 400 on", () => {
    service.fullTextSearch("match point", 2, 10).subscribe();
    const req = http.expectOne(
      `${api}/fulltext?q=match%20point&page=2&pageSize=10`,
    );
    expect(req.request.method).withContext("HTTP method").toBe("GET");
    req.flush({ movies: [], totalCount: 0 });

    let status = 0;
    service.fullTextSearch("").subscribe({
      error: (e: { status: number }) => (status = e.status),
    });
    http
      .expectOne(`${api}/fulltext?q=&page=1&pageSize=12`)
      .flush(
        { error: "Query is required" },
        { status: 400, statusText: "Bad Request" },
      );
    expect(status).withContext("empty query: status").toBe(400);
  });

  it("autocomplete: url-encodes the query and returns the suggestions", () => {
    let result: unknown;
    service.autocomplete("mat ch").subscribe((r) => (result = r));
    const req = http.expectOne(`${api}/autocomplete?q=mat%20ch`);
    expect(req.request.method).withContext("HTTP method").toBe("GET");
    req.flush([{ id: MATCH_POINT.id, title: MATCH_POINT.title }]);
    expect(result)
      .withContext("suggestions")
      .toEqual([{ id: "tt0416320", title: "Match Point" }]);
  });
});
