import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  AdvancedSearchQuery,
  AutocompleteItem,
  FulltextSearchQuery,
  Movie,
  MovieListQuery,
  MovieSummary,
  PagedResponse,
} from '../models/movie.model';
/** Calls the movie endpoints of the backend */
@Injectable({ providedIn: 'root' })
export class MovieService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/api/v1`;

  /** GET /api/v1/movies/:id: single movie page */
  getById(id: string): Observable<Movie> {
    return this.http.get<Movie>(`${this.baseUrl}/movies/${id}`);
  }

  /** GET /api/v1/movies/search: advanced search form (title, year, director, star) */
  search(query: AdvancedSearchQuery): Observable<PagedResponse<MovieSummary>> {
    let params = new HttpParams();
    if (query.title) params = params.set('title', query.title);
    if (query.year) params = params.set('year', query.year);
    if (query.director) params = params.set('director', query.director);
    if (query.star) params = params.set('star', query.star);
    if (query.sortBy) params = params.set('sortBy', query.sortBy);
    if (query.order) params = params.set('order', query.order);
    if (query.page) params = params.set('page', query.page);
    if (query.limit) params = params.set('limit', query.limit);
    return this.http.get<PagedResponse<MovieSummary>>(`${this.baseUrl}/movies/search`, { params });
  }

  /** GET /api/v1/movies/fulltext-search: main search box ("Search" button or Enter) */
  fulltextSearch(query: FulltextSearchQuery): Observable<PagedResponse<MovieSummary>> {
    let params = new HttpParams().set('q', query.q);
    if (query.sortBy) params = params.set('sortBy', query.sortBy);
    if (query.order) params = params.set('order', query.order);
    if (query.page) params = params.set('page', query.page);
    if (query.limit) params = params.set('limit', query.limit);
    return this.http.get<PagedResponse<MovieSummary>>(`${this.baseUrl}/movies/fulltext-search`, {
      params,
    });
  }

  /**
   * GET /api/v1/movies/autocomplete: suggestions while typing (max 10).
   * Search box rules (Phase 4): 3+ characters, 300ms delay, cache per query,
   * console.log (start, cache or server, list), arrow keys, Enter/click opens the movie page.
   */
  autocomplete(q: string): Observable<AutocompleteItem[]> {
    return this.http.get<AutocompleteItem[]>(`${this.baseUrl}/movies/autocomplete`, {
      params: { q },
    });
  }

  /** GET /api/v1/movies: movie list (browse by genre or first character, sort, Next / Previous) */
  getMovies(query: MovieListQuery): Observable<PagedResponse<MovieSummary>> {
    let params = new HttpParams();
    if (query.genreId) params = params.set('genreId', query.genreId);
    if (query.startsWith) params = params.set('startsWith', query.startsWith);
    if (query.sortBy) params = params.set('sortBy', query.sortBy);
    if (query.order) params = params.set('order', query.order);
    if (query.page) params = params.set('page', query.page);
    if (query.limit) params = params.set('limit', query.limit);
    return this.http.get<PagedResponse<MovieSummary>>(`${this.baseUrl}/movies`, { params });
  }
}
