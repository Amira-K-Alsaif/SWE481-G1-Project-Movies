import { ComponentFixture, TestBed } from "@angular/core/testing";
import { ActivatedRoute, provideRouter } from "@angular/router";
import { of } from "rxjs";
import { StarDetailComponent } from "./star-detail.component";
import { MovieService } from "../../services/movie.service";
import { AuthService } from "../../services/auth.service";
import { MARLON_BRANDO } from "../../../testing/movie-fixtures";

/**
 * Unit tests for the star detail page. MovieService is a spy. There is one test
 * per function of the page; each test goes through all the cases of that
 * function.
 */
describe("StarDetailComponent", () => {
  let fixture: ComponentFixture<StarDetailComponent>;
  let component: StarDetailComponent;
  let movieService: jasmine.SpyObj<MovieService>;

  beforeEach(() => {
    movieService = jasmine.createSpyObj<MovieService>("MovieService", [
      "getStarDetails",
    ]);
    movieService.getStarDetails.and.returnValue(of(MARLON_BRANDO));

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
    // The page reads the star id from the route: /stars/nm0000008
    Object.assign(TestBed.inject(ActivatedRoute).snapshot.params, {
      id: MARLON_BRANDO.id,
    });

    fixture = TestBed.createComponent(StarDetailComponent);
    component = fixture.componentInstance;
  });

  it("ngOnInit: asks the backend for the star whose id is in the URL and keeps it", () => {
    component.ngOnInit();
    expect(movieService.getStarDetails)
      .withContext("request to the backend")
      .toHaveBeenCalledOnceWith("nm0000008");
    expect(component.star).withContext("star kept").toEqual(MARLON_BRANDO);
  });

  it("rendering: shows the name, the birth year and the filmography as links", () => {
    component.ngOnInit();
    // Fails here while the page never stores the star it loaded.
    expect(component.star).withContext("star kept").toEqual(MARLON_BRANDO);
    if (!component.star) {
      return; // nothing to render yet, the line above already reports why
    }

    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.textContent).withContext("name").toContain("Marlon Brando");
    expect(element.textContent).withContext("birth year").toContain("1924");
    const hrefs = Array.from(element.querySelectorAll("a")).map((a) =>
      a.getAttribute("href"),
    );
    expect(hrefs)
      .withContext("links of the movies")
      .toEqual(
        jasmine.arrayContaining(["/movies/tt0145937", "/movies/tt0227445"]),
      );
  });
});
