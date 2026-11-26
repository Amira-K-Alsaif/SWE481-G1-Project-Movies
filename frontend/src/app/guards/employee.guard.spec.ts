import { Component } from "@angular/core";
import { TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
  TestRequest,
} from "@angular/common/http/testing";
import { provideRouter, Router } from "@angular/router";
import { employeeGuard } from "./employee.guard";
import { environment } from "../../environments/environment";

@Component({ template: "" })
class BlankComponent {}

/**
 * Unit tests of employeeGuard with the real router and DashboardService; the
 * backend is HttpTestingController. The dashboard page opens with an employee
 * session, and goes to /dashboard/login without one (401), with only a
 * customer session (403), or when the backend fails.
 */
describe("employeeGuard", () => {
  let router: Router;
  let http: HttpTestingController;
  const authenticateUrl = `${environment.backendBaseUrl}/api/v1/dashboard/authenticate`;
  const employee = { email: "classta@email.edu", fullname: "TA CS122B" };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: "dashboard/login", component: BlankComponent },
          {
            path: "dashboard",
            component: BlankComponent,
            canActivate: [employeeGuard],
          },
        ]),
      ],
    });
    router = TestBed.inject(Router);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  /** Navigates to /dashboard and answers the GET /authenticate made on the way. */
  async function openDashboard(answer: (req: TestRequest) => void) {
    let finished = false;
    const done = router
      .navigateByUrl("/dashboard")
      .finally(() => (finished = true));
    while (!finished) {
      await new Promise((resolve) => setTimeout(resolve));
      http.match(authenticateUrl).forEach(answer);
    }
    await done;
  }

  it("opens the dashboard when the backend has an employee session", async () => {
    await openDashboard((req) => req.flush(employee));
    expect(router.url).toBe("/dashboard");
  });

  it("goes to the employee login when the backend answers 401", async () => {
    await openDashboard((req) =>
      req.flush(
        { error: "Not authenticated" },
        { status: 401, statusText: "Unauthorized" },
      ),
    );
    expect(router.url).toBe("/dashboard/login");
  });

  it("goes to the employee login when only a customer session exists (403)", async () => {
    await openDashboard((req) =>
      req.flush(
        { error: "Forbidden" },
        { status: 403, statusText: "Forbidden" },
      ),
    );
    expect(router.url).toBe("/dashboard/login");
  });

  it("goes to the employee login when the backend fails or cannot be reached", async () => {
    await openDashboard((req) =>
      req.flush(null, { status: 500, statusText: "Server Error" }),
    );
    expect(router.url).toBe("/dashboard/login");

    await router.navigateByUrl("/");
    await openDashboard((req) => req.error(new ProgressEvent("error")));
    expect(router.url).toBe("/dashboard/login");
  });
});
