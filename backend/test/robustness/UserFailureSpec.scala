package robustness

import java.sql.SQLTimeoutException
import org.apache.pekko.stream.Materializer
import org.jooq.{DSLContext, SQLDialect}
import org.jooq.impl.DSL
import org.jooq.tools.jdbc.{MockConnection, MockDataProvider, MockExecuteContext, MockResult}
import org.scalatest.matchers.must.Matchers
import org.scalatestplus.play.PlaySpec
import play.api.Application
import play.api.libs.json.{JsString, Json}
import play.api.mvc.{Cookie, Result}
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.{Await, Future}
import scala.concurrent.duration._
import support._

/** Robustness of the User API (POST /api/v1/user/login, POST /api/v1/user/logout, GET /api/v1/user/authenticate):
  *   - the database is down or times out (jOOQ MockConnection that throws): login answers a controlled 500 JSON error
  *     without stack trace or credentials, and the app keeps answering
  *   - broken requests: malformed JSON, oversized body, no Content-Type
  *   - a tampered, forged or expired session cookie is refused
  *
  * Until Phase 4 the endpoints answer 501, so the tests fail with "expected 500 with a JSON error, got 501" or
  * "customer login must answer 200 ..., got 501". Malformed JSON and oversized bodies are already refused by Play's
  * body parser, so those checks can pass in Phase 3; they guard against a later change that would answer 500 instead.
  */
class UserFailureSpec extends PlaySpec with AuthSteps with FailureChecks {

  private def withDb[T](app: => Application)(test: (Application, Materializer) => T): T = {
    val a = app
    try test(a, a.materializer)
    finally Await.result(a.stop(), 30.seconds)
  }

  private def login(app: Application): Future[Result] =
    route(app, FakeRequest(POST, userLogin).withJsonBody(credentials("jbrown@ics185.edu", "keyboard"))).get

  "POST /api/v1/user/login when the database is down" must {
    "answer 500 with a JSON error and no internal details" in withDb(TestApp.build(TestApp.failingDsl)) { (app, m) =>
      implicit val mat: Materializer = m
      mustBeControlledError(Await.result(login(app), 30.seconds))
    }

    "answer 50 logins at the same time with 500 and keep running" in withDb(TestApp.build(TestApp.failingDsl)) {
      (app, m) =>
        implicit val mat: Materializer = m
        implicit val ec                = app.actorSystem.dispatcher
        val results                    = Await.result(Future.sequence((1 to 50).map(_ => login(app))), 60.seconds)
        results.map(_.header.status).distinct mustBe Seq(INTERNAL_SERVER_ERROR)
        results.foreach(mustNotLeak)
        val after = new ApiClient(app).request(POST, userLogout)
        withClue("the app must still answer after the failures: ") {
          Answer.status(after) must not be INTERNAL_SERVER_ERROR
        }
    }

    "answer 500 within 20 seconds when the database times out" in withDb(TestApp.build(slowDsl(3000))) { (app, m) =>
      implicit val mat: Materializer = m
      val start                      = System.nanoTime()
      mustBeControlledError(Await.result(login(app), 20.seconds))
      ((System.nanoTime() - start) / 1e9) must be < 20.0
    }
  }

  "POST /api/v1/user/logout and GET /api/v1/user/authenticate when the database is down" must {
    "still answer logout 200 and authenticate 401 (they need no database)" in
      withDb(TestApp.build(TestApp.failingDsl)) { (app, m) =>
        implicit val mat: Materializer = m
        val browser                    = new ApiClient(app)
        Answer.status(browser.request(POST, userLogout)) mustBe OK
        Answer.status(browser.request(GET, userAuthenticate)) mustBe UNAUTHORIZED
      }
  }

  "POST /api/v1/user/login with a broken request" must {
    "answer 400 for malformed JSON, without internal details" in UserDashboardFixture.run(new UserDashboardFixture()) {
      f =>
        import f.mat
        val result =
          f.client().send(FakeRequest(POST, userLogin).withHeaders(CONTENT_TYPE -> JSON).withBody("{\"email\": "))
        Answer.status(result) mustBe BAD_REQUEST
        mustNotLeak(result)
    }

    "refuse an oversized body (2 MB) with 413 or 400 and not crash" in UserDashboardFixture.run(
      new UserDashboardFixture()
    ) { f =>
      import f.mat
      val huge   = Json.obj("email" -> ("a" * 2000000), "password" -> "x")
      val result = f.client().requestJson(POST, userLogin, huge)
      Seq(REQUEST_ENTITY_TOO_LARGE, BAD_REQUEST) must contain(Answer.status(result))
      mustNotLeak(result)
    }

    "answer 401 'Invalid email or password' when there is no Content-Type header" in
      UserDashboardFixture.run(new UserDashboardFixture()) { f =>
        import f.mat
        val result =
          f.client().send(FakeRequest(POST, userLogin).withBody("email=jbrown@ics185.edu&password=keyboard"))
        withClue(s"a body without Content-Type has no readable fields, got ${Answer.describe(result)}: ") {
          Answer.status(result) mustBe UNAUTHORIZED
          Answer.json(result) mustBe Json.obj("success" -> false, "error" -> "Invalid email or password")
        }
      }
  }

  "GET /api/v1/user/authenticate with a bad session cookie" must {
    "answer 401 for a tampered session cookie" in UserDashboardFixture.run(new UserDashboardFixture()) { f =>
      import f.mat
      val browser = f.client()
      loginAsCustomer(browser)
      browser.setCookies(tampered(browser.cookies))
      val result = browser.request(GET, userAuthenticate)
      Answer.status(result) mustBe UNAUTHORIZED
      Answer.json(result) mustBe notAuthenticatedUser
    }

    "answer 401 for a forged session cookie" in UserDashboardFixture.run(new UserDashboardFixture()) { f =>
      import f.mat
      val browser = f.client()
      loginAsCustomer(browser)
      browser.setCookies(forged(browser.cookies))
      Answer.status(browser.request(GET, userAuthenticate)) mustBe UNAUTHORIZED
    }

    "answer 401 for an expired session (session lifetime set to 2 seconds)" in
      UserDashboardFixture.run(new UserDashboardFixture(config = Map("play.http.session.maxAge" -> "2 seconds"))) { f =>
        import f.mat
        val browser = f.client()
        loginAsCustomer(browser)
        Answer.status(browser.request(GET, userAuthenticate)) mustBe OK
        Thread.sleep(3500)
        Answer.status(browser.request(GET, userAuthenticate)) mustBe UNAUTHORIZED
      }
  }
}

/** Checks shared by UserFailureSpec and DashboardFailureSpec (same package). */
trait FailureChecks extends Matchers {

  /** A database that hangs for `delayMillis` and then times out (as if PostgreSQL did not answer). */
  def slowDsl(delayMillis: Long): DSLContext = DSL.using(
    new MockConnection(new MockDataProvider {
      override def execute(ctx: MockExecuteContext): Array[MockResult] = {
        Thread.sleep(delayMillis)
        throw new SQLTimeoutException("simulated DB failure: query timed out")
      }
    }),
    SQLDialect.POSTGRES
  )

  /** Checks a controlled server error: 500, a JSON body with an "error" text, and nothing internal in it (no exception
    * name, stack trace, SQL message, JDBC URL or database password).
    */
  def mustBeControlledError(result: Result)(implicit mat: Materializer): Unit = {
    withClue(s"expected 500 with a JSON error, got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe 500
      (Answer.json(result) \ "error").toOption.collect { case JsString(text) => text } must not be empty
    }
    mustNotLeak(result)
  }

  /** Checks that the body shows nothing internal. */
  def mustNotLeak(result: Result)(implicit mat: Materializer): Unit = {
    val body      = Answer.body(result)
    val secrets   = Seq("DB_PASSWORD", "DB_URL").flatMap(sys.env.get).filter(_.length >= 4)
    val internals = Seq("Exception", "simulated", "\tat ", "at models.", "at controllers.", "jdbc:", "org.jooq", "SQL")
    (internals ++ secrets).foreach { text =>
      withClue(s"the answer must not show '$text' (internal detail or credential): ") {
        body must not include text
      }
    }
  }

  /** The same cookies with their values changed (one character flipped in the middle). */
  def tampered(cookies: Seq[Cookie]): Seq[Cookie] = cookies.map { c =>
    val i       = c.value.length / 2
    val flipped = if (c.value.isEmpty) "x" else c.value.updated(i, if (c.value(i) == 'A') 'B' else 'A')
    c.copy(value = flipped)
  }

  /** The same cookie names with made-up values. */
  def forged(cookies: Seq[Cookie]): Seq[Cookie] = cookies.map(_.copy(value = "forged-session-value"))
}
