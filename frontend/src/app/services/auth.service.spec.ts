import { TestBed } from "@angular/core/testing";
import { HttpErrorResponse, provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { AuthService } from "./auth.service";
import { environment } from "../../environments/environment";

/**
 * Unit tests of AuthService: URL, method, body and session cookie
 * (withCredentials: true, needed because the backend runs on another origin)
 * of every call of the User API, and errors reaching the caller.
 */
describe("AuthService", () => {
  let service: AuthService;
  let http: HttpTestingController;
  const base = `${environment.backendBaseUrl}/api/v1/user`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it("login sends POST /api/v1/user/login with { email, password } and the session cookie", () => {
    service.login("jbrown@ics185.edu", "keyboard").subscribe();
    const req = http.expectOne(`${base}/login`);
    expect(req.request.method).toBe("POST");
    expect(req.request.body).toEqual({
      email: "jbrown@ics185.edu",
      password: "keyboard",
    });
    expect(req.request.withCredentials)
      .withContext(
        "login must accept the session cookie (withCredentials: true)",
      )
      .toBeTrue();
    req.flush({});
  });

  it("login gives the user returned by the backend", () => {
    const user = {
      id: 490001,
      firstname: "James",
      lastname: "Brown",
      email: "jbrown@ics185.edu",
    };
    let received: unknown;
    service
      .login("jbrown@ics185.edu", "keyboard")
      .subscribe((u) => (received = u));
    http.expectOne(`${base}/login`).flush(user);
    expect(received).toEqual(user);
  });

  it("login passes a 401 on to the caller with the backend's error", () => {
    let error: HttpErrorResponse | undefined;
    service
      .login("jbrown@ics185.edu", "wrong")
      .subscribe({ error: (e) => (error = e) });
    http
      .expectOne(`${base}/login`)
      .flush(
        { success: false, error: "Invalid email or password" },
        { status: 401, statusText: "Unauthorized" },
      );
    expect(error?.status).toBe(401);
    expect(error?.error.error).toBe("Invalid email or password");
  });

  it("logout sends POST /api/v1/user/logout with the session cookie", () => {
    service.logout().subscribe();
    const req = http.expectOne(`${base}/logout`);
    expect(req.request.method).toBe("POST");
    expect(req.request.withCredentials)
      .withContext("logout must send the session cookie")
      .toBeTrue();
    req.flush({ success: true, message: "Logged out successfully" });
  });

  it("authenticate sends GET /api/v1/user/authenticate with the session cookie", () => {
    service.authenticate().subscribe();
    const req = http.expectOne(`${base}/authenticate`);
    expect(req.request.method).toBe("GET");
    expect(req.request.withCredentials)
      .withContext("authenticate must send the session cookie")
      .toBeTrue();
    req.flush({ id: 490001, email: "jbrown@ics185.edu" });
  });

  it("authenticate passes a 401 on to the caller", () => {
    let status = 0;
    service
      .authenticate()
      .subscribe({ error: (e: HttpErrorResponse) => (status = e.status) });
    http
      .expectOne(`${base}/authenticate`)
      .flush(
        { success: false, error: "Not authenticated" },
        { status: 401, statusText: "Unauthorized" },
      );
    expect(status).toBe(401);
  });
});
