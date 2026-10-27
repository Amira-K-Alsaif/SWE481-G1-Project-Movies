package models

import javax.inject.{Inject, Singleton}
import models.generated.Tables.{MOVIES, STARS, STARS_IN_MOVIES}
import org.jooq.DSLContext
import scala.jdk.CollectionConverters._

/** A single movie a star appeared in, as listed within their filmography. */
case class MovieSummary(id: String, title: String)

/** A star's full detail, including their complete filmography. */
case class StarDetail(
  id: String,
  name: String,
  birthYear: Option[Int],
  movies: List[MovieSummary]
)

@Singleton
class StarModel @Inject() (dsl: DSLContext) {

  /** Looks up a star by ID, including their full filmography, returning None if no star has that ID. */
  def findById(starId: String): Option[StarDetail] =
    Option(
      dsl
        .select(STARS.ID, STARS.NAME, STARS.BIRTHYEAR)
        .from(STARS)
        .where(STARS.ID.eq(starId))
        .fetchOne()
    ).map { star =>
      val movies = dsl
        .select(MOVIES.ID, MOVIES.TITLE)
        .from(STARS_IN_MOVIES)
        .join(MOVIES)
        .on(MOVIES.ID.eq(STARS_IN_MOVIES.MOVIEID))
        .where(STARS_IN_MOVIES.STARID.eq(starId))
        .orderBy(MOVIES.TITLE)
        .fetch()
        .asScala
        .map(m => MovieSummary(m.get(MOVIES.ID), m.get(MOVIES.TITLE)))
        .toList

      StarDetail(
        id = star.get(STARS.ID),
        name = star.get(STARS.NAME),
        birthYear = Option(star.get(STARS.BIRTHYEAR)).map(_.intValue),
        movies = movies
      )
    }
}
