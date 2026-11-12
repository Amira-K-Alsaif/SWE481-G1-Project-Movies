import { TestBed } from "@angular/core/testing";
import { provideRouter } from "@angular/router";
import { PageOriginService, isDetailUrl } from "./page-origin.service";

describe("isDetailUrl", () => {
  it("is true for a movie page and a star page", () => {
    expect(isDetailUrl("/movies/tt0416320")).toBeTrue();
    expect(isDetailUrl("/stars/nm0000008")).toBeTrue();
  });

  it("is false for the list, the home page and other pages", () => {
    expect(isDetailUrl("/movies")).toBeFalse();
    expect(isDetailUrl("/movies?genre=18&page=2")).toBeFalse();
    expect(isDetailUrl("/home")).toBeFalse();
    expect(isDetailUrl("/cart")).toBeFalse();
  });
});

describe("PageOriginService", () => {
  let service: PageOriginService;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
    service = TestBed.inject(PageOriginService);
  });

  afterEach(() => sessionStorage.clear());

  it("starts with the movie list", () => {
    expect(service.origin).toBe("/movies");
  });

  it("remembers the list, with its search and page, when a movie is opened from it", () => {
    service.onNavigationStart("/movies/tt1", "/movies?sortBy=rating&page=3");
    expect(service.origin).toBe("/movies?sortBy=rating&page=3");
  });

  it("keeps the first page while movie and star pages are opened one after the other", () => {
    service.onNavigationStart("/movies/tt1", "/home");
    service.onNavigationStart("/stars/nm1", "/movies/tt1");
    service.onNavigationStart("/movies/tt2", "/stars/nm1");
    expect(service.origin).toBe("/home");
  });

  it("changes when a movie is opened from another page later", () => {
    service.onNavigationStart("/movies/tt1", "/home");
    service.onNavigationStart("/movies/tt2", "/movies?page=2");
    expect(service.origin).toBe("/movies?page=2");
  });

  it("does not change when a normal page is opened", () => {
    service.onNavigationStart("/movies/tt1", "/home");
    service.onNavigationStart("/cart", "/movies/tt1");
    expect(service.origin).toBe("/home");
  });
});
