import { TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { CartService } from "./cart.service";
import { environment } from "../../environments/environment";

describe("CartService", () => {
  let service: CartService;
  let http: HttpTestingController;
  const base = `${environment.backendBaseUrl}/api/v1/cart`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(CartService);
    http = TestBed.inject(HttpTestingController);
  });

  it("getCart sends GET /api/v1/cart", () => {
    service.getCart().subscribe();
    const calls = http.match((r) => r.url === base);
    expect(calls.length).toBe(1);
    expect(calls[0].request.method).toBe("GET");
  });

  it("addToCart sends POST /api/v1/cart with { movieId }", () => {
    service.addToCart("tt1375666").subscribe();
    const calls = http.match((r) => r.url === base);
    expect(calls.length).toBe(1);
    expect(calls[0].request.method).toBe("POST");
    expect(calls[0].request.body).toEqual({ movieId: "tt1375666" });
  });

  it("removeItem sends DELETE /api/v1/cart/:movieID", () => {
    service.removeItem("tt1375666").subscribe();
    const calls = http.match((r) => r.url === `${base}/tt1375666`);
    expect(calls.length).toBe(1);
    expect(calls[0].request.method).toBe("DELETE");
  });

  it("clearCart sends DELETE /api/v1/cart", () => {
    service.clearCart().subscribe();
    const calls = http.match((r) => r.url === base);
    expect(calls.length).toBe(1);
    expect(calls[0].request.method).toBe("DELETE");
  });

  it("checkout sends POST /api/v1/cart/checkout with the payment information", () => {
    const payment = {
      customerId: 1,
      firstName: "John",
      lastName: "Doe",
      cardNumber: "4111111111111111",
      expiration: "2027-01-01",
      items: ["tt1375666", "tt0468569"],
    };
    service.checkout(payment).subscribe();
    const calls = http.match((r) => r.url === `${base}/checkout`);
    expect(calls.length).toBe(1);
    expect(calls[0].request.method).toBe("POST");
    expect(calls[0].request.body).toEqual(payment);
  });
});
