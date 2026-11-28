import { Component, OnDestroy, OnInit } from "@angular/core";
import { CommonModule } from "@angular/common";
import { RouterModule, Router } from "@angular/router";
import { BROWSE_LETTERS, GenresResponse } from "../../models/models";
import { MovieService } from "../../services/movie.service";
import { FormsModule } from "@angular/forms";
import { AuthService } from "../../services/auth.service";
import { NavbarComponent } from "../../shared/navbar/navbar.component";

/** How long the user must stop typing before the autocomplete search starts (CS122B). */
export const AUTOCOMPLETE_DELAY_MS = 300;

interface Suggestion {
  id: string;
  title: string;
}

@Component({
  selector: "app-home",
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule, NavbarComponent],
  templateUrl: "./home.component.html",
  styleUrl: "./home.component.css",
})
export class HomeComponent implements OnInit, OnDestroy {
  // Full text search + autocomplete
  fulltextQuery = "";
  suggestions: Suggestion[] = [];
  selectedIndex = -1;

  /** Suggestions already fetched, by query, so the same text is never asked for twice. */
  private suggestionCache = new Map<string, Suggestion[]>();
  /** The autocomplete search waiting for the user to stop typing. */
  private autocompleteTimer?: ReturnType<typeof setTimeout>;
  /** The text the user typed, put back when the arrow keys leave the suggestions. */
  private typedQuery = "";

  browseLetters = BROWSE_LETTERS;

  // Search form model
  searchForm = {
    title: "",
    year: null as number | null,
    director: "",
    star: "",
  };

  constructor(
    private authService: AuthService,
    private movieService: MovieService,
    private router: Router,
  ) {}

  /** Loads the genres when the component is initialized. */
  ngOnInit() {
    this.movieService.loadGenres();
  }

  /** Logs the user out, then goes back to the login page. */
  onLogout() {
    this.authService.logout().subscribe({
      next: () => this.router.navigate(["/"]),
      error: () => this.router.navigate(["/"]),
    });
  }

  /** The genres loaded by the movie service. */
  get genres() {
    return this.movieService.genres;
  }

  /** Stops a pending autocomplete search when the page closes. */
  ngOnDestroy() {
    clearTimeout(this.autocompleteTimer);
  }

  /** Starts the autocomplete search 300 ms after the user stops typing, once there are at least 3 characters. */
  onFulltextInput() {
    const query = this.fulltextQuery.trim();
    this.typedQuery = this.fulltextQuery;
    this.selectedIndex = -1;
    clearTimeout(this.autocompleteTimer);
    if (query.length < 3) {
      this.suggestions = [];
      return;
    }
    this.autocompleteTimer = setTimeout(
      () => this.runAutocomplete(query),
      AUTOCOMPLETE_DELAY_MS,
    );
  }

  /** Shows the suggestions of a query, from the cache when it was already asked for, otherwise from the backend. */
  private runAutocomplete(query: string) {
    console.log(`Autocomplete search started for "${query}"`);
    const key = query.toLowerCase();
    const cached = this.suggestionCache.get(key);
    if (cached) {
      console.log("Suggestions taken from the cache");
      this.showSuggestions(query, cached);
      return;
    }
    console.log("Suggestions requested from the server");
    this.movieService.autocomplete(query).subscribe((suggestions) => {
      this.suggestionCache.set(key, suggestions);
      this.showSuggestions(query, suggestions);
    });
  }

  /** Shows a suggestion list, unless the user has typed something else since it was asked for. */
  private showSuggestions(query: string, suggestions: Suggestion[]) {
    if (this.fulltextQuery.trim() !== query) return;
    console.log(
      "Suggestion list:",
      suggestions.map((s) => s.title),
    );
    this.suggestions = suggestions;
  }

  /** Handles keyboard navigation in the suggestions list. The highlighted title is put in the search box. */
  onKeyDown(event: KeyboardEvent) {
    const count = this.suggestions.length;
    if (count === 0) return;

    if (event.key === "ArrowDown" || event.key === "ArrowUp") {
      event.preventDefault();
      // -1 is the text the user typed, before the first suggestion
      const step = event.key === "ArrowDown" ? 1 : -1;
      this.selectedIndex =
        ((this.selectedIndex + 1 + step + count + 1) % (count + 1)) - 1;
      this.fulltextQuery =
        this.selectedIndex >= 0
          ? this.suggestions[this.selectedIndex].title
          : this.typedQuery;
    } else if (event.key === "Enter" && this.selectedIndex >= 0) {
      event.preventDefault();
      this.onSuggestionClick(this.suggestions[this.selectedIndex]);
    } else if (event.key === "Escape") {
      this.suggestions = [];
      this.selectedIndex = -1;
    }
  }

  /** Handles a click on a suggestion. */
  onSuggestionClick(s: Suggestion) {
    this.router.navigate(["/movies", s.id]);
  }

  /** Runs a full text search with the text in the search box. */
  onFulltextSearch() {
    const query = this.fulltextQuery.trim();
    // Enter on a selected suggestion already opened that movie
    if (!query || (this.selectedIndex >= 0 && this.suggestions.length > 0))
      return;
    this.suggestions = [];
    this.router.navigate(["/movies"], { queryParams: { fulltext: query } });
  }

  /** True when at least one field of the search form has something in it. */
  get hasSearchText(): boolean {
    const { title, year, director, star } = this.searchForm;
    return !!title.trim() || year != null || !!director.trim() || !!star.trim();
  }

  /** Handles search form submission. */
  onSearch() {
    const { title, year, director, star } = this.searchForm;
    const queryParams: Record<string, string | number> = {};
    if (title.trim()) queryParams["title"] = title.trim();
    if (year != null) queryParams["year"] = year;
    if (director.trim()) queryParams["director"] = director.trim();
    if (star.trim()) queryParams["star"] = star.trim();
    this.router.navigate(["/movies"], { queryParams });
  }

  /** Browses movies by genre. */
  browseByGenre(genre: GenresResponse) {
    this.router.navigate(["/movies"], {
      queryParams: { genre: genre.id, genreText: genre.text },
    });
  }

  /** Clears the search form. */
  clearSearch() {
    this.searchForm = { title: "", year: null, director: "", star: "" };
  }
}
