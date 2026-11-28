import { Component } from "@angular/core";
import {
  ComponentFixture,
  TestBed,
  fakeAsync,
  tick,
} from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { provideRouter, Router } from "@angular/router";
import { AUTOCOMPLETE_DELAY_MS, HomeComponent } from "./home.component";
import { environment } from "../../../environments/environment";

@Component({ template: "" })
class BlankComponent {}

/**
 * Unit tests of the autocomplete of the home page (CS122B): the search waits
 * 300 ms after the last key, needs 3 characters, keeps every answer in a cache,
 * logs to the console, and the arrow keys put the highlighted title in the box.
 */
describe("HomeComponent autocomplete", () => {
  let fixture: ComponentFixture<HomeComponent>;
  let component: HomeComponent;
  let http: HttpTestingController;
  let router: Router;
  const url = `${environment.backendBaseUrl}/api/v1/movie/autocomplete`;
  const casablanca = [
    { id: "tt0381077", title: "Casablanca Driver" },
    { id: "tt0034583", title: "Casablanca" },
  ];

  /** Types a text in the search box, as the (input) event does. */
  function typeQuery(text: string) {
    component.fulltextQuery = text;
    component.onFulltextInput();
  }

  function autocompleteRequests() {
    return http.match((r) => r.url.startsWith(url));
  }

  function press(key: string) {
    component.onKeyDown(new KeyboardEvent("keydown", { key }));
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [HomeComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: "", component: BlankComponent },
          { path: "movies/:id", component: BlankComponent },
        ]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    fixture = TestBed.createComponent(HomeComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
    spyOn(console, "log");
  });

  afterEach(() => http.match(() => true));

  it("waits 300 ms after the last key before asking the backend", fakeAsync(() => {
    typeQuery("casa");
    tick(AUTOCOMPLETE_DELAY_MS - 1);
    typeQuery("casabl");
    tick(AUTOCOMPLETE_DELAY_MS - 1);
    expect(autocompleteRequests().length)
      .withContext("no request while the user is still typing")
      .toBe(0);

    tick(1);
    const requests = autocompleteRequests();
    expect(requests.length)
      .withContext("one request, for the last text")
      .toBe(1);
    expect(requests[0].request.url).toBe(`${url}?q=casabl`);
  }));

  it("does not search with fewer than 3 characters", fakeAsync(() => {
    typeQuery("ca");
    tick(AUTOCOMPLETE_DELAY_MS);
    expect(autocompleteRequests().length).toBe(0);
    expect(component.suggestions).toEqual([]);
  }));

  it("shows the suggestions and logs where they came from", fakeAsync(() => {
    typeQuery("casabl");
    tick(AUTOCOMPLETE_DELAY_MS);
    autocompleteRequests()[0].flush(casablanca);

    expect(component.suggestions).toEqual(casablanca);
    expect(console.log).toHaveBeenCalledWith(
      'Autocomplete search started for "casabl"',
    );
    expect(console.log).toHaveBeenCalledWith(
      "Suggestions requested from the server",
    );
    expect(console.log).toHaveBeenCalledWith("Suggestion list:", [
      "Casablanca Driver",
      "Casablanca",
    ]);
  }));

  it("takes a query asked for before from the cache, without a request", fakeAsync(() => {
    typeQuery("casabl");
    tick(AUTOCOMPLETE_DELAY_MS);
    autocompleteRequests()[0].flush(casablanca);

    typeQuery("casabla");
    tick(AUTOCOMPLETE_DELAY_MS);
    autocompleteRequests()[0].flush([casablanca[0]]);

    typeQuery("casabl");
    tick(AUTOCOMPLETE_DELAY_MS);
    expect(autocompleteRequests().length).withContext("no new request").toBe(0);
    expect(component.suggestions).toEqual(casablanca);
    expect(console.log).toHaveBeenCalledWith(
      "Suggestions taken from the cache",
    );
  }));

  it("puts the highlighted title in the box, and the typed text back above the list", fakeAsync(() => {
    typeQuery("casabl");
    tick(AUTOCOMPLETE_DELAY_MS);
    autocompleteRequests()[0].flush(casablanca);

    press("ArrowDown");
    expect(component.fulltextQuery).toBe("Casablanca Driver");
    press("ArrowDown");
    expect(component.fulltextQuery).toBe("Casablanca");
    press("ArrowUp");
    press("ArrowUp");
    expect(component.selectedIndex).toBe(-1);
    expect(component.fulltextQuery).toBe("casabl");
  }));

  it("opens the highlighted movie when Enter is pressed", fakeAsync(() => {
    typeQuery("casabl");
    tick(AUTOCOMPLETE_DELAY_MS);
    autocompleteRequests()[0].flush(casablanca);

    press("ArrowDown");
    press("Enter");
    tick();
    expect(router.url).toBe("/movies/tt0381077");
  }));
});
