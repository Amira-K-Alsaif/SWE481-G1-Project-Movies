package models

import javax.inject.{Inject, Singleton}
import models.generated.Tables.BROWSING_HISTORY
import org.jooq.DSLContext
import org.jooq.impl.DSL
import scala.jdk.CollectionConverters._

/** Remembers the movies each customer opened and recommends movies like them.
  *
  * A movie is scored against every movie the customer opened: 1 point for each genre they share, 3 for each star and 5
  * for the director. The movies the customer has not opened yet come back from the highest score to the lowest. Ties,
  * and customers with no history at all, are ordered by rating, so a new customer sees the best rated movies.
  */
@Singleton
class RecommendationModel @Inject() (dsl: DSLContext, movieModel: MovieModel) {

  /** Saves that a customer opened a movie. A customer has one row per movie: opening it again only updates the time. */
  def recordView(customerId: Int, movieId: String): Unit = {
    dsl
      .insertInto(BROWSING_HISTORY)
      .columns(BROWSING_HISTORY.CUSTOMERID, BROWSING_HISTORY.MOVIEID)
      .values(Int.box(customerId), movieId)
      .onConflict(BROWSING_HISTORY.CUSTOMERID, BROWSING_HISTORY.MOVIEID)
      .doUpdate()
      .set(BROWSING_HISTORY.VIEWEDAT, DSL.currentLocalDateTime())
      .execute()
    ()
  }

  /** The movies to recommend to a customer, best first, with their rating, genres and cast. */
  def recommendationsFor(customerId: Int, limit: Int = RecommendationModel.DefaultLimit): List[MovieDetail] = {
    val ids = dsl
      .resultQuery(RecommendationModel.Query, Int.box(customerId), Int.box(math.max(limit, 1)))
      .fetch()
      .getValues(0, classOf[String])
      .asScala
      .toList
    movieModel.findByIds(ids)
  }
}

object RecommendationModel {

  /** How many movies are recommended when the request does not say. */
  val DefaultLimit = 6

  /** The most movies one request can ask for. */
  val MaxLimit = 20

  val GenrePoints    = 1
  val StarPoints     = 3
  val DirectorPoints = 5

  /** The ids of the movies to recommend. The first parameter is the customer, the second is how many ids to return. */
  private val Query: String =
    s"""WITH seen AS (
       |  SELECT movieId FROM browsing_history WHERE customerId = ?
       |),
       |genre_score AS (
       |  SELECT other.movieId AS movieId, COUNT(*) AS n
       |  FROM seen
       |  JOIN genres_in_movies mine ON mine.movieId = seen.movieId
       |  JOIN genres_in_movies other ON other.genreId = mine.genreId
       |  GROUP BY other.movieId
       |),
       |star_score AS (
       |  SELECT other.movieId AS movieId, COUNT(*) AS n
       |  FROM seen
       |  JOIN stars_in_movies mine ON mine.movieId = seen.movieId
       |  JOIN stars_in_movies other ON other.starId = mine.starId
       |  GROUP BY other.movieId
       |),
       |director_score AS (
       |  SELECT other.id AS movieId, COUNT(*) AS n
       |  FROM seen
       |  JOIN movies mine ON mine.id = seen.movieId
       |  JOIN movies other ON other.director = mine.director
       |  GROUP BY other.id
       |)
       |SELECT m.id
       |FROM movies m
       |LEFT JOIN genre_score g ON g.movieId = m.id
       |LEFT JOIN star_score s ON s.movieId = m.id
       |LEFT JOIN director_score d ON d.movieId = m.id
       |LEFT JOIN ratings r ON r.movieId = m.id
       |WHERE m.id NOT IN (SELECT movieId FROM seen)
       |ORDER BY COALESCE(g.n, 0) * $GenrePoints + COALESCE(s.n, 0) * $StarPoints + COALESCE(d.n, 0) * $DirectorPoints DESC,
       |         COALESCE(r.rating, 0) DESC, COALESCE(r.numVotes, 0) DESC, m.id
       |LIMIT ?""".stripMargin
}
