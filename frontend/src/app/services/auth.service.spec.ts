import { TestBed } from "@angular/core/testing";
import { HttpErrorResponse, provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { AuthService } from "./auth.service";
import { environment } from "../../environments/environment";

/**
 * Unit tests of AuthService: URL, method and body of the login and logout
 * calls, and errors reaching the caller.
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

  it("login sends POST /api/v1/user/login with { email, password }", () => {
    service.login("jbrown@ics185.edu", "keyboard").subscribe();
    const req = http.expectOne(`${base}/login`);
    expect(req.request.method).toBe("POST");
    expect(req.request.body).toEqual({
      email: "jbrown@ics185.edu",
      password: "keyboard",
    });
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

  it("logout sends POST /api/v1/user/logout", () => {
    service.logout().subscribe();
    const req = http.expectOne(`${base}/logout`);
    expect(req.request.method).toBe("POST");
    req.flush({ success: true, message: "Logged out successfully" });
  });

  describe("currentUser (read by the checkout page)", () => {
    const user = {
      id: 490001,
      firstname: "James",
      lastname: "Brown",
      email: "jbrown@ics185.edu",
    };

    it("is set to the user returned by a successful login", () => {
      expect(service.currentUser).toBeUndefined();
      service.login("jbrown@ics185.edu", "keyboard").subscribe();
      http.expectOne(`${base}/login`).flush(user);
      expect(service.currentUser).toEqual(user);
      expect(service.currentUser?.id).toBe(490001);
    });

    it("is not set after a 401", () => {
      service
        .login("jbrown@ics185.edu", "wrong")
        .subscribe({ error: () => undefined });
      http
        .expectOne(`${base}/login`)
        .flush(
          { success: false, error: "Invalid email or password" },
          { status: 401, statusText: "Unauthorized" },
        );
      expect(service.currentUser).toBeUndefined();
    });

    it("is restored from GET /api/v1/user/authenticate after a page refresh", () => {
      let received: unknown;
      service.restoreSession().subscribe((u) => (received = u));
      const req = http.expectOne(`${base}/authenticate`);
      expect(req.request.method).toBe("GET");
      req.flush({ id: 490001, email: "jbrown@ics185.edu" });
      expect(service.currentUser).toEqual({
        id: 490001,
        email: "jbrown@ics185.edu",
      });
      expect(received).toEqual(service.currentUser);
    });

    it("is cleared and the 401 reaches the caller when there is no session", () => {
      service.currentUser = user;
      let error: HttpErrorResponse | undefined;
      service.restoreSession().subscribe({ error: (e) => (error = e) });
      http
        .expectOne(`${base}/authenticate`)
        .flush(
          { success: false, error: "Not authenticated" },
          { status: 401, statusText: "Unauthorized" },
        );
      expect(error?.status).toBe(401);
      expect(service.currentUser).toBeUndefined();
    });

    it("is cleared after logout", () => {
      service.login("jbrown@ics185.edu", "keyboard").subscribe();
      http.expectOne(`${base}/login`).flush(user);
      service.logout().subscribe();
      http
        .expectOne(`${base}/logout`)
        .flush({ success: true, message: "Logged out successfully" });
      expect(service.currentUser).toBeUndefined();
    });
  });
});
