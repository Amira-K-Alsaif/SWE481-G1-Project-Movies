package unit.models

import models.{GenreModel, MovieModel, StarModel}
import org.jooq.{DSLContext, SQLDialect}
import org.jooq.impl.DSL
import org.jooq.tools.jdbc.{MockConnection, MockDataProvider, MockExecuteContext, MockResult}
import org.scalatestplus.play.PlaySpec

/** Unit tests for MovieModel, StarModel and GenreModel (Phase 3, backend unit tests).
  *
  * The database is replaced by jOOQ's MockConnection, which answers every query with an empty result. The tests
  * describe how the models behave when the database holds nothing that matches: no movie/star is found, and lists are
  * empty. Until Phase 4 every model method throws NotImplementedError("not implemented yet").
  */
class MovieModelsEmptyDatabaseSpec extends PlaySpec {

  /** A DSLContext whose database answers every query with no rows. */
  private def emptyDatabase: DSLContext = {
    val provider = new MockDataProvider {
      override def execute(ctx: MockExecuteContext): Array[MockResult] =
        Array(new MockResult(0, DSL.using(SQLDialect.POSTGRES).newResult()))
    }
    DSL.using(new MockConnection(provider), SQLDialect.POSTGRES)
  }

  "MovieModel on an empty database" must {
    val model = new MovieModel(emptyDatabase)

    "find no movie by id" in {
      model.findById("tt0000000") mustBe None
    }

    "list no movies of a genre" in {
      model.findByGenreOptimized(1) mustBe empty
    }

    "list no movies for a title letter" in {
      model.findByTitleOptimized("A") mustBe empty
    }

    "find no movies in a search" in {
      model.search("Match", Some(2005), "Woody", "Scarlett") mustBe empty
    }

    "find no movies in a full-text search" in {
      model.fullTextSearch("match") mustBe empty
    }

    "suggest no titles" in {
      model.autocomplete("mat") mustBe empty
    }
  }

  "StarModel on an empty database" must {
    "find no star by id" in {
      new StarModel(emptyDatabase).findById("nm0000008") mustBe None
    }
  }

  "GenreModel on an empty database" must {
    "list no genres" in {
      new GenreModel(emptyDatabase).all() mustBe empty
    }
  }
}
