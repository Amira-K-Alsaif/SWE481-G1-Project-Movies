package unit.controllers

import org.scalatestplus.play.PlaySpec
import play.api.libs.json._
import play.api.mvc.Result
import play.api.test.Helpers._
import support._

/** Unit tests for UserController: POST /api/v1/user/login and POST /api/v1/user/logout.
  *
  * The requests go through the real router with in-memory fake models, so no database is needed. Expected answers:
  *   - login: 200 with the customer, or 401 "Invalid email or password" (also for missing or empty fields)
  *   - logout: 200 "Logged out successfully"
  */
class UserControllerSpec extends PlaySpec with UserDashboardSteps {

  private val invalidCredentials = Json.obj("success" -> false, "error" -> "Invalid email or password")

  private def withApp[T](test: UserDashboardFixture => T): T =
    UserDashboardFixture.run(new UserDashboardFixture())(test)

  /** Checks that the login was refused with 401 "Invalid email or password". */
  private def mustBeRejected(fixture: UserDashboardFixture, result: Result): Unit = {
    import fixture.mat
    withClue(s"login must be refused with 401, got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe UNAUTHORIZED
      Answer.json(result) mustBe invalidCredentials
    }
  }

  "POST /api/v1/user/login" must {
    "answer 200 with the customer's id, first name, last name and email" in withApp { f =>
      import f.mat
      val result = loginAsCustomer(f.client())
      Answer.json(result) mustBe Json.obj(
        "id"        -> 490001,
        "firstname" -> "James",
        "lastname"  -> "Brown",
        "email"     -> "jbrown@ics185.edu"
      )
    }

    "look the customer up with exactly the email and password that were sent" in withApp { f =>
      loginAsCustomer(f.client())
      f.users.calls must contain(Call("findByCredentials", List("jbrown@ics185.edu", "keyboard")))
    }

    "never return the password" in withApp { f =>
      import f.mat
      val body = Answer.body(loginAsCustomer(f.client()))
      body must not include "keyboard"
      body.toLowerCase must not include "password"
    }

    "answer 401 'Invalid email or password' for invalid credentials" in withApp { f =>
      val client = f.client()
      eachCase(
        "wrong password" -> credentials(Accounts.customer.email, "wrong"),
        "unknown email"  -> credentials("nobody@example.com", "keyboard")
      )(body => mustBeRejected(f, client.requestJson(POST, userLogin, body)))
    }

    "answer 401 'Invalid email or password' for missing credentials" in withApp { f =>
      val client = f.client()
      eachCase[JsonClient => Result](
        "missing email"            -> (_.requestJson(POST, userLogin, Json.obj("password" -> "keyboard"))),
        "missing password"         -> (_.requestJson(POST, userLogin, Json.obj("email" -> Accounts.customer.email))),
        "empty email and password" -> (_.requestJson(POST, userLogin, credentials("", ""))),
        "empty JSON object"        -> (_.requestJson(POST, userLogin, Json.obj())),
        "no body at all"           -> (_.request(POST, userLogin))
      )(send => mustBeRejected(f, send(client)))
    }

    "treat SQL-injection-like input as plain data: refuse it and pass it unchanged to the model" in withApp { f =>
      val injection = "' OR '1'='1' --"
      mustBeRejected(f, f.client().requestJson(POST, userLogin, credentials(injection, injection)))
      f.users.calls.map(_.args) must contain(List(injection, injection))
    }

    "not log a customer in on the employee account (classta@email.edu)" in withApp { f =>
      mustBeRejected(
        f,
        f.client().requestJson(POST, userLogin, credentials(Accounts.employee.email, Accounts.employeePassword))
      )
    }
  }

  "POST /api/v1/user/logout" must {
    "answer 200 { success: true, message: 'Logged out successfully' }" in withApp { f =>
      import f.mat
      val result = f.client().request(POST, userLogout)
      Answer.status(result) mustBe OK
      Answer.json(result) mustBe Json.obj("success" -> true, "message" -> "Logged out successfully")
    }
  }
}
