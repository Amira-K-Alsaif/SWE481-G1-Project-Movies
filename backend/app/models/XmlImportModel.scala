package models

import javax.inject.{Inject, Singleton}
import models.generated.Tables.{GENRES, GENRES_IN_MOVIES, MOVIES, STARS, STARS_IN_MOVIES}
import org.jooq.DSLContext
import scala.collection.mutable
import scala.jdk.CollectionConverters._

@Singleton
class XmlImportModel @Inject() (dsl: DSLContext) {

  /** Loads the set of every movie ID currently in the database, used to detect duplicates during XML import. */
  def loadExistingMovieIds(): Set[String] =
    dsl.select(MOVIES.ID).from(MOVIES).fetch().asScala.map(_.get(MOVIES.ID)).toSet

  /** Loads a mapping of existing genre names to their IDs, used to avoid inserting duplicate genres during import. */
  def loadExistingGenres(): mutable.Map[String, Int] = {
    val genres = mutable.Map.empty[String, Int]
    dsl.select(GENRES.NAME, GENRES.ID).from(GENRES).fetch().asScala.foreach { r =>
      genres(r.get(GENRES.NAME)) = r.get(GENRES.ID).intValue
    }
    genres
  }

  /** Loads a mapping of existing star names to their IDs, used to avoid inserting duplicate stars during import. */
  def loadExistingStars(): mutable.Map[String, String] = {
    val stars = mutable.Map.empty[String, String]
    dsl.select(STARS.NAME, STARS.ID).from(STARS).fetch().asScala.foreach { r =>
      stars(r.get(STARS.NAME)) = r.get(STARS.ID)
    }
    stars
  }

  /** Inserts a new movie row into the database. */
  def insertMovie(id: String, title: String, year: Int, director: String): Unit =
    dsl
      .insertInto(MOVIES)
      .set(MOVIES.ID, id)
      .set(MOVIES.TITLE, title)
      .set(MOVIES.YEAR, Int.box(year))
      .set(MOVIES.DIRECTOR, director)
      .execute()

  /** Inserts a new genre and returns its generated ID. */
  def insertGenre(name: String): Int =
    dsl.insertInto(GENRES).set(GENRES.NAME, name).returning(GENRES.ID).fetchOne().getId.intValue

  /** Creates a genre-to-movie association, ignoring duplicate-key errors. */
  def linkGenreToMovie(genreId: Int, movieId: String): Unit =
    dsl
      .insertInto(GENRES_IN_MOVIES)
      .set(GENRES_IN_MOVIES.GENREID, Int.box(genreId))
      .set(GENRES_IN_MOVIES.MOVIEID, movieId)
      .onConflictDoNothing()
      .execute()

  /** Inserts a new star, optionally including a birth year. */
  def insertStar(id: String, name: String, birthYear: Option[Int]): Unit =
    dsl
      .insertInto(STARS)
      .set(STARS.ID, id)
      .set(STARS.NAME, name)
      .set(STARS.BIRTHYEAR, birthYear.map(Int.box).orNull)
      .execute()

  /** Creates a star-to-movie association, ignoring duplicate-key errors. */
  def linkStarToMovie(starId: String, movieId: String): Unit =
    dsl
      .insertInto(STARS_IN_MOVIES)
      .set(STARS_IN_MOVIES.STARID, starId)
      .set(STARS_IN_MOVIES.MOVIEID, movieId)
      .onConflictDoNothing()
      .execute()
}
