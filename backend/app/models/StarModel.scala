package models

import javax.inject._
import org.jooq.DSLContext
import generated.tables.pojos._

/** Database access for stars (jOOQ). */
@Singleton
class StarModel @Inject() (dsl: DSLContext) {

  /** Finds one star by its id. TODO (Phase 4): SELECT * FROM stars WHERE id = ?
    */
  def findById(id: String): Option[Stars] = ???

  /** Finds all movies the star acted in. TODO (Phase 4): SELECT m.* FROM movies m JOIN
    * stars_in_movies sm ON m.id = sm.movieId WHERE sm.starId = ?
    */
  def findMovies(starId: String): Seq[Movies] = ???

  /** Inserts a new star (dashboard) and returns the generated id. TODO (Phase 4): generate the next
    * star id, then INSERT INTO stars (id, name, birthYear) VALUES (?, ?, ?)
    */
  def insert(name: String, birthYear: Option[Int]): String = ???
}
