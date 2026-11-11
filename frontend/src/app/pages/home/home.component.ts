import { Component, OnInit } from "@angular/core";
import { CommonModule } from "@angular/common";
import { RouterModule, Router } from "@angular/router";
import { BROWSE_LETTERS, GenresResponse } from "../../models/models";
import { MovieService } from "../../services/movie.service";
import { FormsModule } from "@angular/forms";
import { AuthService } from "../../services/auth.service";
import { NavbarComponent } from "../../shared/navbar/navbar.component";

@Component({
  selector: "app-home",
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule, NavbarComponent],
  templateUrl: "./home.component.html",
  styleUrl: "./home.component.css",
})
export class HomeComponent implements OnInit {
  // Full text search + autocomplete
  fulltextQuery = "";
  suggestions: { id: string; title: string }[] = [];
  selectedIndex = -1;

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

  /** Fetches autocomplete suggestions for the text typed in the search box. */
  onFulltextInput() {
    const query = this.fulltextQuery.trim();
    this.selectedIndex = -1;
    if (query.length < 3) {
      this.suggestions = [];
      return;
    }
    this.movieService
      .autocomplete(query)
      .subscribe((suggestions) => (this.suggestions = suggestions));
  }

  /** Handles keyboard navigation in the suggestions list. */
  onKeyDown(event: KeyboardEvent) {
    const count = this.suggestions.length;
    if (count === 0) return;

    if (event.key === "ArrowDown") {
      event.preventDefault();
      this.selectedIndex = (this.selectedIndex + 1) % count;
    } else if (event.key === "ArrowUp") {
      event.preventDefault();
      this.selectedIndex =
        this.selectedIndex <= 0 ? count - 1 : this.selectedIndex - 1;
    } else if (event.key === "Enter" && this.selectedIndex >= 0) {
      event.preventDefault();
      this.onSuggestionClick(this.suggestions[this.selectedIndex]);
    } else if (event.key === "Escape") {
      this.suggestions = [];
      this.selectedIndex = -1;
    }
  }

  /** Handles a click on a suggestion. */
  onSuggestionClick(s: { id: string; title: string }) {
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
