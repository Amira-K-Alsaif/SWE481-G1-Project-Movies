import { ComponentFixture, TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { provideRouter } from "@angular/router";
import { HomeComponent } from "./home.component";
import { environment } from "../../../environments/environment";
import { MovieDetailResponse } from "../../models/models";

/**
 * Unit tests of the "Recommended for you" section of the home page (Phase 7
 * bonus): it asks the backend for 10 movies, shows a card for each one, and
 * stays hidden when there is nothing to show or the backend fails.
 */
describe("HomeComponent recommendations", () => {
  let fixture: ComponentFixture<HomeComponent>;
  let http: HttpTestingController;
  const url = `${environment.backendBaseUrl}/api/v1/recommendation?limit=10`;

  const movie = (
    id: string,
    title: string,
    rating: number,
  ): MovieDetailResponse => ({
    id,
    title,
    year: 2005,
    director: "Woody Allen",
    rating,
    genres: [{ id: 6, text: "Comedy" }],
    stars: [{ starID: "nm0000095", name: "Woody Allen" }],
  });

  const recommended = [
    movie("tt0378947", "Melinda and Melinda", 6.5),
    movie("tt0278823", "Hollywood Ending", 6.3),
  ];

  const page = () => fixture.nativeElement as HTMLElement;
  const sectionText = () => page().textContent ?? "";

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [HomeComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(HomeComponent);
    fixture.detectChanges();
  });

  afterEach(() => http.match(() => true));

  it("asks the backend for 10 recommended movies when the page opens", () => {
    const request = http.expectOne(url);
    expect(request.request.method).toBe("GET");
    request.flush({ movies: [], totalCount: 0 });
  });

  it("shows the title and a card for each recommended movie", () => {
    http.expectOne(url).flush({ movies: recommended, totalCount: 2 });
    fixture.detectChanges();

    expect(sectionText()).toContain("Recommended for you");
    const titles = Array.from(page().querySelectorAll("h5")).map((h5) =>
      h5.textContent?.trim(),
    );
    expect(titles).toEqual(["Melinda and Melinda", "Hollywood Ending"]);
  });

  it("opens the movie page from the title of a card", () => {
    http.expectOne(url).flush({ movies: recommended, totalCount: 2 });
    fixture.detectChanges();

    const link = page().querySelector("h5 a") as HTMLAnchorElement;
    expect(link.getAttribute("href")).toBe("/movies/tt0378947");
  });

  it("shows the rating first, then the year, as the other movie cards do", () => {
    http.expectOne(url).flush({ movies: recommended, totalCount: 2 });
    fixture.detectChanges();

    const rating = page().querySelector("h5 + div > span:first-child");
    expect(rating?.textContent).toContain("6.5");
    expect(rating?.nextElementSibling?.textContent).toBe("2005");
  });

  it("hides the section when there is nothing to recommend", () => {
    http.expectOne(url).flush({ movies: [], totalCount: 0 });
    fixture.detectChanges();

    expect(sectionText()).not.toContain("Recommended for you");
  });

  it("hides the section and keeps the page working when the backend fails", () => {
    http.expectOne(url).flush({}, { status: 500, statusText: "500" });
    fixture.detectChanges();

    expect(sectionText()).not.toContain("Recommended for you");
    expect(sectionText()).toContain("Discover Great Movies");
  });

  it("has no arrows while all the cards fit in the row", () => {
    http.expectOne(url).flush({ movies: recommended, totalCount: 2 });
    fixture.detectChanges();
    fixture.componentInstance.canScrollLeft = false;
    fixture.componentInstance.canScrollRight = false;
    fixture.detectChanges();

    expect(
      page().querySelector('button[aria-label="Next recommendations"]'),
    ).toBeNull();
    expect(
      page().querySelector('button[aria-label="Previous recommendations"]'),
    ).toBeNull();
  });

  it("scrolls the row to the right when the next arrow is clicked", () => {
    http.expectOne(url).flush({ movies: recommended, totalCount: 2 });
    fixture.detectChanges();
    fixture.componentInstance.canScrollRight = true;
    fixture.detectChanges();

    const row = fixture.componentInstance.recommendedRow!.nativeElement;
    const scrollBy = spyOn(row, "scrollBy");
    (
      page().querySelector(
        'button[aria-label="Next recommendations"]',
      ) as HTMLButtonElement
    ).click();

    expect(scrollBy).toHaveBeenCalledTimes(1);
    expect(
      (scrollBy.calls.mostRecent().args[0] as ScrollToOptions).left,
    ).toBeGreaterThan(0);
  });

  it("scrolls the row to the left when the previous arrow is clicked", () => {
    http.expectOne(url).flush({ movies: recommended, totalCount: 2 });
    fixture.detectChanges();
    fixture.componentInstance.canScrollLeft = true;
    fixture.detectChanges();

    const row = fixture.componentInstance.recommendedRow!.nativeElement;
    const scrollBy = spyOn(row, "scrollBy");
    (
      page().querySelector(
        'button[aria-label="Previous recommendations"]',
      ) as HTMLButtonElement
    ).click();

    expect(
      (scrollBy.calls.mostRecent().args[0] as ScrollToOptions).left,
    ).toBeLessThan(0);
  });
});
