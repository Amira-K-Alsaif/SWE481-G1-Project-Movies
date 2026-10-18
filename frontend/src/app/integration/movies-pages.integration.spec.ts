import { TestBed } from "@angular/core/testing";
import { NO_ERRORS_SCHEMA } from "@angular/core";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { ActivatedRoute, provideRouter } from "@angular/router";
import { NgIconComponent } from "@ng-icons/core";
import { MovieListComponent } from "../pages/movie-list/movie-list.component";
import { MovieDetailComponent } from "../pages/movie-detail/movie-detail.component";
import { StarDetailComponent } from "../pages/star-detail/star-detail.component";
import { AuthService } from "../services/auth.service";
import { environment } from "../../environments/environment";
import { MARLON_BRANDO, MATCH_POINT } from "../../testing/movie-fixtures";

/**
 * Integration tests: the Movies pages work together with the real MovieService.
 * Only the network is replaced (HttpTestingController), so each test checks the
 * whole path: the page asks the service, the service sends the right HTTP
 * request, and the page shows the answer.
 */
describe("Movies pages with the real MovieService", () => {
  const api = `${environment.backendBaseUrl}/api/v1/movie`;
  let http: HttpTestingController;

  /** `params` simulates the route (/movies/:id) and `query` the URL query. */
  function setup(
    params: Record<string, string> = {},
    query: Record<string, string> = {},
  ) {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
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
    const route = TestBed.inject(ActivatedRoute);
    Object.assign(route.snapshot.params, params);
    Object.assign(route.snapshot.queryParams, query);
    http = TestBed.inject(HttpTestingController);
  }

  function hrefsOf(element: HTMLElement): string[] {
    return Array.from(element.querySelectorAll("a")).map(
      (a) => a.getAttribute("href") ?? "",
    );
  }

  it("movie list: asks for the first page with the search and shows the movies it receives", () => {
    setup();
    const fixture = TestBed.createComponent(MovieListComponent);
    fixture.detectChanges();

    const req = http.expectOne(`${api}/search`);
    expect(req.request.method).withContext("HTTP method").toBe("POST");
    expect(req.request.body)
      .withContext("request body")
      .toEqual({
        search: jasmine.objectContaining({
          page: 1,
          pageSize: 12,
          sortBy: "title",
          sortOrder: "asc",
        }),
      });
    req.flush({ movies: [MATCH_POINT], totalCount: 1 });
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.textContent)
      .withContext("title shown")
      .toContain("Match Point");
    expect(hrefsOf(element))
      .withContext("link of the movie")
      .toContain("/movies/tt0416320");
  });

  it("movie list: opened from a genre link, it asks for the movies of that genre", () => {
    setup({}, { genre: "18", genreText: "Romance" });
    const fixture = TestBed.createComponent(MovieListComponent);
    fixture.detectChanges();

    const req = http.expectOne(
      `${api}/genre/18?page=1&pageSize=12&sortBy=title&sortOrder=asc`,
    );
    expect(req.request.method).withContext("HTTP method").toBe("GET");
    req.flush({ movies: [MATCH_POINT], totalCount: 1 });
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.textContent)
      .withContext("title shown")
      .toContain("Match Point");
    expect(element.textContent)
      .withContext("genre name shown")
      .toContain("Romance");
  });

  it("movie detail: asks for the movie in the URL and shows it with links to its stars", () => {
    setup({ id: MATCH_POINT.id });
    const fixture = TestBed.createComponent(MovieDetailComponent);
    fixture.detectChanges();

    const req = http.expectOne(`${api}/movie/tt0416320`);
    expect(req.request.method).withContext("HTTP method").toBe("GET");
    req.flush(MATCH_POINT);
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.textContent).withContext("title").toContain("Match Point");
    expect(element.textContent)
      .withContext("director")
      .toContain("Woody Allen");
    expect(hrefsOf(element))
      .withContext("links of the stars")
      .toEqual(
        jasmine.arrayContaining(["/stars/nm0328828", "/stars/nm0424060"]),
      );
  });

  it("star detail: asks for the star in the URL and shows the name and the filmography", () => {
    setup({ id: MARLON_BRANDO.id });
    const fixture = TestBed.createComponent(StarDetailComponent);
    fixture.componentInstance.ngOnInit();

    const req = http.expectOne(`${api}/star/nm0000008`);
    expect(req.request.method).withContext("HTTP method").toBe("GET");
    req.flush(MARLON_BRANDO);

    // Fails here while the page never stores the star it loaded.
    expect(fixture.componentInstance.star)
      .withContext("star kept")
      .toEqual(MARLON_BRANDO);
    if (!fixture.componentInstance.star) {
      return; // nothing to render yet, the line above already reports why
    }

    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.textContent).withContext("name").toContain("Marlon Brando");
    expect(hrefsOf(element))
      .withContext("links of the movies")
      .toEqual(
        jasmine.arrayContaining(["/movies/tt0145937", "/movies/tt0227445"]),
      );
  });
});
