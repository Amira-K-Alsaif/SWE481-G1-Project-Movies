package support

import models._

/** Test data for the Movies tests. "Match Point" and "Marlon Brando" are real rows of the IMDb sample database. */
object MovieTestData {

  /** Real movie `tt0416320`. */
  val matchPoint: MovieDetail = MovieDetail(
    id = "tt0416320",
    title = "Match Point",
    year = 2005,
    director = "Woody Allen",
    rating = 7.7,
    genres = List(GenreSummary(18, "Romance"), GenreSummary(9, "Drama"), GenreSummary(21, "Thriller")),
    stars = List(StarSummary("nm0328828", "Matthew Goode"), StarSummary("nm0424060", "Scarlett Johansson"))
  )

  /** A synthetic movie, used to fill pages. */
  def synthetic(index: Int): MovieDetail = MovieDetail(
    id = s"tt${1000000 + index}",
    title = f"Synthetic Movie $index%02d",
    year = 2000 + (index % 20),
    director = s"Director $index",
    rating = 5.0 + (index % 5),
    genres = List(GenreSummary(6, "Comedy")),
    stars = List(StarSummary(s"nm${2000000 + index}", s"Star $index"))
  )

  /** Real star `nm0000008`. */
  val marlonBrando: StarDetail = StarDetail(
    id = "nm0000008",
    name = "Marlon Brando",
    birthYear = Some(1924),
    movies = List(MovieSummary("tt0145937", "Naqoyqatsi"), MovieSummary("tt0227445", "The Score"))
  )
}
