import { Injectable, inject } from "@angular/core";
import { Location } from "@angular/common";
import { NavigationStart, Router } from "@angular/router";

const STORAGE_KEY = "fabflix.pageOrigin";
const DEFAULT_ORIGIN = "/movies";

/** True for the pages that are opened from another page: a movie (`/movies/tt...`) or a star (`/stars/nm...`). */
export function isDetailUrl(url: string): boolean {
  const path = url.split(/[?#]/)[0];
  return /^\/(movies|stars)\/[^/]+$/.test(path);
}

/**
 * Remembers the page the user was on before opening the first movie or star page.
 * The X button of those pages returns there, whatever number of movie and star pages were opened in between.
 */
@Injectable({ providedIn: "root" })
export class PageOriginService {
  private router = inject(Router);
  private location = inject(Location);

  private current = this.read();

  constructor() {
    this.router.events.subscribe((event) => {
      if (event instanceof NavigationStart) {
        this.onNavigationStart(event.url, this.location.path());
      }
    });
  }

  /** The address of the page to return to, with its search, sorting and page. */
  get origin(): string {
    return this.current;
  }

  /** Called when a navigation starts: leaving a normal page for a movie or star page sets the origin. */
  onNavigationStart(targetUrl: string, currentUrl: string) {
    if (currentUrl && isDetailUrl(targetUrl) && !isDetailUrl(currentUrl)) {
      this.current = currentUrl;
      this.save();
    }
  }

  private read(): string {
    try {
      return sessionStorage.getItem(STORAGE_KEY) ?? DEFAULT_ORIGIN;
    } catch {
      return DEFAULT_ORIGIN;
    }
  }

  private save() {
    try {
      sessionStorage.setItem(STORAGE_KEY, this.current);
    } catch {
      // The origin is only kept in memory when the browser blocks the storage.
    }
  }
}
