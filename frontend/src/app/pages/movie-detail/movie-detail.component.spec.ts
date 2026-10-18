import { ComponentFixture, TestBed } from "@angular/core/testing";
import { ActivatedRoute, provideRouter } from "@angular/router";
import { of } from "rxjs";
import { MovieDetailComponent } from "./movie-detail.component";
import { MovieService } from "../../services/movie.service";
import { AuthService } from "../../services/auth.service";
import { CartService } from "../../services/cart.service";
import { MATCH_POINT } from "../../../testing/movie-fixtures";

/**
 * Unit tests for the movie detail page. MovieService and CartService are spies.
 * There is one test per function of the page; each test goes through all the
 * cases of that function.
 */
describe("MovieDetailComponent", () => {
  let fixture: ComponentFixture<MovieDetailComponent>;
  let component: MovieDetailComponent;
  let movieService: jasmine.SpyObj<MovieService>;
  let cartService: jasmine.SpyObj<CartService>;

  function create() {
    movieService = jasmine.createSpyObj<MovieService>("MovieService", [
      "getMovieDetails",
    ]);
    movieService.getMovieDetails.and.returnValue(of(MATCH_POINT));
    cartService = jasmine.createSpyObj<CartService>("CartService", [
      "addToCart",
    ]);
    cartService.addToCart.and.returnValue(of({ message: "added" }));

    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: MovieService, useValue: movieService },
        { provide: CartService, useValue: cartService },
        {
          provide: AuthService,
          useValue: jasmine.createSpyObj<AuthService>("AuthService", [
            "logout",
          ]),
        },
      ],
    });
    // The page reads the movie id from the route: /movies/tt0416320
    Object.assign(TestBed.inject(ActivatedRoute).snapshot.params, {
      id: MATCH_POINT.id,
    });

    fixture = TestBed.createComponent(MovieDetailComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  }

  const text = () => (fixture.nativeElement as HTMLElement).textContent ?? "";

  it("ngOnInit: asks the backend for the movie whose id is in the URL and keeps it", () => {
    create();
    expect(movieService.getMovieDetails)
      .withContext("request to the backend")
      .toHaveBeenCalledOnceWith("tt0416320");
    expect(component.movie).withContext("movie kept").toEqual(MATCH_POINT);
  });

  it("rendering: shows title, year, rating and director, and links every star to /stars/:id", () => {
    create();
    expect(text()).withContext("title").toContain("Match Point");
    expect(text()).withContext("year").toContain("2005");
    expect(text()).withContext("rating").toContain("7.7");
    expect(text()).withContext("director").toContain("Woody Allen");
    const hrefs = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll("a"),
    ).map((a) => a.getAttribute("href"));
    expect(hrefs)
      .withContext("links of the stars")
      .toEqual(
        jasmine.arrayContaining(["/stars/nm0328828", "/stars/nm0424060"]),
      );
  });

  it("genreNames: lists the genre names separated by commas", () => {
    create();
    expect(component.genreNames).toBe("Romance, Drama, Thriller");
  });

  it("addToCart: adds this movie to the cart", () => {
    create();
    component.movie = MATCH_POINT;
    component.addToCart();
    expect(cartService.addToCart).toHaveBeenCalledOnceWith("tt0416320");
  });
});
