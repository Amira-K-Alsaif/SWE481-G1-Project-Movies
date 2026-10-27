package models

import javax.inject.{Inject, Singleton}
import org.jooq.DSLContext
import models.generated.Tables.GENRES
import models.generated.tables.pojos.Genres
import scala.jdk.CollectionConverters._

@Singleton
class GenreModel @Inject() (dsl: DSLContext) {

  /** Returns every genre in the database. */
  def all(): List[Genres] =
    dsl
      .select(GENRES.ID, GENRES.NAME)
      .from(GENRES)
      .orderBy(GENRES.ID)
      .fetch()
      .asScala
      .map(r => new Genres(r.get(GENRES.ID), r.get(GENRES.NAME)))
      .toList
}
