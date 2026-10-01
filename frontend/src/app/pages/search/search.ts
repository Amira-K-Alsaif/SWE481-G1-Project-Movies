import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, ParamMap, Params, Router, RouterLink } from '@angular/router';
import { AdvancedSearchQuery, MovieSummary } from '../../models/movie.model';
import { MovieService } from '../../services/movie.service';

/** Advanced search page (title, year, director, star); the URL holds the state */
@Component({
  imports: [RouterLink],
  selector: 'app-search',
  templateUrl: './search.html',
})
export class Search implements OnInit {
  private readonly movieService = inject(MovieService);

  private readonly route = inject(ActivatedRoute);

  private readonly router = inject(Router);

  protected readonly limits = [10, 25, 50, 100];

  protected readonly query = signal<AdvancedSearchQuery>({});

  protected readonly movies = signal<MovieSummary[]>([]);

  protected readonly totalPages = signal<number | null>(null);

  protected readonly errorMessage = signal('');

  protected readonly page = computed(() => this.query().page ?? 1);

  protected readonly isLastPage = computed(() => {
    const totalPages = this.totalPages();
    return totalPages !== null && this.page() >= totalPages;
  });

  /** Searches on every URL change, only when at least one search field is set */
  ngOnInit(): void {
    this.route.queryParamMap.subscribe((params) => {
      this.query.set(this.toQuery(params));
      const { title, year, director, star } = this.query();
      if (title || year || director || star) {
        this.loadMovies();
      } else {
        this.movies.set([]);
        this.totalPages.set(null);
      }
    });
  }

  /** Writes the form fields to the URL (empty fields are removed) and goes back to page 1 */
  protected submit(
    event: Event,
    title: string,
    year: string,
    director: string,
    star: string,
  ): void {
    event.preventDefault();
    this.update({
      title: title || null,
      year: year || null,
      director: director || null,
      star: star || null,
      page: 1,
    });
  }

  /** Merges changes into the URL query params, which runs the search again */
  protected update(changes: Params): void {
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: changes,
      queryParamsHandling: 'merge',
    });
  }

  /** Reads the URL query params and applies the defaults (rating, desc, page 1, limit 25) */
  private toQuery(params: ParamMap): AdvancedSearchQuery {
    const year = params.get('year');
    const limit = Number(params.get('limit'));
    return {
      title: params.get('title') ?? undefined,
      year: year ? Number(year) : undefined,
      director: params.get('director') ?? undefined,
      star: params.get('star') ?? undefined,
      sortBy: params.get('sortBy') === 'title' ? 'title' : 'rating',
      order: params.get('order') === 'asc' ? 'asc' : 'desc',
      page: Math.max(Number(params.get('page')) || 1, 1),
      limit: limit === 10 || limit === 50 || limit === 100 ? limit : 25,
    };
  }

  /** Calls search; on error, clears the table and shows the message from the response */
  private loadMovies(): void {
    this.errorMessage.set('');
    this.movieService.search(this.query()).subscribe({
      next: (response) => {
        this.movies.set(response.items);
        this.totalPages.set(response.totalPages);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Search failed:', error);
        this.movies.set([]);
        this.totalPages.set(null);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }
}
