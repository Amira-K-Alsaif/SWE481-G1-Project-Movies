import {
  GenresResponse,
  MovieDetailResponse,
  StarDetailResponse,
} from "../app/models/models";

/**
 * Test data shared by the movie specs. "Match Point" and "Marlon Brando" are
 * real rows of the IMDb sample database (DB/data-loading.sql); the other
 * movies are synthetic and only used where the exact content does not matter.
 */

/** Real movie `tt0416320`. */
export const MATCH_POINT: MovieDetailResponse = {
  id: "tt0416320",
  title: "Match Point",
  year: 2005,
  director: "Woody Allen",
  rating: 7.7,
  genres: [
    { id: 18, text: "Romance" },
    { id: 9, text: "Drama" },
    { id: 21, text: "Thriller" },
  ],
  stars: [
    { starID: "nm0328828", name: "Matthew Goode" },
    { starID: "nm0424060", name: "Scarlett Johansson" },
  ],
};

/** A synthetic movie used to fill pages. */
export function syntheticMovie(index: number): MovieDetailResponse {
  return {
    id: `tt${String(1000000 + index)}`,
    title: `Synthetic Movie ${String(index).padStart(2, "0")}`,
    year: 2000 + (index % 20),
    director: `Director ${String(index)}`,
    rating: 5 + (index % 5),
    genres: [{ id: 6, text: "Comedy" }],
    stars: [
      { starID: `nm${String(2000000 + index)}`, name: `Star ${String(index)}` },
    ],
  };
}

/** Real star `nm0000008`. */
export const MARLON_BRANDO: StarDetailResponse = {
  id: "nm0000008",
  name: "Marlon Brando",
  birthYear: 1924,
  movies: [
    { id: "tt0145937", title: "Naqoyqatsi" },
    { id: "tt0227445", title: "The Score" },
  ],
};

/** A few of the 23 genres of the database. */
export const GENRES: GenresResponse[] = [
  { id: 1, text: "Action" },
  { id: 6, text: "Comedy" },
  { id: 9, text: "Drama" },
];
