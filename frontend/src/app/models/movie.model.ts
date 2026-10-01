/** A genre shown on the movie page (links to browse by genre). */
export interface GenreRef {
  id: number;
  name: string;
}

/** A star shown on the movie page (links to the single star page). */
export interface StarRef {
  id: string;
  name: string;
}

/** Response of GET /api/v1/movies/:id */
export interface Movie {
  id: string;
  title: string;
  year: number;
  director: string;
  rating: number | null;
  genres: GenreRef[];
  stars: StarRef[];
}

/** One movie in the search results (first 3 genres and first 3 stars). */
export interface MovieSummary {
  id: string;
  title: string;
  year: number;
  director: string;
  rating: number | null;
  genres: GenreRef[];
  stars: StarRef[];
}

/** One page of search results. */
export interface PagedResponse<T> {
  items: T[];
  page: number;
  limit: number;
  totalItems: number;
  totalPages: number;
}

/** Query params of GET /api/v1/movies/search (advanced search form). */
export interface AdvancedSearchQuery {
  title?: string;
  year?: number;
  director?: string;
  star?: string;
  sortBy?: 'title' | 'rating';
  order?: 'asc' | 'desc';
  page?: number;
  limit?: 10 | 25 | 50 | 100;
}

/** Query params of GET /api/v1/movies/fulltext-search (main search box). */
export interface FulltextSearchQuery {
  q: string;
  sortBy?: 'title' | 'rating';
  order?: 'asc' | 'desc';
  page?: number;
  limit?: 10 | 25 | 50 | 100;
}

/** One suggestion from GET /api/v1/movies/autocomplete. */
export interface AutocompleteItem {
  id: string;
  title: string;
  year: number;
}

/** Query params of GET /api/v1/movies (browse by genre or first character) */
export interface MovieListQuery {
  genreId?: number;
  startsWith?: string;
  sortBy?: 'title' | 'rating';
  order?: 'asc' | 'desc';
  page?: number;
  limit?: 10 | 25 | 50 | 100;
}
