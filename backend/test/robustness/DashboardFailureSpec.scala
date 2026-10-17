package robustness

import java.sql.{Connection, DriverManager}
import models.{Employee, EmployeeModel}
import org.apache.pekko.stream.Materializer
import org.scalatest.BeforeAndAfterAll
import org.scalatestplus.play.PlaySpec
import play.api.Application
import play.api.inject.bind
import play.api.libs.json.{JsValue, Json}
import play.api.mvc.Result
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.Await
import scala.concurrent.duration._
import support._

/** Robustness of the Dashboard API (every endpoint under /api/v1/dashboard):
  *   - the database is down (jOOQ MockConnection that throws): every endpoint answers a controlled 500 JSON error
  *     without stack trace or credentials
  *   - the database fails in the middle of addMovie or importXml (real PostgreSQL, the INSERT into stars_in_movies
  *     fails as if the connection was lost): 500, and the transaction is rolled back, so no movie, star or genre of the
  *     request is left in the database
  *   - broken requests: malformed JSON, oversized body, no Content-Type, an import that is not multipart
  *   - a tampered, forged or expired employee session cookie is refused by every protected endpoint
  *
  * The real-database tests use DB_URL, DB_USER and DB_PASSWORD and only write rows starting with "P3R", which are
  * deleted afterwards. Until Phase 4 the endpoints answer 501, so the tests fail with "employee login must answer 200
  * ..., got 501" or "expected 500 with a JSON error, got 501". Malformed JSON, oversized bodies and a non-multipart
  * import are already refused by Play's body parsers, so those checks can pass in Phase 3.
  */
class DashboardFailureSpec extends PlaySpec with BeforeAndAfterAll with AuthSteps with FailureChecks {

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

  /** Every protected endpoint, called by a browser. */
  private val protectedCalls: Seq[(String, ApiClient => Result)] = Seq(
    "GET /api/v1/dashboard/authenticate" -> (_.request(GET, dashAuthenticate)),
    "POST /api/v1/dashboard/star"        -> (_.requestJson(POST, dashStar, star)),
    "GET /api/v1/dashboard/metadata"     -> (_.request(GET, dashMetadata)),
    "POST /api/v1/dashboard/movie"       -> (_.requestJson(POST, dashMovie, movie)),
    "POST /api/v1/dashboard/import" -> (b =>
      b.send(FakeRequest(POST, dashImport).withMultipartFormDataBody(XmlFixtures.validFormWithPrefix("P3R")))
    )
  )

  private def run[T](app: Application)(test: (Application, Materializer) => T): T =
    try test(app, app.materializer)
    finally Await.result(app.stop(), 30.seconds)

  /** The app on a database that is down, except that the employee can still log in (so the other endpoints are reached
    * with a valid session).
    */
  private def downExceptLogin: Application = {
    val employees = new EmployeeModel(TestApp.failingDsl) {
      override def authenticate(email: String, password: String): Option[Employee] =
        if (email == Accounts.employee.email && password == Accounts.employeePassword) Some(Accounts.employee)
        else None
    }
    TestApp.build(TestApp.failingDsl, bind[EmployeeModel].toInstance(employees))
  }

  "POST /api/v1/dashboard/login when the database is down" must {
    "answer 500 with a JSON error and no internal details" in run(TestApp.build(TestApp.failingDsl)) { (app, m) =>
      implicit val mat: Materializer = m
      mustBeControlledError(
        new ApiClient(app).requestJson(POST, dashLogin, credentials(Accounts.employee.email, Accounts.employeePassword))
      )
    }
  }

  "POST star, GET metadata, POST movie, POST import when the database is down" must {
    "each answer 500 with a JSON error and no internal details" in run(downExceptLogin) { (app, m) =>
      implicit val mat: Materializer = m
      val browser                    = new ApiClient(app)
      loginAsEmployee(browser)
      protectedCalls.tail.foreach { case (name, call) =>
        withClue(s"$name: ") {
          mustBeControlledError(call(browser))
        }
      }
    }
  }

  "POST /api/v1/dashboard/movie when the database fails in the middle" must {
    "answer 500 and roll back: no movie, star or genre of the request is left" in {
      val (dsl, triggered) = DashboardDb.failingOn(connection)(DashboardDb.isStarLinkInsert)
      run(TestApp.build(dsl)) { (app, m) =>
        implicit val mat: Materializer = m
        val browser                    = new ApiClient(app)
        loginAsEmployee(browser)
        try {
          mustBeControlledError(browser.requestJson(POST, dashMovie, movie))
          withClue("the simulated failure must have happened (the movie is linked to its star in stars_in_movies): ") {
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
      val (dsl, triggered) = DashboardDb.failingOn(connection)(DashboardDb.isStarLinkInsert)
      run(TestApp.build(dsl)) { (app, m) =>
        implicit val mat: Materializer = m
        val browser                    = new ApiClient(app)
        loginAsEmployee(browser)
        try {
          val result =
            browser.send(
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
    def withEmployee[T](test: (UserDashboardFixture, ApiClient) => T): T =
      UserDashboardFixture.run(new UserDashboardFixture()) { f =>
        val b = f.client()
        loginAsEmployee(b)
        test(f, b)
      }

    "answer 400 for malformed JSON on POST star and POST movie, without internal details" in withEmployee { (f, b) =>
      import f.mat
      Seq(dashStar, dashMovie).foreach { url =>
        val result = b.send(FakeRequest(POST, url).withHeaders(CONTENT_TYPE -> JSON).withBody("{\"name\": "))
        withClue(s"$url: ") {
          Answer.status(result) mustBe BAD_REQUEST
          mustNotLeak(result)
        }
      }
      f.employees.dataCalls mustBe empty
    }

    "refuse an oversized body (2 MB) on POST movie with 413 or 400" in withEmployee { (f, b) =>
      import f.mat
      val result = b.requestJson(POST, dashMovie, movie ++ Json.obj("title" -> ("a" * 2000000)))
      Seq(REQUEST_ENTITY_TOO_LARGE, BAD_REQUEST) must contain(Answer.status(result))
      mustNotLeak(result)
      f.employees.dataCalls mustBe empty
    }

    "answer 400 'Star name is required' for POST star without a Content-Type header" in withEmployee { (f, b) =>
      import f.mat
      val result = b.send(FakeRequest(POST, dashStar).withBody("name=P3R Star"))
      withClue(s"a body without Content-Type has no readable fields, got ${Answer.describe(result)}: ") {
        Answer.status(result) mustBe BAD_REQUEST
        Answer.json(result) mustBe Json.obj("error" -> "Star name is required")
      }
    }

    "refuse an import that is not multipart with a 4xx status, not a 5xx" in withEmployee { (f, b) =>
      import f.mat
      val result = b.requestJson(POST, dashImport, Json.obj("mains" -> "<movies/>"): JsValue)
      Answer.status(result) must (be >= 400 and be < 500)
      mustNotLeak(result)
      f.imports.insertedMovieIds mustBe empty
    }
  }

  "Dashboard endpoints with a bad session cookie" must {
    "refuse a tampered employee session cookie on every protected endpoint" in
      UserDashboardFixture.run(new UserDashboardFixture()) { f =>
        import f.mat
        val browser = f.client()
        loginAsEmployee(browser)
        val bad = tampered(browser.cookies)
        protectedCalls.foreach { case (name, call) =>
          browser.setCookies(bad)
          withClue(s"$name with a tampered cookie: ") {
            Answer.status(call(browser)) mustBe UNAUTHORIZED
          }
        }
        f.employees.dataCalls mustBe empty
        f.imports.calls mustBe empty
      }

    "refuse a forged employee session cookie on every protected endpoint" in
      UserDashboardFixture.run(new UserDashboardFixture()) { f =>
        import f.mat
        val browser = f.client()
        loginAsEmployee(browser)
        val bad = forged(browser.cookies)
        protectedCalls.foreach { case (name, call) =>
          browser.setCookies(bad)
          withClue(s"$name with a forged cookie: ") {
            Answer.status(call(browser)) mustBe UNAUTHORIZED
          }
        }
      }

    "refuse an expired employee session (session lifetime set to 2 seconds)" in
      UserDashboardFixture.run(new UserDashboardFixture(config = Map("play.http.session.maxAge" -> "2 seconds"))) { f =>
        import f.mat
        val browser = f.client()
        loginAsEmployee(browser)
        Answer.status(browser.request(GET, dashAuthenticate)) mustBe OK
        Thread.sleep(3500)
        protectedCalls.foreach { case (name, call) =>
          withClue(s"$name with an expired session: ") {
            Answer.status(call(browser)) mustBe UNAUTHORIZED
          }
        }
      }
  }
}
