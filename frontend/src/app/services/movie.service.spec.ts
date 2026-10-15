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
 * Unit tests for MovieService: every method must call the documented
 * `/api/v1/movie/...` endpoint, and `loadGenres` must keep the genres it fetched.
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

  describe("loadGenres", () => {
    it("requests GET /genres", () => {
      service.loadGenres();
      const req = http.expectOne(`${api}/genres`);
      expect(req.request.method).toBe("GET");
      req.flush(GENRES);
    });

    it("keeps the fetched genres in `genres`", () => {
      service.loadGenres();
      http.expectOne(`${api}/genres`).flush(GENRES);
      expect(service.genres).toEqual(GENRES);
    });
  });

  describe("getMovieDetails", () => {
    it("requests GET /movie/:id and returns the movie", () => {
      let result: unknown;
      service.getMovieDetails(MATCH_POINT.id).subscribe((m) => (result = m));
      const req = http.expectOne(`${api}/movie/tt0416320`);
      expect(req.request.method).toBe("GET");
      req.flush(MATCH_POINT);
      expect(result).toEqual(MATCH_POINT);
    });

    it("passes a 404 (movie not found) on to the subscriber", () => {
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
      expect(status).toBe(404);
    });
  });

  describe("getStarDetails", () => {
    it("requests GET /star/:id and returns the star", () => {
      let result: unknown;
      service.getStarDetails(MARLON_BRANDO.id).subscribe((s) => (result = s));
      const req = http.expectOne(`${api}/star/nm0000008`);
      expect(req.request.method).toBe("GET");
      req.flush(MARLON_BRANDO);
      expect(result).toEqual(MARLON_BRANDO);
    });

    it("passes a 404 (star not found) on to the subscriber", () => {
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
      expect(status).toBe(404);
    });
  });

  describe("getMoviesByGenre", () => {
    it("uses page 1, 12 per page, sorted by title ascending by default", () => {
      service.getMoviesByGenre(18).subscribe();
      const req = http.expectOne(
        `${api}/genre/18?page=1&pageSize=12&sortBy=title&sortOrder=asc`,
      );
      expect(req.request.method).toBe("GET");
      req.flush({ movies: [], totalCount: 0 });
    });

    it("sends the requested page, size and sorting", () => {
      service.getMoviesByGenre(18, 3, 25, "rating", "desc").subscribe();
      http
        .expectOne(
          `${api}/genre/18?page=3&pageSize=25&sortBy=rating&sortOrder=desc`,
        )
        .flush({ movies: [], totalCount: 0 });
    });
  });

  describe("getMoviesByLetter", () => {
    it("requests GET /title/:letter with the default paging", () => {
      service.getMoviesByLetter("A").subscribe();
      const req = http.expectOne(
        `${api}/title/A?page=1&pageSize=12&sortBy=title&sortOrder=asc`,
      );
      expect(req.request.method).toBe("GET");
      req.flush({ movies: [], totalCount: 0 });
    });
  });

  describe("getMovies (search)", () => {
    it("posts the search criteria under a `search` key", () => {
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
      expect(req.request.method).toBe("POST");
      expect(req.request.body).toEqual({ search });
      req.flush({ movies: [MATCH_POINT], totalCount: 1 });
    });
  });

  describe("fullTextSearch", () => {
    it("url-encodes the query and sends the paging", () => {
      service.fullTextSearch("match point", 2, 10).subscribe();
      const req = http.expectOne(
        `${api}/fulltext?q=match%20point&page=2&pageSize=10`,
      );
      expect(req.request.method).toBe("GET");
      req.flush({ movies: [], totalCount: 0 });
    });

    it("passes a 400 (empty query) on to the subscriber", () => {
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
      expect(status).toBe(400);
    });
  });

  describe("autocomplete", () => {
    it("url-encodes the query", () => {
      let result: unknown;
      service.autocomplete("mat ch").subscribe((r) => (result = r));
      const req = http.expectOne(`${api}/autocomplete?q=mat%20ch`);
      expect(req.request.method).toBe("GET");
      req.flush([{ id: MATCH_POINT.id, title: MATCH_POINT.title }]);
      expect(result).toEqual([{ id: "tt0416320", title: "Match Point" }]);
    });
  });
});
