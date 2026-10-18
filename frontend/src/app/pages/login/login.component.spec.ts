import { Component } from "@angular/core";
import { ComponentFixture, TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { provideRouter, Router } from "@angular/router";
import { LoginComponent } from "./login.component";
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
 * Unit tests of the customer login page ("/"). The backend is replaced by
 * HttpTestingController. The page must send the form to
 * POST /api/v1/user/login, go to /home on success, show the backend's error
 * when there is one, and otherwise "Something went wrong. Please try again
 * later." (500, timeout, backend down).
 */
describe("LoginComponent", () => {
  let fixture: ComponentFixture<LoginComponent>;
  let http: HttpTestingController;
  let router: Router;
  const loginUrl = `${environment.backendBaseUrl}/api/v1/user/login`;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [LoginComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: "", component: BlankComponent },
          { path: "home", component: BlankComponent },
          { path: "dashboard/login", component: BlankComponent },
        ]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    await router.navigateByUrl("/");
    fixture = TestBed.createComponent(LoginComponent);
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

  it("links to the employee dashboard login", () => {
    expect(
      query<HTMLAnchorElement>(fixture, "a[href='/dashboard/login']"),
    ).toBeTruthy();
  });

  it("sends the email and password to POST /api/v1/user/login with the session cookie", () => {
    submit("jbrown@ics185.edu", "keyboard");
    const req = http.expectOne(loginUrl);
    expect(req.request.method).toBe("POST");
    expect(req.request.body).toEqual({
      email: "jbrown@ics185.edu",
      password: "keyboard",
    });
    expect(req.request.withCredentials)
      .withContext("withCredentials: true")
      .toBeTrue();
    req.flush({
      id: 490001,
      firstname: "James",
      lastname: "Brown",
      email: "jbrown@ics185.edu",
    });
  });

  it("goes to /home after a successful login", async () => {
    submit("jbrown@ics185.edu", "keyboard");
    answerLogin({
      id: 490001,
      firstname: "James",
      lastname: "Brown",
      email: "jbrown@ics185.edu",
    });
    await fixture.whenStable();
    expect(router.url).toBe("/home");
  });

  it("shows the backend's error and stays on the page after a 401", async () => {
    submit("jbrown@ics185.edu", "wrong");
    answerLogin({ success: false, error: "Invalid email or password" }, 401);
    await fixture.whenStable();
    expect(text(fixture)).toContain("Invalid email or password");
    expect(router.url).toBe("/");
  });

  it("shows exactly the error text sent by the backend", () => {
    submit("jbrown@ics185.edu", "wrong");
    answerLogin({ success: false, error: "Your account is locked" }, 401);
    expect(text(fixture)).toContain("Your account is locked");
  });

  it("shows a friendly message and stays on the page when the server fails", async () => {
    for (const [failure, fail] of SERVER_FAILURES) {
      fixture = TestBed.createComponent(LoginComponent);
      fixture.detectChanges();
      await fixture.whenStable();
      submit("jbrown@ics185.edu", "keyboard");
      fail(http.expectOne(loginUrl));
      fixture.detectChanges();
      expect(text(fixture)).withContext(failure).toContain(FRIENDLY_ERROR);
      expect(router.url).withContext(failure).toBe("/");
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
    expect(text(fixture)).toContain(fixture.componentInstance.errorMessage);
  });

  it("never shows the password on the page", () => {
    submit("jbrown@ics185.edu", "keyboard");
    answerLogin({ success: false, error: "Invalid email or password" }, 401);
    expect(text(fixture)).not.toContain("keyboard");
  });

  afterEach(() => http.verify());
});
