import { Component } from "@angular/core";
import { ComponentFixture, TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { provideRouter, Router } from "@angular/router";
import { HomeComponent } from "./home.component";
import { environment } from "../../../environments/environment";
import { clickButton } from "../../../testing/dom-helpers";

@Component({ template: "" })
class BlankComponent {}

/**
 * Unit tests of the customer logout on the home page (User API part only:
 * POST /api/v1/user/logout). The rest of the home page belongs to the Movies
 * tests.
 */
describe("HomeComponent logout", () => {
  let fixture: ComponentFixture<HomeComponent>;
  let http: HttpTestingController;
  let router: Router;
  const logoutUrl = `${environment.backendBaseUrl}/api/v1/user/logout`;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [HomeComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: "", component: BlankComponent },
          { path: "home", component: BlankComponent },
        ]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    await router.navigateByUrl("/home");
    fixture = TestBed.createComponent(HomeComponent);
    fixture.detectChanges();
    await fixture.whenStable();
  });

  it("sends POST /api/v1/user/logout with the session cookie", () => {
    clickButton(fixture, "Logout");
    const req = http.expectOne(logoutUrl);
    expect(req.request.method).toBe("POST");
    expect(req.request.withCredentials)
      .withContext("withCredentials: true")
      .toBeTrue();
    req.flush({ success: true, message: "Logged out successfully" });
  });

  it("goes back to the login page after logout", async () => {
    clickButton(fixture, "Logout");
    http
      .expectOne(logoutUrl)
      .flush({ success: true, message: "Logged out successfully" });
    await fixture.whenStable();
    expect(router.url).toBe("/");
  });

  afterEach(() => http.match(() => true));
});
