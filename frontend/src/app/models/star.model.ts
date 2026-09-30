/** A movie shown on the star page (links to the single movie page). */
export interface StarMovie {
  id: string;
  title: string;
  year: number;
}

/** Response of GET /api/v1/stars/:id */
export interface Star {
  id: string;
  name: string;
  birthYear: number | null;
  movies: StarMovie[];
}
