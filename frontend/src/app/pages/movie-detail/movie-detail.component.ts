import { Component, OnInit, inject } from "@angular/core";
import { CommonModule } from "@angular/common";
import { RouterModule, ActivatedRoute, Router } from "@angular/router";
import { FormsModule } from "@angular/forms";
import { MovieService } from "../../services/movie.service";
import { MovieDetailResponse } from "../../models/models";
import { AuthService } from "../../services/auth.service";
import { CartService } from "../../services/cart.service";
import { NavbarComponent } from "../../shared/navbar/navbar.component";
import { CartBadgeService } from "../../shared/cart-badge.service";

@Component({
  selector: "app-movie-detail",
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule, NavbarComponent],
  templateUrl: "./movie-detail.component.html",
  styleUrl: "./movie-detail.component.css",
})
export class MovieDetailComponent implements OnInit {
  movieId = "";
  private movieService = inject(MovieService);
  private cartBadge = inject(CartBadgeService);

  movie!: MovieDetailResponse;

  /** The star page this movie was opened from, so the page can offer a way back to it. */
  fromStar: { id: string; name: string } | null =
    history.state?.fromStar ?? null;

  constructor(
    private authService: AuthService,
    private cartService: CartService,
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

  /** The search, sorting and page of the last movie list, for "Back to Movies". */
  get listParams() {
    return this.movieService.lastListParams;
  }

  /** Reads the movie id from the route and loads the movie details. */
  ngOnInit() {
    this.movieId = this.route.snapshot.params["id"];

    this.loadMovieDetails();
  }

  /** Fetches the details of the movie from the backend. */
  private loadMovieDetails(): void {
    this.movieService.getMovieDetails(this.movieId).subscribe((movie) => {
      this.movie = movie;
    });
  }

  /** The names of the movie's genres, separated by commas. */
  get genreNames(): string {
    return this.movie.genres.map((genre) => genre.text).join(", ");
  }

  /** Adds the movie to the cart. */
  addToCart() {
    this.cartService
      .addToCart(this.movie.id)
      .subscribe(() => this.cartBadge.refresh());
  }
}
