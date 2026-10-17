package support

import models.{EmployeeModel, UserModel, XmlImportModel}
import org.apache.pekko.stream.Materializer
import org.jooq.DSLContext
import org.scalatest.matchers.must.Matchers
import play.api.Application
import play.api.inject.bind
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.{JsObject, JsValue, Json}
import play.api.mvc.Result
import scala.concurrent.Await
import scala.concurrent.duration._

/** A Play app for the User and Dashboard tests: the real router and controllers, with in-memory models (no PostgreSQL).
  * `dsl` is the database seen by every other model (empty by default) and `config` is extra Play configuration (for
  * example a short session lifetime).
  */
class UserDashboardApp(
  val users: FakeUserModel = new FakeUserModel(),
  val employees: FakeEmployeeModel = new FakeEmployeeModel(),
  val imports: FakeXmlImportModel = new FakeXmlImportModel(),
  dsl: DSLContext = TestApp.emptyDsl,
  config: Map[String, Any] = Map.empty
) {
  val app: Application = new GuiceApplicationBuilder()
    .configure("play.modules.disabled" -> Seq("play.api.db.DBModule", "play.api.db.HikariCPModule"))
    .configure(config)
    .overrides(
      bind[DSLContext].toInstance(dsl),
      bind[UserModel].toInstance(users),
      bind[EmployeeModel].toInstance(employees),
      bind[XmlImportModel].toInstance(imports)
    )
    .build()

  implicit val mat: Materializer = app.materializer

  /** A new browser with no cookies. */
  def browser(): Browser = new Browser(app)

  def stop(): Unit = Await.result(app.stop(), 30.seconds)
}

object UserDashboardApp {

  /** Runs `test` with a fresh app and stops the app afterwards. */
  def run[T](fixture: => UserDashboardApp)(test: UserDashboardApp => T): T = {
    val f = fixture
    try test(f)
    finally f.stop()
  }
}

/** Steps shared by the User and Dashboard specs. Every step first checks that the step itself worked, with a message
  * that says which behavior is missing, so that a later assertion never passes or fails for the wrong reason.
  */
trait AuthSteps extends Matchers {

  val userLogin        = "/api/v1/user/login"
  val userLogout       = "/api/v1/user/logout"
  val userAuthenticate = "/api/v1/user/authenticate"
  val dashLogin        = "/api/v1/dashboard/login"
  val dashLogout       = "/api/v1/dashboard/logout"
  val dashAuthenticate = "/api/v1/dashboard/authenticate"
  val dashStar         = "/api/v1/dashboard/star"
  val dashMetadata     = "/api/v1/dashboard/metadata"
  val dashMovie        = "/api/v1/dashboard/movie"
  val dashImport       = "/api/v1/dashboard/import"

  val notAuthenticatedDashboard: JsObject = Json.obj("error" -> "Not authenticated")
  val notAuthenticatedUser: JsObject      = Json.obj("success" -> false, "error" -> "Not authenticated")

  def credentials(email: String, password: String): JsValue = Json.obj("email" -> email, "password" -> password)

  /** Logs `browser` in as a customer and checks that it worked and that a cookie was set. */
  def loginAsCustomer(
    browser: Browser,
    email: String = Accounts.customer.email,
    password: String = Accounts.customerPassword
  ): Result = {
    implicit val mat: Materializer = browser.mat
    val result                     = browser.postJson(userLogin, credentials(email, password))
    withClue(s"customer login must answer 200 and start a session, got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe 200
      browser.cookies must not be empty
    }
    result
  }

  /** Logs `browser` in as the employee and checks that it worked and that a cookie was set. */
  def loginAsEmployee(browser: Browser): Result = {
    implicit val mat: Materializer = browser.mat
    val result = browser.postJson(dashLogin, credentials(Accounts.employee.email, Accounts.employeePassword))
    withClue(s"employee login must answer 200 and start a session, got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe 200
      browser.cookies must not be empty
    }
    result
  }

  /** Checks that `call` answers 401 { "error": "Not authenticated" } with no session and with a customer session, and
    * that the EmployeeModel was never asked to read or write data.
    */
  def mustRequireEmployee(fixture: UserDashboardApp)(call: Browser => Result): Unit = {
    import fixture.mat
    val anonymous = call(fixture.browser())
    withClue(s"without a session the endpoint must answer 401, got ${Answer.describe(anonymous)}: ") {
      Answer.status(anonymous) mustBe 401
      Answer.json(anonymous) mustBe notAuthenticatedDashboard
    }

    val customer = fixture.browser()
    loginAsCustomer(customer)
    val asCustomer = call(customer)
    withClue(s"with a customer session the endpoint must answer 401, got ${Answer.describe(asCustomer)}: ") {
      Answer.status(asCustomer) mustBe 401
      Answer.json(asCustomer) mustBe notAuthenticatedDashboard
    }

    withClue("the EmployeeModel must not be used without an employee session: ") {
      fixture.employees.dataCalls mustBe empty
    }
    withClue("the XmlImportModel must not be used without an employee session: ") {
      fixture.imports.calls mustBe empty
    }
  }
}
