import { ComponentFixture, TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { Router, provideRouter } from "@angular/router";
import { CartComponent } from "./cart.component";
import { environment } from "../../../environments/environment";

describe("CartComponent", () => {
  let fixture: ComponentFixture<CartComponent>;
  let component: CartComponent;
  let http: HttpTestingController;
  const cartUrl = `${environment.backendBaseUrl}/api/v1/cart`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [CartComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
      ],
    });
    fixture = TestBed.createComponent(CartComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
  });

  it("asks the backend for the cart when it starts (GET /api/v1/cart)", () => {
    fixture.detectChanges();
    const calls = http.match((r) => r.url === cartUrl && r.method === "GET");
    expect(calls.length).toBe(1);
  });

  it("keeps the movies returned by the backend in cartItems", () => {
    fixture.detectChanges();
    http
      .match((r) => r.url === cartUrl && r.method === "GET")
      .forEach((c) =>
        c.flush({ cart: [{ movieId: "tt1375666", title: "Inception" }] }),
      );
    expect(component.cartItems.length).toBe(1);
    expect(component.cartItems[0].title).toBe("Inception");
  });

  it("shows the title of each movie of the cart", () => {
    fixture.detectChanges();
    http
      .match((r) => r.url === cartUrl && r.method === "GET")
      .forEach((c) =>
        c.flush({ cart: [{ movieId: "tt1375666", title: "Inception" }] }),
      );
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      "Inception",
    );
  });

  it("removeItem sends DELETE /api/v1/cart/:movieID", () => {
    component.removeItem("tt1375666");
    const calls = http.match((r) => r.url === `${cartUrl}/tt1375666`);
    expect(calls.length).toBe(1);
    expect(calls[0].request.method).toBe("DELETE");
  });

  it("clearCart sends DELETE /api/v1/cart", () => {
    component.clearCart();
    const calls = http.match((r) => r.url === cartUrl && r.method === "DELETE");
    expect(calls.length).toBe(1);
  });

  it("proceedToCheckout goes to /checkout", () => {
    const router = TestBed.inject(Router);
    let target = "";
    router.navigate = (commands: unknown[]) => {
      target = String(commands[0]);
      return Promise.resolve(true);
    };
    component.proceedToCheckout();
    expect(target).toBe("/checkout");
  });
});
