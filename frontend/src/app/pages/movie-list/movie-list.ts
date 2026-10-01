import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, ParamMap, Params, Router, RouterLink } from '@angular/router';
import { MovieListQuery, MovieSummary } from '../../models/movie.model';
import { MovieService } from '../../services/movie.service';
import { CartService } from '../../services/cart.service';

/** Movie list page: browse results with sort, limit and Prev/Next; the URL holds the state */
@Component({
  imports: [RouterLink],
  selector: 'app-movie-list',
  templateUrl: './movie-list.html',
})
export class MovieList implements OnInit {
  private readonly movieService = inject(MovieService);

  private readonly route = inject(ActivatedRoute);

  private readonly router = inject(Router);

  private readonly cartService = inject(CartService);

  protected readonly limits = [10, 25, 50, 100];

  protected readonly query = signal<MovieListQuery>({});

  protected readonly movies = signal<MovieSummary[]>([]);

  protected readonly totalPages = signal<number | null>(null);

  protected readonly errorMessage = signal('');

  protected readonly cartMessage = signal('');

  protected readonly cartError = signal('');

  protected readonly page = computed(() => this.query().page ?? 1);

  /** Next stays enabled while totalPages is unknown (e.g. after a 501) */
  protected readonly isLastPage = computed(() => {
    const totalPages = this.totalPages();
    return totalPages !== null && this.page() >= totalPages;
  });

  /** Reloads the list every time the URL query params change */
  ngOnInit(): void {
    this.route.queryParamMap.subscribe((params) => {
      this.query.set(this.toQuery(params));
      this.loadMovies();
    });
  }

  /** Merges changes into the URL query params, which reloads the list */
  protected update(changes: Params): void {
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: changes,
      queryParamsHandling: 'merge',
    });
  }

  /** Adds one copy of the movie to the cart; on error, shows the message from the response */
  protected addToCart(movieId: string): void {
    this.cartMessage.set('');
    this.cartError.set('');
    this.cartService.addItem(movieId, 1).subscribe({
      next: (response) => {
        this.cartMessage.set(`Added to cart (${response.totalQuantity} in cart)`);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Adding to cart failed:', error);
        this.cartError.set(error.error?.error ?? error.message);
      },
    });
  }

  /** Reads the URL query params and applies the defaults (rating, desc, page 1, limit 25) */
  private toQuery(params: ParamMap): MovieListQuery {
    const genreId = params.get('genreId');
    const limit = Number(params.get('limit'));
    return {
      genreId: genreId ? Number(genreId) : undefined,
      startsWith: params.get('startsWith') ?? undefined,
      sortBy: params.get('sortBy') === 'title' ? 'title' : 'rating',
      order: params.get('order') === 'asc' ? 'asc' : 'desc',
      page: Math.max(Number(params.get('page')) || 1, 1),
      limit: limit === 10 || limit === 50 || limit === 100 ? limit : 25,
    };
  }

  /** Calls getMovies; on error, clears the table and shows the message from the response */
  private loadMovies(): void {
    this.errorMessage.set('');
    this.movieService.getMovies(this.query()).subscribe({
      next: (response) => {
        this.movies.set(response.items);
        this.totalPages.set(response.totalPages);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Loading movies failed:', error);
        this.movies.set([]);
        this.totalPages.set(null);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }
}
