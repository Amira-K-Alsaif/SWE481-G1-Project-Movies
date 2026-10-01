import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, ParamMap, Params, Router, RouterLink } from '@angular/router';
import { AutocompleteItem, FulltextSearchQuery, MovieSummary } from '../../models/movie.model';
import { MovieService } from '../../services/movie.service';

/** Main search box: autocomplete suggestions while typing, full-text results on Search or Enter */
@Component({
  imports: [RouterLink],
  selector: 'app-fulltext-search',
  templateUrl: './fulltext-search.html',
})
export class FulltextSearch implements OnInit {
  private readonly movieService = inject(MovieService);

  private readonly route = inject(ActivatedRoute);

  private readonly router = inject(Router);

  protected readonly limits = [10, 25, 50, 100];

  protected readonly query = signal<FulltextSearchQuery>({ q: '' });

  protected readonly suggestions = signal<AutocompleteItem[]>([]);

  protected readonly suggestionsError = signal('');

  protected readonly movies = signal<MovieSummary[]>([]);

  protected readonly totalPages = signal<number | null>(null);

  protected readonly errorMessage = signal('');

  protected readonly page = computed(() => this.query().page ?? 1);

  protected readonly isLastPage = computed(() => {
    const totalPages = this.totalPages();
    return totalPages !== null && this.page() >= totalPages;
  });

  /** Runs the full-text search on every URL change, only when q is set */
  ngOnInit(): void {
    this.route.queryParamMap.subscribe((params) => {
      this.query.set(this.toQuery(params));
      if (this.query().q) {
        this.loadMovies();
      } else {
        this.movies.set([]);
        this.totalPages.set(null);
      }
    });
  }

  /** Calls autocomplete on every keystroke (Phase 4: 3+ characters, 300ms delay, cache) */
  protected suggest(q: string): void {
    this.suggestionsError.set('');
    if (!q) {
      this.suggestions.set([]);
      return;
    }
    this.movieService.autocomplete(q).subscribe({
      next: (response) => {
        this.suggestions.set(response);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Autocomplete failed:', error);
        this.suggestions.set([]);
        this.suggestionsError.set(error.error?.error ?? error.message);
      },
    });
  }

  /** Writes q to the URL, clears the suggestions and goes back to page 1 */
  protected submit(event: Event, q: string): void {
    event.preventDefault();
    this.suggestions.set([]);
    this.suggestionsError.set('');
    this.update({ q: q || null, page: 1 });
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
  private toQuery(params: ParamMap): FulltextSearchQuery {
    const limit = Number(params.get('limit'));
    return {
      q: params.get('q') ?? '',
      sortBy: params.get('sortBy') === 'title' ? 'title' : 'rating',
      order: params.get('order') === 'asc' ? 'asc' : 'desc',
      page: Math.max(Number(params.get('page')) || 1, 1),
      limit: limit === 10 || limit === 50 || limit === 100 ? limit : 25,
    };
  }

  /** Calls fulltextSearch; on error, clears the table and shows the message from the response */
  private loadMovies(): void {
    this.errorMessage.set('');
    this.movieService.fulltextSearch(this.query()).subscribe({
      next: (response) => {
        this.movies.set(response.items);
        this.totalPages.set(response.totalPages);
      },
      error: (error: HttpErrorResponse) => {
        console.error('Full-text search failed:', error);
        this.movies.set([]);
        this.totalPages.set(null);
        this.errorMessage.set(error.error?.error ?? error.message);
      },
    });
  }
}
