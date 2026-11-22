package integration

import java.sql.{Connection, DriverManager}
import models.UserModel
import org.jooq.SQLDialect
import org.jooq.impl.DSL
import org.scalatest.BeforeAndAfterAll
import org.scalatestplus.play.PlaySpec
import play.api.libs.json.Json
import play.api.test.Helpers._
import support._

/** Integration tests of the customer session on the real PostgreSQL database: login with a row of `customers`, then
  * authenticate and logout with the cookie, as the browser does. The database settings come from DB_URL, DB_USER and
  * DB_PASSWORD (backend/.env locally, workflow variables in CI).
  */
class UserSessionIntegrationSpec extends PlaySpec with BeforeAndAfterAll with SessionSteps {

  private var connection: Connection  = _
  private var fixture: SessionFixture = _

  override def beforeAll(): Unit = {
    val env = sys.env
    connection = DriverManager.getConnection(env("DB_URL"), env("DB_USER"), env("DB_PASSWORD"))
    val dsl = DSL.using(connection, SQLDialect.POSTGRES)
    fixture = new SessionFixture(users = new UserModel(dsl), dsl = dsl)
  }

  override def afterAll(): Unit = {
    if (fixture != null) fixture.stop()
    if (connection != null) connection.close()
  }

  "The customer session with the real database" must {
    "let a customer log in, be authenticated, log out and then be refused" in {
      val f = fixture
      import f.mat
      val client = f.client()
      val cookie = loginFor(client, Accounts.customer.email, Accounts.customerPassword)
      cookie.value must not include "490001"

      val before = authenticate(client, cookie)
      Answer.status(before) mustBe OK
      Answer.json(before) mustBe Json.obj("id" -> 490001, "email" -> "jbrown@ics185.edu")

      Answer.status(logout(client, cookie)) mustBe OK
      Answer.status(authenticate(client, cookie)) mustBe UNAUTHORIZED
    }

    "keep two real customers apart" in {
      val f = fixture
      import f.mat
      val client = f.client()
      val brown  = loginFor(client, Accounts.customer.email, Accounts.customerPassword)
      val black  = loginFor(client, SecondCustomer.user.email, SecondCustomer.password)
      (Answer.json(authenticate(client, brown)) \ "id").as[Int] mustBe 490001
      (Answer.json(authenticate(client, black)) \ "id").as[Int] mustBe 490002
      logout(client, brown)
      Answer.status(authenticate(client, black)) mustBe OK
    }

    "refuse a request with no cookie or a forged one" in {
      val f = fixture
      import f.mat
      val client = f.client()
      Answer.status(authenticate(client)) mustBe UNAUTHORIZED
      Answer.status(authenticate(client, customerCookie("490001"))) mustBe UNAUTHORIZED
    }
  }
}
