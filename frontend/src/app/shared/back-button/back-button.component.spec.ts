import { ComponentFixture, TestBed } from "@angular/core/testing";
import { Location } from "@angular/common";
import { Router, provideRouter } from "@angular/router";
import { BackButtonComponent } from "./back-button.component";
import { PageOriginService } from "../page-origin.service";

describe("BackButtonComponent", () => {
  let fixture: ComponentFixture<BackButtonComponent>;
  let location: jasmine.SpyObj<Location>;
  let router: Router;

  function click() {
    const button = fixture.nativeElement.querySelector("button");
    button.click();
  }

  beforeEach(() => {
    location = jasmine.createSpyObj<Location>("Location", ["back"]);
    TestBed.configureTestingModule({
      imports: [BackButtonComponent],
      providers: [provideRouter([]), { provide: Location, useValue: location }],
    });
    router = TestBed.inject(Router);
    spyOn(router, "navigateByUrl").and.resolveTo(true);
    fixture = TestBed.createComponent(BackButtonComponent);
    fixture.detectChanges();
  });

  afterEach(() => history.replaceState(null, ""));

  it("shows a Back button", () => {
    expect(fixture.nativeElement.textContent).toContain("Back");
  });

  it("goes to the previous page when the user came from another page of the site", () => {
    history.replaceState({ navigationId: 3 }, "");
    click();
    expect(location.back).toHaveBeenCalledTimes(1);
    expect(router.navigateByUrl).not.toHaveBeenCalled();
  });

  it("goes to the fallback page when the page was opened directly", () => {
    history.replaceState({ navigationId: 1 }, "");
    click();
    expect(location.back).not.toHaveBeenCalled();
    expect(router.navigateByUrl).toHaveBeenCalledOnceWith("/movies");
  });

  it("has no X button unless the page asks for it", () => {
    expect(fixture.nativeElement.querySelector(".btn-close")).toBeNull();
  });

  it("the X button returns to the page where the user started", () => {
    TestBed.inject(PageOriginService).onNavigationStart(
      "/movies/tt1",
      "/movies?sortBy=rating&page=3",
    );
    fixture.componentRef.setInput("showClose", true);
    fixture.detectChanges();
    fixture.nativeElement.querySelector(".btn-close").click();
    expect(router.navigateByUrl).toHaveBeenCalledOnceWith(
      "/movies?sortBy=rating&page=3",
    );
    expect(location.back).not.toHaveBeenCalled();
  });

  it("uses the fallback given by the page", () => {
    history.replaceState(null, "");
    fixture.componentRef.setInput("fallback", "/cart");
    fixture.detectChanges();
    click();
    expect(router.navigateByUrl).toHaveBeenCalledOnceWith("/cart");
  });
});
