import { ComponentFixture, TestBed } from "@angular/core/testing";
import { ActivatedRoute, provideRouter } from "@angular/router";
import { of } from "rxjs";
import { MovieDetailComponent } from "./movie-detail.component";
import { MovieService } from "../../services/movie.service";
import { AuthService } from "../../services/auth.service";
import { CartService } from "../../services/cart.service";
import { MATCH_POINT } from "../../../testing/movie-fixtures";

/**
 * Unit tests for the movie detail page. MovieService and CartService are spies,
 * so the tests describe what the page must show and do with a movie.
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

  it("asks the backend for the movie whose id is in the URL", () => {
    create();
    expect(movieService.getMovieDetails).toHaveBeenCalledOnceWith("tt0416320");
  });

  it("keeps the movie it received", () => {
    create();
    expect(component.movie).toEqual(MATCH_POINT);
  });

  it("shows title, year, rating and director", () => {
    create();
    expect(text()).toContain("Match Point");
    expect(text()).toContain("2005");
    expect(text()).toContain("7.7");
    expect(text()).toContain("Woody Allen");
  });

  it("lists the genre names separated by commas", () => {
    create();
    expect(component.genreNames).toBe("Romance, Drama, Thriller");
  });

  it("links every star to /stars/:id", () => {
    create();
    const hrefs = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll("a"),
    ).map((a) => a.getAttribute("href"));
    expect(hrefs).toContain("/stars/nm0328828");
    expect(hrefs).toContain("/stars/nm0424060");
  });

  it("adds this movie to the cart", () => {
    create();
    component.movie = MATCH_POINT;
    component.addToCart();
    expect(cartService.addToCart).toHaveBeenCalledOnceWith("tt0416320");
  });
});
