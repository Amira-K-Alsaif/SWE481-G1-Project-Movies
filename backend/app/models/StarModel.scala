package models

import javax.inject._
import org.jooq.DSLContext
import generated.tables.pojos._

/** Database access for stars (jOOQ). */
@Singleton
class StarModel @Inject()(dsl: DSLContext) {

  /**
   * Finds one star by its id.
   * TODO (Phase 4): SELECT * FROM stars WHERE id = ?
   */
  def findById(id: String): Option[Stars] = ???

  /**
   * Finds all movies the star acted in.
   * TODO (Phase 4): SELECT m.* FROM movies m
   *                 JOIN stars_in_movies sm ON m.id = sm.movieId
   *                 WHERE sm.starId = ?
   */
  def findMovies(starId: String): Seq[Movies] = ???
}