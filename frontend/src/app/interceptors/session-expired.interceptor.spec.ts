import { TestBed } from "@angular/core/testing";
import {
  HttpClient,
  provideHttpClient,
  withInterceptors,
} from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { Router } from "@angular/router";
import { sessionExpiredInterceptor } from "./session-expired.interceptor";
import { AuthService } from "../services/auth.service";
import { environment } from "../../environments/environment";

/**
 * Unit tests of sessionExpiredInterceptor: a 401 while a page is open sends
 * the customer to "/" and the employee to "/dashboard/login"; the 401 of a
 * login or of a session check is left to its caller.
 */
describe("sessionExpiredInterceptor", () => {
  const BASE = environment.backendBaseUrl;
  let client: HttpClient;
  let http: HttpTestingController;
  let router: jasmine.SpyObj<Router>;
  let auth: AuthService;

  beforeEach(() => {
    router = jasmine.createSpyObj<Router>("Router", ["navigate"]);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([sessionExpiredInterceptor])),
        provideHttpClientTesting(),
        { provide: Router, useValue: router },
      ],
    });
    client = TestBed.inject(HttpClient);
    http = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
    auth.currentUser = { id: 490001, email: "jbrown@ics185.edu" };
  });

  afterEach(() => http.verify());

  function answer(url: string, status: number, method = "GET"): unknown {
    let received: unknown;
    client
      .request(method, url, { body: {} })
      .subscribe({ error: (e) => (received = e) });
    http
      .expectOne(url)
      .flush({ error: "Not authenticated" }, { status, statusText: "" });
    return received;
  }

  for (const url of [
    `${BASE}/api/v1/cart`,
    `${BASE}/api/v1/movie/genres`,
    `${BASE}/api/v1/recommendation?limit=10`,
  ]) {
    it(`sends the customer to the login page on a 401 from ${url}`, () => {
      const error = answer(url, 401);
      expect(router.navigate).toHaveBeenCalledOnceWith(["/"]);
      expect(auth.currentUser).toBeUndefined();
      expect(error).toBeTruthy();
    });
  }

  it("sends the employee to the dashboard login on a 401 from the dashboard API", () => {
    answer(`${BASE}/api/v1/dashboard/metadata`, 401);
    expect(router.navigate).toHaveBeenCalledOnceWith(["/dashboard/login"]);
    expect(auth.currentUser).toBeDefined();
  });

  for (const [method, path] of [
    ["POST", "/api/v1/user/login"],
    ["GET", "/api/v1/user/authenticate"],
    ["POST", "/api/v1/dashboard/login"],
    ["GET", "/api/v1/dashboard/authenticate"],
  ]) {
    it(`leaves the 401 of ${method} ${path} to its caller`, () => {
      const error = answer(`${BASE}${path}`, 401, method);
      expect(router.navigate).not.toHaveBeenCalled();
      expect(error).toBeTruthy();
    });
  }

  it("does not navigate on other errors", () => {
    answer(`${BASE}/api/v1/dashboard/metadata`, 403);
    answer(`${BASE}/api/v1/cart`, 500);
    expect(router.navigate).not.toHaveBeenCalled();
    expect(auth.currentUser).toBeDefined();
  });

  it("does not change a successful answer", () => {
    let body: unknown;
    client.get(`${BASE}/api/v1/cart`).subscribe((b) => (body = b));
    http.expectOne(`${BASE}/api/v1/cart`).flush({ movies: [] });
    expect(body).toEqual({ movies: [] });
    expect(router.navigate).not.toHaveBeenCalled();
  });
});
