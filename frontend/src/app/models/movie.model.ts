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
