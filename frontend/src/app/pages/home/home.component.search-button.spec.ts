import { ComponentFixture, TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { provideRouter } from "@angular/router";
import { HomeComponent } from "./home.component";

/**
 * Unit tests of the button of the advanced search of the home page:
 * it reads "Browse" while all the fields are empty and "Search" as soon as one of them has a value.
 */
describe("HomeComponent search button", () => {
  let fixture: ComponentFixture<HomeComponent>;
  let component: HomeComponent;
  let http: HttpTestingController;

  /** The text of the submit button of the advanced search form. */
  const buttonText = () =>
    (
      fixture.nativeElement.querySelector(
        "form button[type=submit]",
      ) as HTMLButtonElement
    ).textContent?.trim();

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [HomeComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(HomeComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => http.match(() => true));

  it("reads Browse while all the fields are empty", () => {
    expect(buttonText()).toBe("Browse");
  });

  it("reads Search when the title, the year, the director or the star has a value", () => {
    for (const change of [
      { title: "Match" },
      { year: 2005 },
      { director: "Woody" },
      { star: "Scarlett" },
    ]) {
      component.clearSearch();
      Object.assign(component.searchForm, change);
      fixture.detectChanges();
      expect(buttonText()).withContext(JSON.stringify(change)).toBe("Search");
    }
  });

  it("reads Browse when the fields only have spaces", () => {
    component.searchForm.title = "   ";
    fixture.detectChanges();
    expect(buttonText()).toBe("Browse");
  });

  it("reads Browse again after Clear", () => {
    component.searchForm.title = "Match";
    fixture.detectChanges();
    component.clearSearch();
    fixture.detectChanges();
    expect(buttonText()).toBe("Browse");
  });
});
