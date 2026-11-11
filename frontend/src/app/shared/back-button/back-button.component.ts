import { Component, inject, input } from "@angular/core";
import { Location } from "@angular/common";
import { Router } from "@angular/router";
import { PageOriginService } from "../page-origin.service";

/**
 * The buttons at the top of the pages that are opened from another page (movie, star, checkout).
 * - Back goes to the page the user came from. When the page was opened directly (a typed address or a bookmark),
 *   there is no page before it in the site, so it goes to `fallback` instead.
 * - X (`showClose`) closes all the movie and star pages and returns to the page where the user started.
 */
@Component({
  selector: "app-back-button",
  standalone: true,
  templateUrl: "./back-button.component.html",
})
export class BackButtonComponent {
  private location = inject(Location);
  private router = inject(Router);
  private pageOrigin = inject(PageOriginService);

  /** Where Back goes when the user did not come from another page of the site. */
  fallback = input("/movies");

  /** Shows the X button on the right. */
  showClose = input(false);

  /** True when the site has navigated at least once before this page. */
  private get cameFromSite(): boolean {
    const navigationId = history.state?.navigationId;
    return typeof navigationId === "number" && navigationId > 1;
  }

  /** Goes back to the previous page, or to the fallback page. */
  goBack() {
    if (this.cameFromSite) {
      this.location.back();
    } else {
      this.router.navigateByUrl(this.fallback());
    }
  }

  /** Returns to the page where the user started, with its search, sorting and page. */
  close() {
    this.router.navigateByUrl(this.pageOrigin.origin);
  }
}
