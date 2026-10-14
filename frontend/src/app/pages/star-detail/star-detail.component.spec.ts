import { ComponentFixture, TestBed } from "@angular/core/testing";
import { ActivatedRoute, provideRouter } from "@angular/router";
import { of } from "rxjs";
import { StarDetailComponent } from "./star-detail.component";
import { MovieService } from "../../services/movie.service";
import { AuthService } from "../../services/auth.service";
import { MARLON_BRANDO } from "../../../testing/movie-fixtures";

/**
 * Unit tests for the star detail page. MovieService is a spy, so the tests
 * describe what the page must do with a star and its filmography.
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

  it("asks the backend for the star whose id is in the URL", () => {
    component.ngOnInit();
    expect(movieService.getStarDetails).toHaveBeenCalledOnceWith("nm0000008");
  });

  it("keeps the star it received", () => {
    component.ngOnInit();
    expect(component.star).toEqual(MARLON_BRANDO);
  });

  it("shows the name, the birth year and the filmography as links", () => {
    component.ngOnInit();
    // Fails here while the page never stores the star it loaded.
    expect(component.star).toEqual(MARLON_BRANDO);
    if (!component.star) {
      return; // nothing to render yet, the line above already reports why
    }

    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.textContent).toContain("Marlon Brando");
    expect(element.textContent).toContain("1924");
    const hrefs = Array.from(element.querySelectorAll("a")).map((a) =>
      a.getAttribute("href"),
    );
    expect(hrefs).toContain("/movies/tt0145937");
    expect(hrefs).toContain("/movies/tt0227445");
  });
});
