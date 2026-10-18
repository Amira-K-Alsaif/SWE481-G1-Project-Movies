import { Component } from "@angular/core";
import { ComponentFixture, TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { provideRouter, Router } from "@angular/router";
import { DashboardLoginComponent } from "./dashboard-login.component";
import { environment } from "../../../environments/environment";
import {
  clickButton,
  FRIENDLY_ERROR,
  SERVER_FAILURES,
  query,
  text,
  type,
} from "../../../testing/dom-helpers";

@Component({ template: "" })
class BlankComponent {}

/**
 * Unit tests of the employee login page ("/dashboard/login"). The page must
 * send the form to POST /api/v1/dashboard/login, go to /dashboard on success,
 * show the backend's error when there is one ("Invalid credentials"), and
 * otherwise "Something went wrong. Please try again later.".
 */
describe("DashboardLoginComponent", () => {
  let fixture: ComponentFixture<DashboardLoginComponent>;
  let http: HttpTestingController;
  let router: Router;
  const loginUrl = `${environment.backendBaseUrl}/api/v1/dashboard/login`;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [DashboardLoginComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: "dashboard/login", component: BlankComponent },
          { path: "dashboard", component: BlankComponent },
        ]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    await router.navigateByUrl("/dashboard/login");
    fixture = TestBed.createComponent(DashboardLoginComponent);
    fixture.detectChanges();
    await fixture.whenStable();
  });

  function submit(email: string, password: string) {
    type(fixture, "#email", email);
    type(fixture, "#password", password);
    clickButton(fixture, "Sign In");
  }

  function answerLogin(body: object, status = 200) {
    http
      .expectOne(loginUrl)
      .flush(body, { status, statusText: String(status) });
    fixture.detectChanges();
  }

  it("shows an email field, a password field and a Sign In button", () => {
    expect(query<HTMLInputElement>(fixture, "#email").type).toBe("email");
    expect(query<HTMLInputElement>(fixture, "#password").type).toBe("password");
    expect(text(fixture)).toContain("Sign In");
  });

  it("sends the email and password to POST /api/v1/dashboard/login with the session cookie", () => {
    submit("classta@email.edu", "classta");
    const req = http.expectOne(loginUrl);
    expect(req.request.method).toBe("POST");
    expect(req.request.body).toEqual({
      email: "classta@email.edu",
      password: "classta",
    });
    expect(req.request.withCredentials)
      .withContext("withCredentials: true")
      .toBeTrue();
    req.flush({ email: "classta@email.edu", fullname: "TA CS122B" });
  });

  it("goes to /dashboard after a successful login", async () => {
    submit("classta@email.edu", "classta");
    answerLogin({ email: "classta@email.edu", fullname: "TA CS122B" });
    await fixture.whenStable();
    expect(router.url).toBe("/dashboard");
  });

  it("shows the backend's error 'Invalid credentials' and stays on the page after a 401", async () => {
    submit("classta@email.edu", "wrong");
    answerLogin({ error: "Invalid credentials" }, 401);
    await fixture.whenStable();
    expect(text(fixture)).toContain("Invalid credentials");
    expect(router.url).toBe("/dashboard/login");
  });

  it("shows a friendly message and stays on the page when the server fails", async () => {
    for (const [failure, fail] of SERVER_FAILURES) {
      fixture = TestBed.createComponent(DashboardLoginComponent);
      fixture.detectChanges();
      await fixture.whenStable();
      submit("classta@email.edu", "classta");
      fail(http.expectOne(loginUrl));
      fixture.detectChanges();
      expect(text(fixture)).withContext(failure).toContain(FRIENDLY_ERROR);
      expect(router.url).withContext(failure).toBe("/dashboard/login");
    }
  });

  it("does not call the backend and shows a message when the fields are empty", () => {
    submit("", "");
    expect(http.match(loginUrl).length)
      .withContext("an empty form must not be sent")
      .toBe(0);
    expect(fixture.componentInstance.errorMessage)
      .withContext("a validation message must be shown")
      .not.toBe("");
  });

  afterEach(() => http.verify());
});
