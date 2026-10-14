import { ComponentFixture, TestBed } from "@angular/core/testing";
import { NO_ERRORS_SCHEMA } from "@angular/core";
import { ActivatedRoute, provideRouter } from "@angular/router";
import { NgIconComponent } from "@ng-icons/core";
import { of } from "rxjs";
import { MovieListComponent } from "./movie-list.component";
import { MovieService } from "../../services/movie.service";
import { AuthService } from "../../services/auth.service";
import { MovieDetailResponse } from "../../models/models";
import { MATCH_POINT, syntheticMovie } from "../../../testing/movie-fixtures";

interface Page {
  movies: MovieDetailResponse[];
  totalCount: number;
}

/**
 * Unit tests for the movie list page. The backend is replaced by a spy on
 * MovieService, so these tests only describe what the page must do with the
 * answers: store and show the movies, choose the right search for the active
 * filter, and handle sorting and paging.
 */
describe("MovieListComponent", () => {
  let fixture: ComponentFixture<MovieListComponent>;
  let component: MovieListComponent;
  let movieService: jasmine.SpyObj<MovieService>;

  /** A page of `count` movies out of `total` matches. */
  function page(count: number, total = count): Page {
    return {
      movies: Array.from({ length: count }, (_, i) => syntheticMovie(i + 1)),
      totalCount: total,
    };
  }

  /** Creates the page; `query` simulates the URL query string (e.g. ?genre=18). */
  function create(query: Record<string, string> = {}, result: Page = page(3)) {
    movieService = jasmine.createSpyObj<MovieService>("MovieService", [
      "getMovies",
      "getMoviesByGenre",
      "getMoviesByLetter",
      "fullTextSearch",
    ]);
    movieService.getMovies.and.returnValue(of(result));
    movieService.getMoviesByGenre.and.returnValue(of(result));
    movieService.getMoviesByLetter.and.returnValue(of(result));
    movieService.fullTextSearch.and.returnValue(of(result));

    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: MovieService, useValue: movieService },
        {
          provide: AuthService,
          useValue: jasmine.createSpyObj<AuthService>("AuthService", [
            "logout",
          ]),
        },
      ],
    });
    TestBed.overrideComponent(MovieListComponent, {
      remove: { imports: [NgIconComponent] },
      add: { schemas: [NO_ERRORS_SCHEMA] },
    });
    Object.assign(TestBed.inject(ActivatedRoute).snapshot.queryParams, query);

    fixture = TestBed.createComponent(MovieListComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  }

  /** The text of the rendered page. */
  const text = () => (fixture.nativeElement as HTMLElement).textContent ?? "";

  describe("loading", () => {
    it("loads the first page of movies when it opens", () => {
      create({}, page(3));
      expect(movieService.getMovies).toHaveBeenCalledWith(
        jasmine.objectContaining({
          page: 1,
          pageSize: 12,
          sortBy: "title",
          sortOrder: "asc",
        }),
      );
      expect(component.movies).toEqual(page(3).movies);
    });

    it("computes the number of pages from the total count", () => {
      create({}, page(12, 30));
      expect(component.totalPages).toBe(3);
    });

    it("shows a card for every movie with title, year, rating and director", () => {
      create({}, { movies: [MATCH_POINT], totalCount: 1 });
      expect(text()).toContain("Match Point");
      expect(text()).toContain("2005");
      expect(text()).toContain("7.7");
      expect(text()).toContain("Woody Allen");
    });

    it("links the title to /movies/:id", () => {
      create({}, { movies: [MATCH_POINT], totalCount: 1 });
      const link = fixture.nativeElement.querySelector(
        'a[href="/movies/tt0416320"]',
      ) as HTMLAnchorElement | null;
      expect(link?.textContent).toContain("Match Point");
    });

    it("links every star to /stars/:id", () => {
      create({}, { movies: [MATCH_POINT], totalCount: 1 });
      const hrefs = Array.from(
        (fixture.nativeElement as HTMLElement).querySelectorAll("a"),
      ).map((a) => a.getAttribute("href"));
      expect(hrefs).toContain("/stars/nm0328828");
      expect(hrefs).toContain("/stars/nm0424060");
    });

    it("links every genre to the movies of that genre", () => {
      create({}, { movies: [MATCH_POINT], totalCount: 1 });
      const hrefs = Array.from(
        (fixture.nativeElement as HTMLElement).querySelectorAll("a"),
      ).map((a) => a.getAttribute("href") ?? "");
      expect(hrefs.some((h) => h.startsWith("/movies?genre=18"))).toBeTrue();
    });
  });

  describe("choosing the search that matches the active filter", () => {
    it("browses by genre when ?genre= is in the URL", () => {
      create({ genre: "18", genreText: "Romance" });
      expect(movieService.getMoviesByGenre).toHaveBeenCalledWith(
        18,
        1,
        12,
        "title",
        "asc",
      );
      expect(movieService.getMovies).not.toHaveBeenCalled();
      expect(movieService.fullTextSearch).not.toHaveBeenCalled();
      expect(movieService.getMoviesByLetter).not.toHaveBeenCalled();
      expect(text()).toContain("Romance");
    });

    it("browses by title letter when a letter filter is set", () => {
      create();
      movieService.getMoviesByGenre.calls.reset();
      movieService.getMovies.calls.reset();
      movieService.fullTextSearch.calls.reset();
      movieService.getMoviesByLetter.calls.reset();
      component.filters.letter = "A";
      component.loadMovies();
      expect(movieService.getMoviesByLetter).toHaveBeenCalledWith(
        "A",
        1,
        12,
        "title",
        "asc",
      );
      expect(movieService.getMovies).not.toHaveBeenCalled();
      expect(movieService.getMoviesByGenre).not.toHaveBeenCalled();
      expect(movieService.fullTextSearch).not.toHaveBeenCalled();
    });

    it("uses the full-text search when a full-text query is set", () => {
      create();
      movieService.getMoviesByGenre.calls.reset();
      movieService.getMovies.calls.reset();
      movieService.fullTextSearch.calls.reset();
      movieService.getMoviesByLetter.calls.reset();
      component.filters.fulltext = "match point";
      component.loadMovies();
      expect(movieService.fullTextSearch).toHaveBeenCalledWith(
        "match point",
        1,
        12,
      );
      expect(movieService.getMovies).not.toHaveBeenCalled();
      expect(movieService.getMoviesByGenre).not.toHaveBeenCalled();
      expect(movieService.getMoviesByLetter).not.toHaveBeenCalled();
    });

    it("uses the advanced search with the title/year/director/star filters", () => {
      create();
      movieService.getMovies.calls.reset();
      component.filters.title = "Match";
      component.filters.year = 2005;
      component.filters.director = "Woody";
      component.filters.star = "Scarlett";
      component.loadMovies();
      expect(movieService.getMovies).toHaveBeenCalledWith(
        jasmine.objectContaining({
          title: "Match",
          year: 2005,
          director: "Woody",
          star: "Scarlett",
        }),
      );
    });
  });

  describe("sorting and page size", () => {
    it("reloads from page 1 with the new sorting when the sort changes", () => {
      create({}, page(12, 30));
      component.currentPage = 3;
      movieService.getMovies.calls.reset();
      component.filters.sortBy = "rating";
      component.filters.sortOrder = "desc";
      component.onSortChange();
      expect(component.currentPage).toBe(1);
      expect(movieService.getMovies).toHaveBeenCalledWith(
        jasmine.objectContaining({
          page: 1,
          sortBy: "rating",
          sortOrder: "desc",
        }),
      );
    });

    it("reloads from page 1 with the new size when the page size changes", () => {
      create({}, page(12, 30));
      component.currentPage = 2;
      movieService.getMovies.calls.reset();
      component.moviesPerPage = 25;
      component.onPageSizeChange();
      expect(component.currentPage).toBe(1);
      expect(movieService.getMovies).toHaveBeenCalledWith(
        jasmine.objectContaining({ page: 1, pageSize: 25 }),
      );
    });
  });

  describe("paging", () => {
    it("loads the next page", () => {
      create({}, page(12, 30));
      movieService.getMovies.calls.reset();
      component.nextPage();
      expect(component.currentPage).toBe(2);
      expect(movieService.getMovies).toHaveBeenCalledWith(
        jasmine.objectContaining({ page: 2 }),
      );
    });

    it("does not go past the last page", () => {
      create({}, page(12, 30));
      component.currentPage = 3;
      movieService.getMovies.calls.reset();
      component.nextPage();
      expect(component.currentPage).toBe(3);
      expect(movieService.getMovies).not.toHaveBeenCalled();
    });

    it("loads the previous page", () => {
      create({}, page(12, 30));
      component.currentPage = 2;
      movieService.getMovies.calls.reset();
      component.previousPage();
      expect(component.currentPage).toBe(1);
      expect(movieService.getMovies).toHaveBeenCalledWith(
        jasmine.objectContaining({ page: 1 }),
      );
    });

    it("does not go before the first page", () => {
      create({}, page(12, 30));
      movieService.getMovies.calls.reset();
      component.previousPage();
      expect(component.currentPage).toBe(1);
      expect(movieService.getMovies).not.toHaveBeenCalled();
    });
  });
});
