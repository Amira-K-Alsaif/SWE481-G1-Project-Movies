import { TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
    HttpTestingController,
    provideHttpClientTesting,
} from "@angular/common/http/testing";
import { provideRouter } from "@angular/router";
import { CartComponent } from "../pages/cart/cart.component";
import { CheckoutComponent } from "../pages/checkout/checkout.component";
import { AuthService } from "../services/auth.service";
import { environment } from "../../environments/environment";
import {
    clickButton,
    collectUnhandledErrors,
    query,
    text,
    type,
} from "../../testing/dom-helpers";

/**
 * The Cart pages with the real CartService. Only the network is faked, so each
 * test follows a request from the page to the service and back.
 */
describe("Cart pages with the real CartService", () => {
    const api = `${environment.backendBaseUrl}/api/v1/cart`;
    let http: HttpTestingController;

    function setup() {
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
        http = TestBed.inject(HttpTestingController);
    }

    it("cart page: asks for the cart and shows the movies it receives", () => {
        setup();
        const fixture = TestBed.createComponent(CartComponent);
        fixture.detectChanges();

        const calls = http.match((r) => r.url === api && r.method === "GET");
        expect(calls.length).withContext("GET /api/v1/cart requests").toBe(1);
        calls[0].flush({
            cart: [
                { movieId: "tt1375666", title: "Inception" },
                { movieId: "tt0468569", title: "The Dark Knight" },
            ],
        });

        const page = text(fixture);
        expect(page).withContext("first movie").toContain("Inception");
        expect(page).withContext("second movie").toContain("The Dark Knight");
        expect(page)
            .withContext("empty message")
            .not.toContain("Your cart is empty");
    });

    it("cart page: the Remove and Clear Cart buttons send their requests", () => {
        setup();
        const fixture = TestBed.createComponent(CartComponent);
        fixture.detectChanges();
        http
            .match((r) => r.url === api && r.method === "GET")
            .forEach((c) =>
                c.flush({ cart: [{ movieId: "tt1375666", title: "Inception" }] }),
            );
        fixture.detectChanges();

        clickButton(fixture, "Remove");
        const removes = http.match(
            (r) => r.url === `${api}/tt1375666` && r.method === "DELETE",
        );
        expect(removes.length).withContext("Remove: DELETE requests").toBe(1);

        clickButton(fixture, "Clear Cart");
        const clears = http.match((r) => r.url === api && r.method === "DELETE");
        expect(clears.length).withContext("Clear Cart: DELETE requests").toBe(1);
    });

    it("checkout page: sends what the customer typed and shows the error of a refused payment", async () => {
        setup();
        const unhandled = collectUnhandledErrors();
        try {
            const fixture = TestBed.createComponent(CheckoutComponent);
            fixture.detectChanges();
            await fixture.whenStable();

            type(fixture, "#firstName", "John");
            type(fixture, "#lastName", "Doe");
            type(fixture, "#cardNumber", "0000000000000000");
            type(fixture, "#expiration", "2027-01-01");
            query<HTMLFormElement>(fixture, "form").dispatchEvent(
                new Event("submit"),
            );

            const calls = http.match(
                (r) => r.url === `${api}/checkout` && r.method === "POST",
            );
            expect(calls.length).withContext("POST checkout requests").toBe(1);
            expect(calls[0].request.body.firstName).toBe("John");
            expect(calls[0].request.body.lastName).toBe("Doe");
            expect(calls[0].request.body.cardNumber).toBe("0000000000000000");
            expect(calls[0].request.body.expiration).toBe("2027-01-01");

            calls[0].flush(
                { success: false, error: "Invalid payment information" },
                { status: 400, statusText: "Bad Request" },
            );
            await new Promise((resolve) => setTimeout(resolve));

            expect(text(fixture)).toContain("Invalid payment information");
            expect(unhandled.errors)
                .withContext("the page must handle every backend error itself")
                .toEqual([]);
        } finally {
            unhandled.stop();
        }
    });
});