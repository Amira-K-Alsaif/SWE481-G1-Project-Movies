package robustness

import java.sql.{Connection, DriverManager}
import org.apache.pekko.stream.Materializer
import org.scalatest.BeforeAndAfterAll
import org.scalatestplus.play.PlaySpec
import play.api.Application
import play.api.libs.json.{JsValue, Json}
import play.api.mvc.Result
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.Await
import scala.concurrent.duration._
import support._

/** Robustness of the Dashboard API:
  *   - the database is down (jOOQ MockConnection): every endpoint answers 500 with a JSON error and no internal details
  *   - the database fails in the middle of add movie or import (real PostgreSQL, the INSERT into stars_in_movies or the
  *     call to an add_movie stored procedure fails): 500, and nothing of the request is left in the database
  *   - broken requests: malformed JSON, a 2 MB body, no Content-Type, an import that is not multipart
  *
  * The real-database tests use DB_URL, DB_USER and DB_PASSWORD and write rows starting with "P3R", which are deleted
  * afterwards.
  */
class DashboardFailureSpec extends PlaySpec with BeforeAndAfterAll with UserDashboardSteps with FailureChecks {

  private var connection: Connection = _

  override def beforeAll(): Unit = {
    val env = sys.env
    connection = DriverManager.getConnection(env("DB_URL"), env("DB_USER"), env("DB_PASSWORD"))
    DashboardDb.cleanup(connection, "P3R")
  }

  override def afterAll(): Unit = if (connection != null) {
    DashboardDb.cleanup(connection, "P3R")
    connection.close()
  }

  private val star = Json.obj("name" -> "P3R Star", "birthYear" -> 1990)
  private val movie = Json.obj(
    "title"     -> "P3R Movie",
    "year"      -> 2010,
    "director"  -> "P3R Director",
    "starName"  -> "P3R Star",
    "genreName" -> "P3R Genre"
  )

  /** The authenticate, star, metadata, movie and import endpoints, each with a valid request. */
  private val endpointCalls: Seq[(String, JsonClient => Result)] = Seq(
    "GET /api/v1/dashboard/authenticate" -> (_.request(GET, dashAuth)),
    "POST /api/v1/dashboard/star"        -> (_.requestJson(POST, dashStar, star)),
    "GET /api/v1/dashboard/metadata"     -> (_.request(GET, dashMetadata)),
    "POST /api/v1/dashboard/movie"       -> (_.requestJson(POST, dashMovie, movie)),
    "POST /api/v1/dashboard/import" -> (c =>
      c.send(FakeRequest(POST, dashImport).withMultipartFormDataBody(XmlFixtures.validFormWithPrefix("P3R")))
    )
  )

  private def run[T](app: Application)(test: (Application, Materializer) => T): T =
    try test(app, app.materializer)
    finally Await.result(app.stop(), 30.seconds)

  "POST /api/v1/dashboard/login when the database is down" must {
    "answer 500 with a JSON error and no internal details" in run(TestApp.build(TestApp.failingDsl)) { (app, m) =>
      implicit val mat: Materializer = m
      mustBeControlledError(
        new JsonClient(app)
          .requestJson(POST, dashLogin, credentials(Accounts.employee.email, Accounts.employeePassword))
      )
    }
  }

  "GET authenticate, POST star, GET metadata, POST movie, POST import when the database is down" must {
    "each answer 500 with a JSON error and no internal details" in run(TestApp.build(TestApp.failingDsl)) { (app, m) =>
      implicit val mat: Materializer = m
      val client                     = JsonClient.asEmployee(app)
      endpointCalls.foreach { case (name, call) =>
        withClue(s"$name: ") {
          mustBeControlledError(call(client))
        }
      }
    }
  }

  "POST /api/v1/dashboard/movie when the database fails in the middle" must {
    "answer 500 and roll back: no movie, star or genre of the request is left" in {
      val (dsl, triggered) = DashboardDb.failingOn(connection)(DashboardDb.isStarLinkWrite)
      run(TestApp.build(dsl)) { (app, m) =>
        implicit val mat: Materializer = m
        try {
          mustBeControlledError(JsonClient.asEmployee(app).requestJson(POST, dashMovie, movie))
          withClue("the simulated failure must have happened (INSERT into stars_in_movies or a call to add_movie): ") {
            triggered.get must be >= 1
          }
          DashboardDb.queryInt(connection, "SELECT COUNT(*) FROM movies WHERE title LIKE 'P3R%'") mustBe 0
          DashboardDb.queryInt(connection, "SELECT COUNT(*) FROM stars WHERE name LIKE 'P3R%'") mustBe 0
          DashboardDb.queryInt(connection, "SELECT COUNT(*) FROM genres WHERE name LIKE 'P3R%'") mustBe 0
        } finally DashboardDb.cleanup(connection, "P3R")
      }
    }
  }

  "POST /api/v1/dashboard/import when the database fails in the middle" must {
    "answer 500 and roll back: no movie, star or genre of the files is left" in {
      val (dsl, triggered) = DashboardDb.failingOn(connection)(DashboardDb.isStarLinkWrite)
      run(TestApp.build(dsl)) { (app, m) =>
        implicit val mat: Materializer = m
        try {
          val result = JsonClient
            .asEmployee(app)
            .send(
              FakeRequest(POST, dashImport).withMultipartFormDataBody(XmlFixtures.validFormWithPrefix("P3R"))
            )
          mustBeControlledError(result)
          withClue("the simulated failure must have happened (casts are linked in stars_in_movies): ") {
            triggered.get must be >= 1
          }
          DashboardDb.queryInt(connection, "SELECT COUNT(*) FROM movies WHERE id LIKE 'P3R%'") mustBe 0
          DashboardDb.queryInt(connection, "SELECT COUNT(*) FROM stars WHERE name LIKE 'P3R%'") mustBe 0
          DashboardDb.queryInt(connection, "SELECT COUNT(*) FROM genres WHERE name LIKE 'P3R%'") mustBe 0
        } finally DashboardDb.cleanup(connection, "P3R")
      }
    }
  }

  "Dashboard endpoints with a broken request" must {
    def withClient[T](test: (UserDashboardFixture, JsonClient) => T): T =
      UserDashboardFixture.run(new UserDashboardFixture())(f => test(f, f.employeeClient()))

    "answer 400 for malformed JSON on POST star and POST movie, without internal details" in withClient { (f, c) =>
      import f.mat
      Seq(dashStar, dashMovie).foreach { url =>
        val result = c.send(FakeRequest(POST, url).withHeaders(CONTENT_TYPE -> JSON).withBody("{\"name\": "))
        withClue(s"$url: ") {
          Answer.status(result) mustBe BAD_REQUEST
          mustNotLeak(result)
        }
      }
      f.employees.dataCalls mustBe empty
    }

    "refuse an oversized body (2 MB) on POST movie with 413 or 400" in withClient { (f, c) =>
      import f.mat
      val result = c.requestJson(POST, dashMovie, movie ++ Json.obj("title" -> ("a" * 2000000)))
      Seq(REQUEST_ENTITY_TOO_LARGE, BAD_REQUEST) must contain(Answer.status(result))
      mustNotLeak(result)
      f.employees.dataCalls mustBe empty
    }

    "answer 400 'Star name is required' for POST star without a Content-Type header" in withClient { (f, c) =>
      import f.mat
      val result = c.send(FakeRequest(POST, dashStar).withBody("name=P3R Star"))
      withClue(s"a body without Content-Type has no readable fields, got ${Answer.describe(result)}: ") {
        Answer.status(result) mustBe BAD_REQUEST
        Answer.json(result) mustBe Json.obj("error" -> "Star name is required")
      }
    }

    "refuse an import that is not multipart with a 4xx status, not a 5xx" in withClient { (f, c) =>
      import f.mat
      val result = c.requestJson(POST, dashImport, Json.obj("mains" -> "<movies/>"): JsValue)
      Answer.status(result) must (be >= 400 and be < 500)
      mustNotLeak(result)
      f.imports.insertedMovieIds mustBe empty
    }
  }
}
