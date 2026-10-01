package models

import javax.inject._
import org.jooq.DSLContext
import generated.tables.pojos._

/** Database access for genres (jOOQ). */
@Singleton
class GenreModel @Inject() (dsl: DSLContext) {

  /** All genres sorted by name. TODO (Phase 4): SELECT * FROM genres ORDER BY name */
  def findAll(): Seq[Genres] = ???
}
