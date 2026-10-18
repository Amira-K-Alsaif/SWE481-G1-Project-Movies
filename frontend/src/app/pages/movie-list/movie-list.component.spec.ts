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
 * MovieService. There is one test per function of the page; each test goes
 * through all the cases of that function.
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

  /**
   * Creates the page (a fresh one every time, so a test can open it in several
   * situations); `query` simulates the URL query string (e.g. ?genre=18).
   */
  function create(query: Record<string, string> = {}, result: Page = page(3)) {
    TestBed.resetTestingModule();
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

  /** Forgets the calls made while the page was opening. */
  function forgetCalls() {
    movieService.getMovies.calls.reset();
    movieService.getMoviesByGenre.calls.reset();
    movieService.getMoviesByLetter.calls.reset();
    movieService.fullTextSearch.calls.reset();
  }

  /** The text of the rendered page. */
  const text = () => (fixture.nativeElement as HTMLElement).textContent ?? "";

  /** The links of the rendered page. */
  const hrefs = () =>
    Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll("a"),
    ).map((a) => a.getAttribute("href") ?? "");

  it("loadMovies: loads the first page when it opens and uses the search that matches the active filter", () => {
    create({}, page(3));
    expect(movieService.getMovies)
      .withContext("opening the page")
      .toHaveBeenCalledWith(
        jasmine.objectContaining({
          page: 1,
          pageSize: 12,
          sortBy: "title",
          sortOrder: "asc",
        }),
      );
    expect(component.movies).withContext("movies kept").toEqual(page(3).movies);

    create({}, page(12, 30));
    expect(component.totalPages)
      .withContext("pages for 30 movies, 12 per page")
      .toBe(3);

    create({ genre: "18", genreText: "Romance" });
    expect(movieService.getMoviesByGenre)
      .withContext("genre filter: search used")
      .toHaveBeenCalledWith(18, 1, 12, "title", "asc");
    expect(movieService.getMovies)
      .withContext("genre filter: advanced search not used")
      .not.toHaveBeenCalled();
    expect(movieService.fullTextSearch)
      .withContext("genre filter: full-text search not used")
      .not.toHaveBeenCalled();
    expect(movieService.getMoviesByLetter)
      .withContext("genre filter: letter search not used")
      .not.toHaveBeenCalled();
    expect(text()).withContext("genre name shown").toContain("Romance");

    create();
    forgetCalls();
    component.filters.letter = "A";
    component.loadMovies();
    expect(movieService.getMoviesByLetter)
      .withContext("letter filter: search used")
      .toHaveBeenCalledWith("A", 1, 12, "title", "asc");
    expect(movieService.getMovies)
      .withContext("letter filter: advanced search not used")
      .not.toHaveBeenCalled();
    expect(movieService.getMoviesByGenre)
      .withContext("letter filter: genre search not used")
      .not.toHaveBeenCalled();
    expect(movieService.fullTextSearch)
      .withContext("letter filter: full-text search not used")
      .not.toHaveBeenCalled();

    create();
    forgetCalls();
    component.filters.fulltext = "match point";
    component.loadMovies();
    expect(movieService.fullTextSearch)
      .withContext("full-text filter: search used")
      .toHaveBeenCalledWith("match point", 1, 12);
    expect(movieService.getMovies)
      .withContext("full-text filter: advanced search not used")
      .not.toHaveBeenCalled();
    expect(movieService.getMoviesByGenre)
      .withContext("full-text filter: genre search not used")
      .not.toHaveBeenCalled();
    expect(movieService.getMoviesByLetter)
      .withContext("full-text filter: letter search not used")
      .not.toHaveBeenCalled();

    create();
    forgetCalls();
    component.filters.title = "Match";
    component.filters.year = 2005;
    component.filters.director = "Woody";
    component.filters.star = "Scarlett";
    component.loadMovies();
    expect(movieService.getMovies)
      .withContext("title, year, director and star filters")
      .toHaveBeenCalledWith(
        jasmine.objectContaining({
          title: "Match",
          year: 2005,
          director: "Woody",
          star: "Scarlett",
        }),
      );
  });

  it("rendering: shows a card for every movie with title, year, rating, director and the links", () => {
    create({}, { movies: [MATCH_POINT], totalCount: 1 });
    expect(text()).withContext("title").toContain("Match Point");
    expect(text()).withContext("year").toContain("2005");
    expect(text()).withContext("rating").toContain("7.7");
    expect(text()).withContext("director").toContain("Woody Allen");
    expect(hrefs())
      .withContext("link of the title")
      .toContain("/movies/tt0416320");
    expect(hrefs())
      .withContext("links of the stars")
      .toEqual(
        jasmine.arrayContaining(["/stars/nm0328828", "/stars/nm0424060"]),
      );
    expect(hrefs().some((h) => h.startsWith("/movies?genre=18")))
      .withContext("link of the genre")
      .toBeTrue();
  });

  it("onSortChange: reloads from page 1 with the new sorting", () => {
    create({}, page(12, 30));
    component.currentPage = 3;
    forgetCalls();
    component.filters.sortBy = "rating";
    component.filters.sortOrder = "desc";
    component.onSortChange();
    expect(component.currentPage).withContext("current page").toBe(1);
    expect(movieService.getMovies)
      .withContext("search after the change")
      .toHaveBeenCalledWith(
        jasmine.objectContaining({
          page: 1,
          sortBy: "rating",
          sortOrder: "desc",
        }),
      );
  });

  it("onPageSizeChange: reloads from page 1 with the new page size", () => {
    create({}, page(12, 30));
    component.currentPage = 2;
    forgetCalls();
    component.moviesPerPage = 25;
    component.onPageSizeChange();
    expect(component.currentPage).withContext("current page").toBe(1);
    expect(movieService.getMovies)
      .withContext("search after the change")
      .toHaveBeenCalledWith(
        jasmine.objectContaining({ page: 1, pageSize: 25 }),
      );
  });

  it("nextPage: loads the next page and does not go past the last page", () => {
    create({}, page(12, 30));
    forgetCalls();
    component.nextPage();
    expect(component.currentPage).withContext("after nextPage").toBe(2);
    expect(movieService.getMovies)
      .withContext("search for the next page")
      .toHaveBeenCalledWith(jasmine.objectContaining({ page: 2 }));

    create({}, page(12, 30));
    component.currentPage = 3;
    forgetCalls();
    component.nextPage();
    expect(component.currentPage).withContext("on the last page").toBe(3);
    expect(movieService.getMovies)
      .withContext("no search on the last page")
      .not.toHaveBeenCalled();
  });

  it("previousPage: loads the previous page and does not go before the first page", () => {
    create({}, page(12, 30));
    component.currentPage = 2;
    forgetCalls();
    component.previousPage();
    expect(component.currentPage).withContext("after previousPage").toBe(1);
    expect(movieService.getMovies)
      .withContext("search for the previous page")
      .toHaveBeenCalledWith(jasmine.objectContaining({ page: 1 }));

    create({}, page(12, 30));
    forgetCalls();
    component.previousPage();
    expect(component.currentPage).withContext("on the first page").toBe(1);
    expect(movieService.getMovies)
      .withContext("no search on the first page")
      .not.toHaveBeenCalled();
  });
});
