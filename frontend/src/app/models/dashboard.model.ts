/** One column of a table in the dashboard metadata. */
export interface ColumnMetadata {
  name: string;
  type: string;
}

/** One table in the response of GET /api/v1/dashboard/metadata */
export interface TableMetadata {
  table: string;
  columns: ColumnMetadata[];
}

/** Body of POST /api/v1/dashboard/stars (birthYear is optional) */
export interface AddStarRequest {
  name: string;
  birthYear?: number;
}

/** Response of POST /api/v1/dashboard/stars */
export interface NewStar {
  id: string;
  name: string;
  birthYear: number | null;
}

/** Body of POST /api/v1/dashboard/movies (one star and one genre) */
export interface AddMovieRequest {
  title: string;
  year: number;
  director: string;
  starName: string;
  genreName: string;
}

/** Response of POST /api/v1/dashboard/movies */
export interface NewMovie {
  movieId: string;
  starId: string;
  genreId: number;
  messages: string[];
}
