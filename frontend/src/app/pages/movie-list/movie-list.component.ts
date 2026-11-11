import { Component, Injector, OnInit, inject } from "@angular/core";
import { CommonModule, Location } from "@angular/common";
import { RouterModule, ActivatedRoute, Params } from "@angular/router";
import { FormsModule } from "@angular/forms";
import { Observable, skip } from "rxjs";
import { Router } from "@angular/router";
import { MovieService } from "../../services/movie.service";
import { MovieDetailResponse } from "../../models/models";

/** The number of movies on a page of the list until the user chooses another number in "Show". */
const LIST_PAGE_SIZE = 25;
import { AuthService } from "../../services/auth.service";
import { CartService } from "../../services/cart.service";
import { NavbarComponent } from "../../shared/navbar/navbar.component";
import { posterHueClass } from "../../shared/poster-hue";
import { CartBadgeService } from "../../shared/cart-badge.service";

@Component({
  selector: "app-movie-list",
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule, NavbarComponent],
  templateUrl: "./movie-list.component.html",
  styleUrl: "./movie-list.component.css",
})
export class MovieListComponent implements OnInit {
  movies: MovieDetailResponse[] = [];

  /** Picks the colour of a movie card from its title. */
  posterHueClass = posterHueClass;

  /** The number of the page being shown, starting at 1. */
  currentPage = 1;

  /** The number of pages of the current search. */
  totalPages = 1;

  /** The number of movies shown on a page. */
  moviesPerPage = LIST_PAGE_SIZE;

  /** The filters and the sorting of the current search. */
  filters = {
    genre: null as number | null,
    genreText: null as string | null,
    letter: null as string | null,
    title: "",
    year: null as number | null,
    director: "",
    star: "",
    sortBy: "title",
    sortOrder: "asc",
    fulltext: "",
  };

  private movieService = inject(MovieService);
  private injector = inject(Injector);
  private cartBadge = inject(CartBadgeService);
  private location = inject(Location);

  constructor(
    private authService: AuthService,
    private route: ActivatedRoute,
    private router: Router,
  ) {}

  /** Logs the user out. */
  onLogout() {
    this.authService.logout().subscribe({
      next: () => this.router.navigate(["/"]),
      error: () => this.router.navigate(["/"]),
    });
  }

  /**
   * Loads the movies when the component is initialized, using the filters of the URL (for example ?genre=18). When
   * the URL changes later (a genre link of a movie card, for example) the first page of the new filter is loaded.
   */
  ngOnInit() {
    this.applyQueryParams(this.route.snapshot.queryParams);
    this.loadMovies();
    this.route.queryParams.pipe(skip(1)).subscribe((params) => {
      this.applyQueryParams(params);
      this.loadMovies();
    });
  }

  /** Adds a movie to the shopping cart. */
  addToCart(movieId: string) {
    // Looked up on click, so the list only creates the cart service when it is used
    this.injector
      .get(CartService)
      .addToCart(movieId)
      .subscribe(() => this.cartBadge.refresh());
  }

  /** Handles a change of the sort field or order: shows the first page with the new sorting. */
  onSortChange() {
    this.currentPage = 1;
    this.loadMovies();
  }

  /** Handles a change of the page size: shows the first page with the new size. */
  onPageSizeChange() {
    this.moviesPerPage = Number(this.moviesPerPage);
    this.currentPage = 1;
    this.loadMovies();
  }

  /**
   * Loads the movies matching the active filter, one search only: genre first, then letter, then full text, and the
   * title, year, director and star search when none of them is active.
   */
  loadMovies() {
    this.rememberListState();

    let search: Observable<{
      movies: MovieDetailResponse[];
      totalCount: number;
    }>;

    if (this.filters.genre !== null) {
      search = this.movieService.getMoviesByGenre(
        this.filters.genre,
        this.currentPage,
        this.moviesPerPage,
        this.filters.sortBy,
        this.filters.sortOrder,
      );
    } else if (this.filters.letter) {
      search = this.movieService.getMoviesByLetter(
        this.filters.letter,
        this.currentPage,
        this.moviesPerPage,
        this.filters.sortBy,
        this.filters.sortOrder,
      );
    } else if (this.filters.fulltext) {
      search = this.movieService.fullTextSearch(
        this.filters.fulltext,
        this.currentPage,
        this.moviesPerPage,
      );
    } else {
      search = this.movieService.getMovies({
        page: this.currentPage,
        pageSize: this.moviesPerPage,
        title: this.filters.title,
        year: this.filters.year ?? undefined,
        director: this.filters.director,
        star: this.filters.star,
        sortBy: this.filters.sortBy,
        sortOrder: this.filters.sortOrder,
      });
    }

    search.subscribe({
      next: (result) => {
        this.movies = result.movies;
        this.totalPages = Math.max(
          1,
          Math.ceil(result.totalCount / this.moviesPerPage),
        );
      },
    });
  }

  /** Goes to the previous page, unless this is the first page. */
  previousPage() {
    if (this.currentPage > 1) {
      this.currentPage--;
      this.loadMovies();
    }
  }

  /** Goes to the next page, unless this is the last page. */
  nextPage() {
    if (this.currentPage < this.totalPages) {
      this.currentPage++;
      this.loadMovies();
    }
  }

  /** Copies the filters of the URL (genre, letter, full text, title, year, director and star) into `filters`. */
  private applyQueryParams(params: Params) {
    const genre = Number(params["genre"]);
    const year = Number(params["year"]);

    this.filters.genre = params["genre"] && !Number.isNaN(genre) ? genre : null;
    this.filters.genreText = params["genreText"] ?? null;
    this.filters.letter = params["letter"] ?? null;
    this.filters.fulltext = params["fulltext"] ?? "";
    this.filters.title = params["title"] ?? "";
    this.filters.year = params["year"] && !Number.isNaN(year) ? year : null;
    this.filters.director = params["director"] ?? "";
    this.filters.star = params["star"] ?? "";

    const page = Number(params["page"]);
    const pageSize = Number(params["pageSize"]);
    this.filters.sortBy = params["sortBy"] === "rating" ? "rating" : "title";
    this.filters.sortOrder = params["sortOrder"] === "desc" ? "desc" : "asc";
    this.currentPage = Number.isInteger(page) && page > 0 ? page : 1;
    this.moviesPerPage =
      Number.isInteger(pageSize) && pageSize > 0 && pageSize <= 100
        ? pageSize
        : LIST_PAGE_SIZE;
  }

  /**
   * Keeps the current search, sorting and page in the URL and in the movie service, so the browser's back button and
   * the "Back to Movies" link of the movie and star pages return to the same list.
   */
  private rememberListState() {
    const f = this.filters;
    const params: Params = {
      sortBy: f.sortBy,
      sortOrder: f.sortOrder,
      page: this.currentPage,
      pageSize: this.moviesPerPage,
    };
    if (f.genre !== null) params["genre"] = f.genre;
    if (f.genreText) params["genreText"] = f.genreText;
    if (f.letter) params["letter"] = f.letter;
    if (f.fulltext) params["fulltext"] = f.fulltext;
    if (f.title) params["title"] = f.title;
    if (f.year !== null) params["year"] = f.year;
    if (f.director) params["director"] = f.director;
    if (f.star) params["star"] = f.star;

    this.movieService.lastListParams = params;
    const url = this.router.createUrlTree(["/movies"], { queryParams: params });
    this.location.replaceState(this.router.serializeUrl(url));
  }
}
