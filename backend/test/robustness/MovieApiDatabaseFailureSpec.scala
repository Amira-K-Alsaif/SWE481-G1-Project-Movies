package robustness

import org.jooq.tools.jdbc.{MockConnection, MockDataProvider, MockExecuteContext, MockResult}
import org.jooq.{DSLContext, SQLDialect}
import org.jooq.impl.DSL
import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerSuite
import play.api.Application
import play.api.inject.bind
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.Json
import play.api.test.Helpers._
import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Await
import scala.concurrent.duration._
import support.ApiClient
import java.sql.SQLException

/** Robustness tests for the Movies API (Phase 3): what happens when the DATABASE FAILS.
  *
  * The application is started with a DSLContext whose database throws an SQLException on every query (as if PostgreSQL
  * were down or the connection were lost). Every endpoint must answer with a clean 500 error, must not hang, and the
  * application must keep answering the next requests (it must not crash).
  *
  * Until Phase 4 the endpoints answer 501, so the tests fail with "501 was not equal to 500".
  */
class MovieApiDatabaseFailureSpec extends PlaySpec with GuiceOneAppPerSuite {

  private val brokenDatabase: DSLContext = {
    val provider = new MockDataProvider {
      override def execute(ctx: MockExecuteContext): Array[MockResult] =
        throw new SQLException("the database is down")
    }
    DSL.using(new MockConnection(provider), SQLDialect.POSTGRES)
  }

  override def fakeApplication(): Application =
    new GuiceApplicationBuilder().overrides(bind[DSLContext].toInstance(brokenDatabase)).build()

  implicit lazy val mat: org.apache.pekko.stream.Materializer = app.materializer

  private lazy val api = new ApiClient(app)

  private val getEndpoints = Seq(
    "movie detail"     -> "/api/v1/movie/movie/tt0416320",
    "genres"           -> "/api/v1/movie/genres",
    "movies by genre"  -> "/api/v1/movie/genre/1",
    "movies by title"  -> "/api/v1/movie/title/A",
    "star detail"      -> "/api/v1/movie/star/nm0000008",
    "full-text search" -> "/api/v1/movie/fulltext?q=match",
    "autocomplete"     -> "/api/v1/movie/autocomplete?q=mat"
  )

  "When the database fails, the Movies API" must {
    getEndpoints.foreach { case (name, url) =>
      s"answer 500 for $name" in {
        status(api.get(url)) mustBe INTERNAL_SERVER_ERROR
      }
    }

    "answer 500 for the search" in {
      status(api.search(Json.obj("title" -> "Match"))) mustBe INTERNAL_SERVER_ERROR
    }

    "keep answering (not hang) when many requests arrive while the database is down" in {
      val results = Await.result(
        scala.concurrent.Future.sequence(Seq.fill(50)(api.get("/api/v1/movie/genres"))),
        30.seconds
      )
      results.map(_.header.status).distinct mustBe Seq(INTERNAL_SERVER_ERROR)
    }

    "still answer the requests that do not need the database" in {
      status(api.get("/api/v1/movie/fulltext")) mustBe BAD_REQUEST
      contentAsJson(api.get("/api/v1/movie/autocomplete?q=ma")) mustBe Json.arr()
    }
  }
}
