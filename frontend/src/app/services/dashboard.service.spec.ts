import { TestBed } from "@angular/core/testing";
import { HttpErrorResponse, provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { DashboardService } from "./dashboard.service";
import { environment } from "../../environments/environment";

/**
 * Unit tests of DashboardService: URL, method and body of every call of the
 * Dashboard API, and errors reaching the caller.
 */
describe("DashboardService", () => {
  let service: DashboardService;
  let http: HttpTestingController;
  const base = `${environment.backendBaseUrl}/api/v1/dashboard`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(DashboardService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function expectCall(url: string, method: string) {
    const req = http.expectOne(`${base}${url}`);
    expect(req.request.method).toBe(method);
    return req;
  }

  it("login sends POST /api/v1/dashboard/login with { email, password }", () => {
    service.login("classta@email.edu", "classta").subscribe();
    const req = expectCall("/login", "POST");
    expect(req.request.body).toEqual({
      email: "classta@email.edu",
      password: "classta",
    });
    req.flush({ email: "classta@email.edu", fullname: "TA CS122B" });
  });

  it("login passes a 401 on to the caller with the backend's error", () => {
    let error: HttpErrorResponse | undefined;
    service
      .login("classta@email.edu", "wrong")
      .subscribe({ error: (e) => (error = e) });
    http
      .expectOne(`${base}/login`)
      .flush(
        { error: "Invalid credentials" },
        { status: 401, statusText: "Unauthorized" },
      );
    expect(error?.status).toBe(401);
    expect(error?.error.error).toBe("Invalid credentials");
  });

  it("logout sends POST /api/v1/dashboard/logout", () => {
    service.logout().subscribe();
    expectCall("/logout", "POST").flush({ success: true });
  });

  it("authenticate sends GET /api/v1/dashboard/authenticate and gives the employee", () => {
    let result: unknown;
    service.authenticate().subscribe((employee) => (result = employee));
    expectCall("/authenticate", "GET").flush({
      email: "classta@email.edu",
      fullname: "TA CS122B",
    });
    expect(result).toEqual({
      email: "classta@email.edu",
      fullname: "TA CS122B",
    });
  });

  it("authenticate passes a 401 on to the caller", () => {
    let status = 0;
    service
      .authenticate()
      .subscribe({ error: (e: HttpErrorResponse) => (status = e.status) });
    expectCall("/authenticate", "GET").flush(
      { error: "Not authenticated" },
      { status: 401, statusText: "Unauthorized" },
    );
    expect(status).toBe(401);
  });

  it("insertStar sends POST /api/v1/dashboard/star with { name, birthYear }", () => {
    service.insertStar("John Doe", 1990).subscribe();
    const req = expectCall("/star", "POST");
    expect(req.request.body).toEqual({ name: "John Doe", birthYear: 1990 });
    req.flush({
      success: true,
      id: "nm9900001",
      message: "Star 'John Doe' added successfully",
    });
  });

  it("insertStar sends no birth year when none is given", () => {
    service.insertStar("John Doe").subscribe();
    const req = expectCall("/star", "POST");
    expect(req.request.body.name).toBe("John Doe");
    expect(req.request.body.birthYear ?? null).toBeNull();
    req.flush({});
  });

  it("getMetadata sends GET /api/v1/dashboard/metadata and gives the tables", () => {
    const tables = [
      { table: "movies", columns: [{ name: "id", type: "character varying" }] },
    ];
    let received: unknown;
    service.getMetadata().subscribe((t) => (received = t));
    expectCall("/metadata", "GET").flush(tables);
    expect(received).toEqual(tables);
  });

  it("addMovie sends POST /api/v1/dashboard/movie with the movie", () => {
    const movie = {
      title: "Inception",
      year: 2010,
      director: "Christopher Nolan",
      starName: "Leonardo DiCaprio",
      genreName: "Sci-Fi",
    };
    service.addMovie(movie).subscribe();
    const req = expectCall("/movie", "POST");
    expect(req.request.body).toEqual(movie);
    req.flush({
      success: true,
      id: "tt9900001",
      message: "Movie 'Inception' added successfully",
    });
  });

  it("addMovie passes a 409 on to the caller", () => {
    let error: HttpErrorResponse | undefined;
    service
      .addMovie({
        title: "A",
        year: 2000,
        director: "B",
        starName: "C",
        genreName: "D",
      })
      .subscribe({ error: (e) => (error = e) });
    http
      .expectOne(`${base}/movie`)
      .flush(
        { error: "Movie already exists" },
        { status: 409, statusText: "Conflict" },
      );
    expect(error?.status).toBe(409);
    expect(error?.error.error).toBe("Movie already exists");
  });

  it("importXml sends POST /api/v1/dashboard/import as multipart with mains, actors and casts", () => {
    const mains = new File(["<movies/>"], "mains243.xml", { type: "text/xml" });
    const actors = new File(["<actors/>"], "actors63.xml", {
      type: "text/xml",
    });
    const casts = new File(["<casts/>"], "casts124.xml", { type: "text/xml" });
    service.importXml(mains, actors, casts).subscribe();
    const req = expectCall("/import", "POST");
    const body = req.request.body as FormData;
    expect(body instanceof FormData).toBeTrue();
    expect((body.get("mains") as File).name).toBe("mains243.xml");
    expect((body.get("actors") as File).name).toBe("actors63.xml");
    expect((body.get("casts") as File).name).toBe("casts124.xml");
    req.flush({});
  });
});
