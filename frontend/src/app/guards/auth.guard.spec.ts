import { Component } from "@angular/core";
import { TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
  TestRequest,
} from "@angular/common/http/testing";
import { provideRouter, Router } from "@angular/router";
import { authGuard, guestGuard } from "./auth.guard";
import { AuthService } from "../services/auth.service";
import { environment } from "../../environments/environment";

@Component({ template: "" })
class BlankComponent {}

/**
 * Unit tests of authGuard and guestGuard with the real router and
 * AuthService; the backend is HttpTestingController.
 *   - authGuard: opens the page with a session, goes to "/" without one or
 *     when the backend fails
 *   - guestGuard: the login page goes to /home with a session
 */
describe("authGuard and guestGuard", () => {
  let router: Router;
  let http: HttpTestingController;
  let auth: AuthService;
  const authenticateUrl = `${environment.backendBaseUrl}/api/v1/user/authenticate`;
  const user = { id: 490001, email: "jbrown@ics185.edu" };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: "", component: BlankComponent, canActivate: [guestGuard] },
          { path: "home", component: BlankComponent },
          { path: "cart", component: BlankComponent, canActivate: [authGuard] },
        ]),
      ],
    });
    router = TestBed.inject(Router);
    http = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
  });

  afterEach(() => http.verify());

  /**
   * Navigates to `url` and answers every GET /authenticate made on the way
   * (a redirect to "/" asks again through guestGuard) until it ends.
   */
  async function navigateWith(url: string, answer: (req: TestRequest) => void) {
    let finished = false;
    const done = router.navigateByUrl(url).finally(() => (finished = true));
    while (!finished) {
      await new Promise((resolve) => setTimeout(resolve));
      http.match(authenticateUrl).forEach(answer);
    }
    await done;
  }

  describe("authGuard", () => {
    it("opens the page without a request when currentUser is set", async () => {
      auth.currentUser = user;
      await router.navigateByUrl("/cart");
      expect(router.url).toBe("/cart");
    });

    it("opens the page when the backend has a session, and restores currentUser", async () => {
      await navigateWith("/cart", (req) => req.flush(user));
      expect(router.url).toBe("/cart");
      expect(auth.currentUser).toEqual(user);
    });

    it("goes to the login page when the backend answers 401", async () => {
      await navigateWith("/cart", (req) =>
        req.flush(
          { success: false, error: "Not authenticated" },
          { status: 401, statusText: "Unauthorized" },
        ),
      );
      expect(router.url).toBe("/");
      expect(auth.currentUser).toBeUndefined();
    });

    it("goes to the login page when the backend fails or cannot be reached", async () => {
      await navigateWith("/cart", (req) =>
        req.flush(null, { status: 500, statusText: "Server Error" }),
      );
      expect(router.url).toBe("/");

      await navigateWith("/cart", (req) =>
        req.error(new ProgressEvent("error")),
      );
      expect(router.url).toBe("/");
    });
  });

  describe("guestGuard (login page)", () => {
    it("goes to /home when currentUser is set", async () => {
      auth.currentUser = user;
      await router.navigateByUrl("/");
      expect(router.url).toBe("/home");
    });

    it("goes to /home when the backend has a session", async () => {
      await navigateWith("/", (req) => req.flush(user));
      expect(router.url).toBe("/home");
    });

    it("opens the login page without a session", async () => {
      await navigateWith("/", (req) =>
        req.flush(
          { success: false, error: "Not authenticated" },
          { status: 401, statusText: "Unauthorized" },
        ),
      );
      expect(router.url).toBe("/");
    });
  });
});
