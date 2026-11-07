import { TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { CartBadgeService } from "./cart-badge.service";

describe("CartBadgeService", () => {
  it("does nothing without an HttpClient", () => {
    TestBed.configureTestingModule({});
    const service = TestBed.inject(CartBadgeService);
    service.refresh();
    expect(service.count()).toBe(0);
  });

  it("sets the count to the number of movies in the cart", () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const service = TestBed.inject(CartBadgeService);
    const http = TestBed.inject(HttpTestingController);
    service.refresh();
    http
      .expectOne((req) => req.url.endsWith("/api/v1/cart"))
      .flush({
        cart: [
          { movieId: "tt1", title: "A" },
          { movieId: "tt2", title: "B" },
        ],
      });
    expect(service.count()).toBe(2);
  });

  it("keeps the old count when the request fails", () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const service = TestBed.inject(CartBadgeService);
    const http = TestBed.inject(HttpTestingController);
    service.count.set(3);
    service.refresh();
    http
      .expectOne((req) => req.url.endsWith("/api/v1/cart"))
      .flush("error", { status: 500, statusText: "Server Error" });
    expect(service.count()).toBe(3);
  });
});
