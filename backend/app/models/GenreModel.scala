package models

import javax.inject._
import org.jooq.DSLContext
import generated.tables.pojos._

@Singleton
class GenreModel @Inject() (dsl: DSLContext) {

  def findAll(): Seq[Genres] = ???
}
