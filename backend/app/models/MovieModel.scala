package models

import javax.inject._
import org.jooq.DSLContext
import generated.tables.pojos._

/** Database access for movies (jOOQ). */
@Singleton
class MovieModel @Inject()(dsl: DSLContext) {

  /**
   * Finds one movie by its id.
   * TODO (Phase 4): SELECT * FROM movies WHERE id = ?
   */
  def findById(id: String): Option[Movies] = ???

  /**
   * Finds the rating of a movie (may not exist).
   * TODO (Phase 4): SELECT * FROM ratings WHERE movieId = ?
   */
  def findRating(movieId: String): Option[Ratings] = ???

  /**
   * Finds all genres of a movie.
   * TODO (Phase 4): SELECT g.* FROM genres g
   *                 JOIN genres_in_movies gm ON g.id = gm.genreId
   *                 WHERE gm.movieId = ?
   */
  def findGenres(movieId: String): Seq[Genres] = ???

  /**
   * Finds all stars of a movie.
   * TODO (Phase 4): SELECT s.* FROM stars s
   *                 JOIN stars_in_movies sm ON s.id = sm.starId
   *                 WHERE sm.movieId = ?
   */
  def findStars(movieId: String): Seq[Stars] = ???
}