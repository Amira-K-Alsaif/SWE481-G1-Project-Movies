package support

import auth.{Principal, SessionStore, Sessions}
import models.{User, UserModel}
import org.apache.pekko.stream.Materializer
import org.jooq.DSLContext
import org.scalatest.matchers.must.Matchers
import play.api.Application
import play.api.inject.bind
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.{JsValue, Json}
import play.api.mvc.{Cookie, Result}
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.Await
import scala.concurrent.duration._

/** A second real customer of DB/data-loading.sql, used to check that two sessions never mix. */
object SecondCustomer {
  val user: User       = User(490002, "John", "Black", "jblack@ics185.edu")
  val password: String = "paper"
}

/** A Play app for the session tests: the real router and controllers, a fake or real UserModel, and an optional short
  * session idle timeout.
  */
class SessionFixture(
  users: UserModel = new FakeUserModel(
    FakeUserModel.default + ((SecondCustomer.user.email, SecondCustomer.password) -> SecondCustomer.user)
  ),
  dsl: DSLContext = TestApp.emptyDsl,
  idleTimeout: String = "30 minutes",
  cookieSecure: Boolean = false
) {
  // The cookie flag and the CORS origin are set here, so the tests do not depend on the HTTPS values of backend/.env
  val app: Application = new GuiceApplicationBuilder()
    .configure(
      "play.modules.disabled"            -> Seq("play.api.db.DBModule", "play.api.db.HikariCPModule"),
      "app.session.idleTimeout"          -> idleTimeout,
      "app.session.cookieSecure"         -> cookieSecure,
      "app.frontend.frontendurl"         -> "http://localhost:4200",
      "play.filters.cors.allowedOrigins" -> Seq("http://localhost:4200")
    )
    .overrides(bind[DSLContext].toInstance(dsl), bind[UserModel].toInstance(users))
    .build()

  implicit val mat: Materializer = app.materializer

  def client(): JsonClient = new JsonClient(app)

  def store: SessionStore = app.injector.instanceOf[SessionStore]

  /** Starts a session straight in the store, as another controller would, and returns its id. */
  def sessionFor(principal: Principal): String = store.create(principal)

  def stop(): Unit = Await.result(app.stop(), 30.seconds)
}

object SessionFixture {

  def run[T](fixture: => SessionFixture)(test: SessionFixture => T): T = {
    val f = fixture
    try test(f)
    finally f.stop()
  }
}

/** Requests and checks shared by the session specs. */
trait SessionSteps extends Matchers {

  val userAuthenticate = "/api/v1/user/authenticate"

  def customerCookie(id: String): Cookie = Cookie(Sessions.CustomerCookie, id)
  def employeeCookie(id: String): Cookie = Cookie(Sessions.EmployeeCookie, id)

  /** The customer session cookie set by a result. */
  def sessionCookieOf(result: Result): Cookie =
    withClue(s"the answer must set the ${Sessions.CustomerCookie} cookie: ") {
      result.newCookies.find(_.name == Sessions.CustomerCookie).getOrElse(fail("no session cookie was set"))
    }

  /** Logs in and returns the session cookie the backend set. */
  def loginFor(client: JsonClient, email: String, password: String)(implicit mat: Materializer): Cookie = {
    val result = client.send(FakeRequest(POST, "/api/v1/user/login").withJsonBody(credentialsJson(email, password)))
    withClue(s"login must answer 200, got ${Answer.describe(result)}: ")(Answer.status(result) mustBe OK)
    sessionCookieOf(result)
  }

  def authenticate(client: JsonClient, cookies: Cookie*): Result =
    client.send(FakeRequest(GET, userAuthenticate).withCookies(cookies: _*))

  def logout(client: JsonClient, cookies: Cookie*): Result =
    client.send(FakeRequest(POST, "/api/v1/user/logout").withCookies(cookies: _*))

  private def credentialsJson(email: String, password: String): JsValue =
    Json.obj("email" -> email, "password" -> password)
}
