package integration

import java.sql.{Connection, DriverManager}
import org.jooq.SQLDialect
import org.jooq.impl.DSL
import org.scalatest.BeforeAndAfterAll
import org.scalatestplus.play.PlaySpec
import play.api.Application
import play.api.libs.json.Json
import play.api.test.Helpers._
import scala.concurrent.Await
import scala.concurrent.duration._
import support._

/** Integration tests of the User API with the real PostgreSQL database (Phase 3): route -> UserController -> UserModel
  * -> jOOQ -> PostgreSQL, with the customers of DB/data-loading.sql (490001 James Brown, jbrown@ics185.edu / keyboard).
  * The connection comes from DB_URL, DB_USER and DB_PASSWORD (backend/.env locally, workflow env in CI).
  *
  * Until Phase 4 the endpoints answer 501, so the tests fail with "customer login must answer 200 ..., got 501".
  */
class UserApiIntegrationSpec extends PlaySpec with BeforeAndAfterAll with AuthSteps {

  private var connection: Connection = _
  private var app: Application       = _

  override def beforeAll(): Unit = {
    val env = sys.env
    connection = DriverManager.getConnection(env("DB_URL"), env("DB_USER"), env("DB_PASSWORD"))
    app = TestApp.build(DSL.using(connection, SQLDialect.POSTGRES))
  }

  override def afterAll(): Unit = {
    if (app != null) Await.result(app.stop(), 30.seconds)
    if (connection != null) connection.close()
  }

  private def browser(): ApiClient = new ApiClient(app)
  private def customers(): Int     = DashboardDb.queryInt(connection, "SELECT COUNT(*) FROM customers")

  "POST /api/v1/user/login with the real database" must {
    "answer 200 with the customer read from the customers table" in {
      val b = browser()
      import b.mat
      Answer.json(loginAsCustomer(b)) mustBe Json.obj(
        "id"        -> 490001,
        "firstname" -> "James",
        "lastname"  -> "Brown",
        "email"     -> "jbrown@ics185.edu"
      )
    }

    "answer 401 for a wrong password and for an unknown email" in {
      val b = browser()
      import b.mat
      Answer.status(b.requestJson(POST, userLogin, credentials("jbrown@ics185.edu", "wrong"))) mustBe UNAUTHORIZED
      Answer.status(b.requestJson(POST, userLogin, credentials("nobody@example.com", "keyboard"))) mustBe UNAUTHORIZED
    }

    "not log in with the employee account (employees are not customers)" in {
      val b = browser()
      import b.mat
      Answer.status(b.requestJson(POST, userLogin, credentials("classta@email.edu", "classta"))) mustBe UNAUTHORIZED
    }

    "treat SQL injection as data: no login, and the customers table is unchanged" in {
      val b      = browser()
      val before = customers()
      import b.mat
      val attempts = Seq(
        credentials("' OR '1'='1' --", "anything"),
        credentials("jbrown@ics185.edu' --", "anything"),
        credentials("jbrown@ics185.edu", "' OR '1'='1"),
        credentials("x'; DROP TABLE customers; --", "x")
      )
      attempts.foreach { body =>
        val result = b.requestJson(POST, userLogin, body)
        withClue(s"$body must be refused with 401, got ${Answer.describe(result)}: ") {
          Answer.status(result) mustBe UNAUTHORIZED
        }
      }
      DashboardDb.tableExists(connection, "customers") mustBe true
      customers() mustBe before
    }
  }

  "GET /api/v1/user/authenticate with the real database" must {
    "answer 200 with the logged-in customer and never the password" in {
      val b = browser()
      import b.mat
      loginAsCustomer(b)
      val result = b.request(GET, userAuthenticate)
      Answer.status(result) mustBe OK
      (Answer.json(result) \ "id").as[Int] mustBe 490001
      (Answer.json(result) \ "email").as[String] mustBe "jbrown@ics185.edu"
      Answer.body(result) must not include "keyboard"
    }

    "answer 401 for an employee session" in {
      val b = browser()
      import b.mat
      loginAsEmployee(b)
      Answer.status(b.request(GET, userAuthenticate)) mustBe UNAUTHORIZED
    }
  }

  "POST /api/v1/user/logout with the real database" must {
    "end the session: login -> authenticate 200 -> logout -> authenticate 401" in {
      val b = browser()
      import b.mat
      loginAsCustomer(b)
      Answer.status(b.request(GET, userAuthenticate)) mustBe OK
      Answer.status(b.request(POST, userLogout)) mustBe OK
      Answer.status(b.request(GET, userAuthenticate)) mustBe UNAUTHORIZED
    }
  }
}
