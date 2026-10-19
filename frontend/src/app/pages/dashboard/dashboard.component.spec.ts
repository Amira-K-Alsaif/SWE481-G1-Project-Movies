import { Component } from "@angular/core";
import { ComponentFixture, TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
  TestRequest,
} from "@angular/common/http/testing";
import { provideRouter, Router } from "@angular/router";
import { DashboardComponent } from "./dashboard.component";
import { environment } from "../../../environments/environment";
import { ImportResult, TableMetadata } from "../../models/models";
import {
  chooseFile,
  collectUnhandledErrors,
  clickButton,
  FRIENDLY_ERROR,
  SERVER_FAILURES,
  text,
  type,
} from "../../../testing/dom-helpers";

@Component({ template: "" })
class BlankComponent {}

/**
 * Unit tests for the employee dashboard page. The backend is replaced by
 * HttpTestingController. Each tab must send its request with the session
 * cookie, show the backend's message or error, show a friendly message when
 * the server fails, and check the form before sending it.
 */
describe("DashboardComponent", () => {
  let fixture: ComponentFixture<DashboardComponent>;
  let http: HttpTestingController;
  let router: Router;
  let unhandled: ReturnType<typeof collectUnhandledErrors>;
  const base = `${environment.backendBaseUrl}/api/v1/dashboard`;

  const metadata: TableMetadata[] = [
    {
      table: "movies",
      columns: [
        { name: "id", type: "character varying" },
        { name: "year", type: "integer" },
      ],
    },
    { table: "stars", columns: [{ name: "birthyear", type: "integer" }] },
  ];

  beforeEach(async () => {
    unhandled = collectUnhandledErrors();
    TestBed.configureTestingModule({
      imports: [DashboardComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: "dashboard", component: BlankComponent },
          { path: "dashboard/login", component: BlankComponent },
        ]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    await router.navigateByUrl("/dashboard");
    fixture = TestBed.createComponent(DashboardComponent);
    fixture.detectChanges();
    await fixture.whenStable();
  });

  /** Answers the metadata request sent when the page opens. */
  function answerMetadata(body: object, status = 200) {
    const calls = http.match(`${base}/metadata`);
    expect(calls.length)
      .withContext(
        "the page must load GET /api/v1/dashboard/metadata when it opens",
      )
      .toBe(1);
    calls.forEach((c) => c.flush(body, { status, statusText: String(status) }));
    fixture.detectChanges();
  }

  function expectPost(url: string): TestRequest {
    const req = http.expectOne(`${base}${url}`);
    expect(req.request.method).toBe("POST");
    expect(req.request.withCredentials)
      .withContext(`POST ${url} must send the session cookie`)
      .toBeTrue();
    return req;
  }

  /** Opens a new dashboard page, so each case starts from an empty screen. */
  async function openFreshPage() {
    http.match(() => true);
    fixture = TestBed.createComponent(DashboardComponent);
    fixture.detectChanges();
    await fixture.whenStable();
  }

  function answer(req: TestRequest, body: object, status = 200) {
    req.flush(body, { status, statusText: String(status) });
    fixture.detectChanges();
  }

  describe("Database Metadata tab (GET /api/v1/dashboard/metadata)", () => {
    it("loads the metadata with the session cookie when the page opens", () => {
      const calls = http.match(`${base}/metadata`);
      expect(calls.length).toBe(1);
      expect(calls[0]?.request.withCredentials)
        .withContext("withCredentials: true")
        .toBeTrue();
      calls.forEach((c) => c.flush(metadata));
    });

    it("shows every table with its columns and types", () => {
      answerMetadata(metadata);
      clickButton(fixture, "Database Metadata");
      const page = text(fixture);
      expect(page).not.toContain("Loading metadata...");
      for (const expected of [
        "movies",
        "stars",
        "id",
        "character varying",
        "year",
        "integer",
        "birthyear",
      ]) {
        expect(page).toContain(expected);
      }
      expect(fixture.nativeElement.querySelectorAll("tbody tr").length).toBe(3);
    });

    it("shows a friendly message when the metadata cannot be loaded (server failure)", async () => {
      for (const [failure, fail] of SERVER_FAILURES) {
        await openFreshPage();
        http.match(`${base}/metadata`).forEach(fail);
        fixture.detectChanges();
        clickButton(fixture, "Database Metadata");
        expect(text(fixture)).withContext(failure).toContain(FRIENDLY_ERROR);
      }
    });
  });

  describe("Insert Star tab (POST /api/v1/dashboard/star)", () => {
    beforeEach(() => answerMetadata(metadata));

    it("sends the name and birth year and shows the backend's message", () => {
      type(fixture, "#starName", "John Doe");
      type(fixture, "#birthYear", "1990");
      clickButton(fixture, "Insert Star");
      const req = expectPost("/star");
      expect(req.request.body).toEqual({ name: "John Doe", birthYear: 1990 });
      answer(req, {
        success: true,
        id: "nm9900001",
        message: "Star 'John Doe' added successfully",
      });
      expect(text(fixture)).toContain("Star 'John Doe' added successfully");
    });

    it("sends no birth year when the field is left empty", () => {
      type(fixture, "#starName", "Jane Doe");
      clickButton(fixture, "Insert Star");
      const req = expectPost("/star");
      expect(req.request.body.name).toBe("Jane Doe");
      expect(req.request.body.birthYear ?? null).toBeNull();
      answer(req, {
        success: true,
        id: "nm9900002",
        message: "Star 'Jane Doe' added successfully",
      });
    });

    it("does not send an empty name and shows 'Star name is required'", () => {
      clickButton(fixture, "Insert Star");
      expect(http.match(`${base}/star`).length)
        .withContext("an empty name must not be sent")
        .toBe(0);
      expect(text(fixture)).toContain("Star name is required");
    });

    it("does not send a negative birth year and shows 'Invalid birth year'", () => {
      type(fixture, "#starName", "John Doe");
      type(fixture, "#birthYear", "-5");
      clickButton(fixture, "Insert Star");
      expect(http.match(`${base}/star`).length)
        .withContext("an invalid birth year must not be sent")
        .toBe(0);
      expect(text(fixture)).toContain("Invalid birth year");
    });

    it("shows the backend's error on 400", () => {
      type(fixture, "#starName", "John Doe");
      clickButton(fixture, "Insert Star");
      answer(expectPost("/star"), { error: "Star name is required" }, 400);
      expect(text(fixture)).toContain("Star name is required");
    });

    it("shows a friendly message when the server fails", async () => {
      for (const [failure, fail] of SERVER_FAILURES) {
        await openFreshPage();
        answerMetadata(metadata);
        type(fixture, "#starName", "John Doe");
        clickButton(fixture, "Insert Star");
        fail(expectPost("/star"));
        fixture.detectChanges();
        expect(text(fixture)).withContext(failure).toContain(FRIENDLY_ERROR);
      }
    });
  });

  describe("Add Movie tab (POST /api/v1/dashboard/movie)", () => {
    beforeEach(() => {
      answerMetadata(metadata);
      clickButton(fixture, "Add Movie");
    });

    function fill(year = "2010") {
      type(fixture, "#movieTitle", "Inception");
      type(fixture, "#movieYear", year);
      type(fixture, "#movieDirector", "Christopher Nolan");
      type(fixture, "#movieStar", "Leonardo DiCaprio");
      type(fixture, "#movieGenre", "Sci-Fi");
    }

    function submitMovie() {
      clickButton(fixture, "Add Movie");
    }

    it("sends the movie and shows the backend's message", () => {
      fill();
      submitMovie();
      const req = expectPost("/movie");
      expect(req.request.body).toEqual({
        title: "Inception",
        year: 2010,
        director: "Christopher Nolan",
        starName: "Leonardo DiCaprio",
        genreName: "Sci-Fi",
      });
      answer(req, {
        success: true,
        id: "tt9900001",
        message: "Movie 'Inception' added successfully",
      });
      expect(text(fixture)).toContain("Movie 'Inception' added successfully");
    });

    it("shows 'Movie already exists' when the backend answers 409", () => {
      fill();
      submitMovie();
      answer(expectPost("/movie"), { error: "Movie already exists" }, 409);
      expect(text(fixture)).toContain("Movie already exists");
    });

    it("shows a friendly message when the server fails", async () => {
      for (const [failure, fail] of SERVER_FAILURES) {
        await openFreshPage();
        answerMetadata(metadata);
        clickButton(fixture, "Add Movie");
        fill();
        submitMovie();
        fail(expectPost("/movie"));
        fixture.detectChanges();
        expect(text(fixture)).withContext(failure).toContain(FRIENDLY_ERROR);
      }
    });

    it("does not send a form with an empty field and shows 'All fields are required'", () => {
      fill();
      type(fixture, "#movieDirector", "");
      submitMovie();
      expect(http.match(`${base}/movie`).length)
        .withContext("an incomplete movie must not be sent")
        .toBe(0);
      expect(text(fixture)).toContain("All fields are required");
    });

    it("does not send a negative year and shows 'Invalid year'", () => {
      fill("-5");
      submitMovie();
      expect(http.match(`${base}/movie`).length)
        .withContext("an invalid year must not be sent")
        .toBe(0);
      expect(text(fixture)).toContain("Invalid year");
    });
  });

  describe("Import Movies Data tab (POST /api/v1/dashboard/import)", () => {
    const summary: ImportResult = {
      success: true,
      moviesInserted: 3,
      moviesSkipped: 2,
      genresInserted: 1,
      starsInserted: 2,
      starsSkipped: 1,
      errorCount: 1,
      errors: ["Film P3X0004 has no title"],
    };

    beforeEach(() => {
      answerMetadata(metadata);
      clickButton(fixture, "Import Movies Data");
    });

    function chooseAll() {
      chooseFile(
        fixture,
        "#mainsFile",
        new File(["<movies/>"], "mains243.xml", { type: "text/xml" }),
      );
      chooseFile(
        fixture,
        "#actorsFile",
        new File(["<actors/>"], "actors63.xml", { type: "text/xml" }),
      );
      chooseFile(
        fixture,
        "#castsFile",
        new File(["<casts/>"], "casts124.xml", { type: "text/xml" }),
      );
    }

    it("keeps the three chosen files", () => {
      chooseAll();
      const component = fixture.componentInstance;
      expect(component.mainsFile?.name).toBe("mains243.xml");
      expect(component.actorsFile?.name).toBe("actors63.xml");
      expect(component.castsFile?.name).toBe("casts124.xml");
    });

    it("uploads the three files and shows that the import is running", () => {
      chooseAll();
      clickButton(fixture, "Run Import");
      const req = expectPost("/import");
      const body = req.request.body as FormData;
      expect((body.get("mains") as File | null)?.name).toBe("mains243.xml");
      expect((body.get("actors") as File | null)?.name).toBe("actors63.xml");
      expect((body.get("casts") as File | null)?.name).toBe("casts124.xml");
      expect(text(fixture)).toContain("Importing... this may take a while");
      answer(req, summary);
      expect(text(fixture)).not.toContain("Importing... this may take a while");
    });

    it("shows the summary returned by the backend", () => {
      chooseAll();
      clickButton(fixture, "Run Import");
      answer(expectPost("/import"), summary);
      const page = text(fixture);
      expect(page).toContain("Import complete!");
      const rows = Array.from(
        fixture.nativeElement.querySelectorAll("tr") as NodeListOf<HTMLElement>,
      ).map((r) => r.textContent?.replace(/\s+/g, " ").trim());
      expect(rows).toContain("Movies inserted 3");
      expect(rows).toContain("Movies skipped 2");
      expect(rows).toContain("Stars inserted 2");
      expect(rows).toContain("Errors 1");
      expect(page).toContain("Film P3X0004 has no title");
    });

    it("shows the backend's error 'Invalid XML file' on 400", () => {
      chooseAll();
      clickButton(fixture, "Run Import");
      answer(expectPost("/import"), { error: "Invalid XML file" }, 400);
      expect(text(fixture)).toContain("Invalid XML file");
      expect(text(fixture)).not.toContain("Importing... this may take a while");
    });

    it("shows a friendly message when the server fails", async () => {
      for (const [failure, fail] of SERVER_FAILURES) {
        await openFreshPage();
        answerMetadata(metadata);
        clickButton(fixture, "Import Movies Data");
        chooseAll();
        clickButton(fixture, "Run Import");
        fail(expectPost("/import"));
        fixture.detectChanges();
        expect(text(fixture)).withContext(failure).toContain(FRIENDLY_ERROR);
      }
    });

    it("does not upload when a file is missing and shows 'Please upload all three files'", () => {
      chooseFile(
        fixture,
        "#mainsFile",
        new File(["<movies/>"], "mains243.xml", { type: "text/xml" }),
      );
      clickButton(fixture, "Run Import");
      expect(http.match(`${base}/import`).length)
        .withContext("an incomplete import must not be sent")
        .toBe(0);
      expect(text(fixture)).toContain(
        "Please upload all three files: mains, actors, casts",
      );
    });
  });

  describe("Logout (POST /api/v1/dashboard/logout)", () => {
    beforeEach(() => answerMetadata(metadata));

    it("logs the employee out and goes to /dashboard/login", async () => {
      clickButton(fixture, "Logout");
      answer(expectPost("/logout"), { success: true });
      await fixture.whenStable();
      expect(router.url).toBe("/dashboard/login");
    });
  });

  afterEach(async () => {
    http.match(() => true);
    // rxjs reports unhandled errors in a setTimeout
    await new Promise((resolve) => setTimeout(resolve));
    unhandled.stop();
    expect(unhandled.errors.length)
      .withContext("the page must handle every backend error itself")
      .toBe(0);
  });
});
