import { TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import {
  ActivatedRouteSnapshot,
  provideRouter,
  Router,
  RouterStateSnapshot,
  UrlTree,
} from "@angular/router";
import { isObservable, Observable, of } from "rxjs";
import { authGuard } from "./auth.guard";
import { environment } from "../../environments/environment";

/**
 * Unit tests of authGuard (the guard of the customer pages; it is not wired
 * to any route yet, see the README).
 *
 * The guard must ask GET /api/v1/user/authenticate (with the session cookie)
 * and only open the page on 200. On 401 — no session, or an employee session
 * — or on an error, it must send the user to the login page "/". Until Phase 4
 * the guard always lets the user in, so these tests fail with "the guard must
 * ask the backend ...".
 */
describe("authGuard", () => {
  let http: HttpTestingController;
  const authenticateUrl = `${environment.backendBaseUrl}/api/v1/user/authenticate`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  function runGuard(): (boolean | UrlTree)[] {
    const emitted: (boolean | UrlTree)[] = [];
    const result = TestBed.runInInjectionContext(() =>
      authGuard(
        {} as ActivatedRouteSnapshot,
        { url: "/home" } as RouterStateSnapshot,
      ),
    );
    const stream = (isObservable(result) ? result : of(result)) as Observable<
      boolean | UrlTree
    >;
    stream.subscribe((value) => emitted.push(value));
    return emitted;
  }

  function answerAuthenticate(status: number, body: object) {
    const calls = http.match((r) => r.url === authenticateUrl);
    expect(calls.length)
      .withContext(
        "the guard must ask the backend GET /api/v1/user/authenticate",
      )
      .toBe(1);
    if (calls.length === 1) {
      expect(calls[0].request.withCredentials)
        .withContext("the session cookie must be sent (withCredentials: true)")
        .toBeTrue();
      calls[0].flush(body, { status, statusText: String(status) });
    }
  }

  function redirectedTo(emitted: (boolean | UrlTree)[]): string | null {
    const last = emitted[emitted.length - 1];
    return last instanceof UrlTree
      ? TestBed.inject(Router).serializeUrl(last)
      : null;
  }

  it("opens the page when the backend answers 200 (customer logged in)", () => {
    const emitted = runGuard();
    answerAuthenticate(200, { id: 490001, email: "jbrown@ics185.edu" });
    expect(emitted).toEqual([true]);
  });

  it("redirects to the login page when nobody is logged in (401)", () => {
    const emitted = runGuard();
    answerAuthenticate(401, { success: false, error: "Not authenticated" });
    expect(redirectedTo(emitted)).toBe("/");
  });

  it("redirects an employee-only session to the login page (401)", () => {
    const emitted = runGuard();
    answerAuthenticate(401, { success: false, error: "Not authenticated" });
    expect(emitted).not.toContain(true);
    expect(redirectedTo(emitted)).toBe("/");
  });

  it("redirects to the login page when the backend fails (500)", () => {
    const emitted = runGuard();
    answerAuthenticate(500, { error: "Internal error" });
    expect(redirectedTo(emitted)).toBe("/");
  });

  afterEach(() => http.verify({ ignoreCancelled: true }));
});
