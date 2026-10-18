package unit.models

import models.CartModel
import org.jooq.{DSLContext, SQLDialect}
import org.jooq.impl.DSL
import org.jooq.tools.jdbc.{MockConnection, MockDataProvider, MockExecuteContext, MockResult}
import org.scalatestplus.play.PlaySpec
import scala.collection.mutable.ListBuffer

/** Unit tests for CartModel (Phase 3, backend unit tests).
  *
  * The database is replaced by jOOQ's MockConnection, which remembers the SQL it receives and answers every query with
  * no rows. There is one test per model function. Until Phase 4 every model method throws NotImplementedError("not
  * implemented yet").
  */
class CartModelSpec extends PlaySpec {

  /** A database that answers every query with no rows and remembers the SQL it was asked to run. */
  private class RecordingDatabase {
    val executed: ListBuffer[String] = ListBuffer.empty[String]

    private val provider = new MockDataProvider {
      override def execute(ctx: MockExecuteContext): Array[MockResult] = {
        executed += ctx.sql()
        Array(new MockResult(1, DSL.using(SQLDialect.POSTGRES).newResult()))
      }
    }

    val dsl: DSLContext = DSL.using(new MockConnection(provider), SQLDialect.POSTGRES)
  }

  "CartModel.validateCard" must {
    "answer false when no credit card matches" in {
      val model = new CartModel(new RecordingDatabase().dsl)
      model.validateCard(1, "John", "Doe", "4111111111111111", "2027-01-01") mustBe false
    }
  }

  "CartModel.recordSales" must {
    "write the sales of the movies of the cart, and nothing for an empty cart" in {
      withClue("two movies: ") {
        val database = new RecordingDatabase()
        new CartModel(database.dsl).recordSales(1, List("tt1375666", "tt0468569"))
        database.executed.exists(_.toLowerCase.contains("insert")) mustBe true
      }

      withClue("empty cart: ") {
        val database = new RecordingDatabase()
        new CartModel(database.dsl).recordSales(1, Nil)
        database.executed.toList mustBe Nil
      }
    }
  }
}
