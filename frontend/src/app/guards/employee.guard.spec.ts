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
import { RouterTestingHarness } from "@angular/router/testing";
import { isObservable, Observable, of } from "rxjs";
import { employeeGuard } from "./employee.guard";
import { routes } from "../app.routes";
import { environment } from "../../environments/environment";

/**
 * Unit tests of employeeGuard (the guard of the "dashboard" route).
 *
 * The guard must ask GET /api/v1/dashboard/authenticate (with the session
 * cookie) and only open the dashboard on 200. On 401 — no session, or a
 * customer session — or on an error, it must send the user to
 * /dashboard/login. Until Phase 4 the guard always lets the user in, so these
 * tests fail with "the guard must ask the backend ...".
 */
describe("employeeGuard", () => {
  let http: HttpTestingController;
  const authenticateUrl = `${environment.backendBaseUrl}/api/v1/dashboard/authenticate`;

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

  /** Runs the guard and returns everything it emits. */
  function runGuard(): (boolean | UrlTree)[] {
    const emitted: (boolean | UrlTree)[] = [];
    const result = TestBed.runInInjectionContext(() =>
      employeeGuard(
        {} as ActivatedRouteSnapshot,
        { url: "/dashboard" } as RouterStateSnapshot,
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
        "the guard must ask the backend GET /api/v1/dashboard/authenticate",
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

  it("opens the dashboard when the backend answers 200 (employee logged in)", () => {
    const emitted = runGuard();
    answerAuthenticate(200, {
      email: "classta@email.edu",
      fullname: "TA CS122B",
    });
    expect(emitted).toEqual([true]);
  });

  it("redirects to /dashboard/login when nobody is logged in (401)", () => {
    const emitted = runGuard();
    answerAuthenticate(401, { error: "Not authenticated" });
    expect(redirectedTo(emitted)).toBe("/dashboard/login");
  });

  it("redirects a customer to /dashboard/login (customer session: 401)", () => {
    const emitted = runGuard();
    answerAuthenticate(401, { error: "Not authenticated" });
    expect(emitted).not.toContain(true);
    expect(redirectedTo(emitted)).toBe("/dashboard/login");
  });

  it("redirects to /dashboard/login when the backend fails (500)", () => {
    const emitted = runGuard();
    answerAuthenticate(500, { error: "Internal error" });
    expect(redirectedTo(emitted)).toBe("/dashboard/login");
  });

  afterEach(() => http.verify({ ignoreCancelled: true }));
});

describe("employeeGuard on the app routes (direct URL access)", () => {
  let http: HttpTestingController;
  const base = environment.backendBaseUrl;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter(routes),
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  it("blocks typing /dashboard in the address bar without an employee session", async () => {
    const harness = await RouterTestingHarness.create();
    const navigation = harness.navigateByUrl("/dashboard");
    await Promise.resolve();
    const calls = http.match(
      (r) => r.url === `${base}/api/v1/dashboard/authenticate`,
    );
    expect(calls.length)
      .withContext("opening /dashboard must first check the employee session")
      .toBe(1);
    calls.forEach((c) =>
      c.flush(
        { error: "Not authenticated" },
        { status: 401, statusText: "Unauthorized" },
      ),
    );
    await navigation.catch(() => undefined);
    await harness.fixture.whenStable();
    expect(TestBed.inject(Router).url).toBe("/dashboard/login");
    http.match(() => true).forEach((c) => c.flush([]));
  });

  it("keeps /dashboard/login open without a session", async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl("/dashboard/login");
    expect(TestBed.inject(Router).url).toBe("/dashboard/login");
  });
});
