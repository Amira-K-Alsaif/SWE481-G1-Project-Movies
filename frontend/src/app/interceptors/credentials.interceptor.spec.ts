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
import { credentialsInterceptor } from "./credentials.interceptor";

/**
 * Unit tests of credentialsInterceptor: every request, whatever its method,
 * is sent with withCredentials so the session cookies reach the backend.
 */
describe("credentialsInterceptor", () => {
  let client: HttpClient;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([credentialsInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    client = TestBed.inject(HttpClient);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  const requests: [string, (c: HttpClient) => unknown][] = [
    ["GET", (c) => c.get("/api/v1/user/authenticate").subscribe()],
    ["POST", (c) => c.post("/api/v1/user/login", {}).subscribe()],
    ["DELETE", (c) => c.delete("/api/v1/cart").subscribe()],
    ["PUT", (c) => c.put("/api/v1/example", {}).subscribe()],
    [
      "POST with FormData",
      (c) => c.post("/api/v1/dashboard/import", new FormData()).subscribe(),
    ],
  ];

  for (const [name, send] of requests) {
    it(`adds withCredentials to a ${name} request`, () => {
      send(client);
      const req = http.expectOne(() => true);
      expect(req.request.withCredentials).toBeTrue();
      req.flush({});
    });
  }

  it("keeps the URL, method and body of the request", () => {
    client.post("/api/v1/user/login", { email: "a@b.c" }).subscribe();
    const req = http.expectOne("/api/v1/user/login");
    expect(req.request.method).toBe("POST");
    expect(req.request.body).toEqual({ email: "a@b.c" });
    req.flush({});
  });
});
