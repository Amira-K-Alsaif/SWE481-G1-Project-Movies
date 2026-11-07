import { ComponentFixture, TestBed } from "@angular/core/testing";
import { provideRouter } from "@angular/router";
import { NavbarComponent } from "./navbar.component";
import { CartBadgeService } from "../cart-badge.service";

describe("NavbarComponent", () => {
  let fixture: ComponentFixture<NavbarComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [NavbarComponent],
      providers: [provideRouter([])],
    }).compileComponents();
    fixture = TestBed.createComponent(NavbarComponent);
    fixture.detectChanges();
  });

  function linkTexts(): string[] {
    const links = fixture.nativeElement.querySelectorAll(
      ".nav-link",
    ) as NodeListOf<HTMLElement>;
    return Array.from(links).map((link) => link.textContent?.trim() ?? "");
  }

  it("shows the Home, Movies and Cart links by default", () => {
    expect(linkTexts()).toEqual(["Home", "Movies", "Cart"]);
  });

  it("hides the links when links is false", () => {
    fixture.componentRef.setInput("links", false);
    fixture.detectChanges();
    expect(linkTexts()).toEqual([]);
  });

  it("shows the number of movies in the cart", () => {
    TestBed.inject(CartBadgeService).count.set(3);
    fixture.detectChanges();
    const badge = fixture.nativeElement.querySelector(".cart-badge");
    expect(badge?.textContent?.trim()).toBe("3");
  });

  it("hides the number when the cart is empty", () => {
    expect(fixture.nativeElement.querySelector(".cart-badge")).toBeNull();
  });

  it("shows the subtitle", () => {
    fixture.componentRef.setInput("subtitle", "Employee Dashboard");
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain("Employee Dashboard");
  });

  it("emits logout when the Logout button is pressed", () => {
    let emitted = 0;
    fixture.componentInstance.logout.subscribe(() => emitted++);
    const button = fixture.nativeElement.querySelector(
      "button",
    ) as HTMLButtonElement;
    button.click();
    expect(emitted).toBe(1);
  });
});
