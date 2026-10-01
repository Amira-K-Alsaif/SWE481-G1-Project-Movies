package models

import javax.inject._
import org.jooq.DSLContext
import generated.tables.pojos._

/** Database access for movies (jOOQ). */
@Singleton
class MovieModel @Inject() (dsl: DSLContext) {

  /** Finds one movie by its id. TODO (Phase 4): SELECT * FROM movies WHERE id = ?
    */
  def findById(id: String): Option[Movies] = ???

  /** Finds the rating of a movie (may not exist). TODO (Phase 4): SELECT * FROM ratings WHERE
    * movieId = ?
    */
  def findRating(movieId: String): Option[Ratings] = ???

  /** Finds all genres of a movie. TODO (Phase 4): SELECT g.* FROM genres g JOIN genres_in_movies gm
    * ON g.id = gm.genreId WHERE gm.movieId = ?
    */
  def findGenres(movieId: String): Seq[Genres] = ???

  /** Finds all stars of a movie. TODO (Phase 4): SELECT s.* FROM stars s JOIN stars_in_movies sm ON
    * s.id = sm.starId WHERE sm.movieId = ?
    */
  def findStars(movieId: String): Seq[Stars] = ???

  /** Advanced search (title, year, director, star name combined with AND), one page of results.
    * TODO (Phase 4): SELECT m.* FROM movies m ... WHERE title ILIKE ? AND year = ? AND director
    * ILIKE ? AND star name ILIKE ? ORDER BY sortBy order LIMIT ? OFFSET ?
    */
  def search(
      title: Option[String],
      year: Option[Int],
      director: Option[String],
      star: Option[String],
      sortBy: String,
      order: String,
      page: Int,
      limit: Int
  ): Seq[Movies] = ???

  /** Full-text search on title, every word as a prefix, one page of results. TODO (Phase 4): SELECT
    * * FROM movies WHERE to_tsvector('simple', title) @@ to_tsquery('simple', 'good:* & u:*') ORDER
    * BY sortBy order LIMIT ? OFFSET ?
    */
  def fulltextSearch(q: String, sortBy: String, order: String, page: Int, limit: Int): Seq[Movies] =
    ???

  /** Autocomplete suggestions with the same full-text matching as fulltextSearch. TODO (Phase 4):
    * same query as fulltextSearch with LIMIT maxResults
    */
  def autocomplete(q: String, maxResults: Int): Seq[Movies] = ???

  /** Movie list for browsing (by genre or first character), one page of results.
    *
    * TODO (Phase 4): filter by genre or title prefix, ORDER BY sortBy order, LIMIT ? OFFSET ?
    */
  def browse(
      genreId: Option[Int],
      startsWith: Option[String],
      sortBy: String,
      order: String,
      page: Int,
      limit: Int
  ): Seq[Movies] = ???

  /** Adds a movie with one star and one genre (dashboard) through the add_movie stored procedure.
    * Returns (movieId, starId, genreId, messages), or None if the movie already exists. TODO (Phase
    * 4): CALL add_movie(title, year, director, starName, genreName)
    */
  def addMovie(
      title: String,
      year: Int,
      director: String,
      starName: String,
      genreName: String
  ): Option[(String, String, Int, Seq[String])] = ???
}
