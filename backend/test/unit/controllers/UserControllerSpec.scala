package unit.controllers

import org.scalatestplus.play.PlaySpec
import play.api.libs.json._
import play.api.test.FakeRequest
import play.api.test.Helpers._
import support._

/** Unit tests of the User API: POST /api/v1/user/login, POST /api/v1/user/logout, GET /api/v1/user/authenticate.
  *
  * The requests go through the real router and UserController; UserModel and EmployeeModel are in-memory fakes, so no
  * database is needed. The session is followed like a browser does (support.ApiClient keeps the cookies the app sets),
  * so the tests do not depend on how the session is stored. Expected answers come from the UserController Scaladoc:
  *   - login: 200 { id, firstname, lastname, email } or 401 { "success": false, "error": "Invalid email or password" }
  *     (also for missing or empty fields)
  *   - logout: 200 { "success": true, "message": "Logged out successfully" }
  *   - authenticate: 200 { id, email } or 401 { "success": false, "error": "Not authenticated" }
  *
  * Until Phase 4 every endpoint answers 501 Not Implemented, so the tests fail with messages such as "customer login
  * must answer 200 and start a session, got 501: ...".
  */
class UserControllerSpec extends PlaySpec with AuthSteps {

  private val invalidCredentials = Json.obj("success" -> false, "error" -> "Invalid email or password")

  private def withApp[T](test: UserDashboardFixture => T): T =
    UserDashboardFixture.run(new UserDashboardFixture())(test)

  /** Checks that the login failed with 401 and that no session was started. */
  private def mustBeRejected(fixture: UserDashboardFixture, browser: ApiClient, result: play.api.mvc.Result): Unit = {
    import fixture.mat
    withClue(s"login must be refused with 401, got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe UNAUTHORIZED
      Answer.json(result) mustBe invalidCredentials
    }
    val check = browser.request(GET, userAuthenticate)
    withClue(s"a refused login must not start a session, authenticate answered ${Answer.describe(check)}: ") {
      Answer.status(check) mustBe UNAUTHORIZED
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

    "answer 401 'Invalid email or password' for a wrong password, without starting a session" in withApp { f =>
      val browser = f.client()
      mustBeRejected(f, browser, browser.requestJson(POST, userLogin, credentials(Accounts.customer.email, "wrong")))
    }

    "answer 401 'Invalid email or password' for an unknown email, without starting a session" in withApp { f =>
      val browser = f.client()
      mustBeRejected(f, browser, browser.requestJson(POST, userLogin, credentials("nobody@example.com", "keyboard")))
    }

    "answer 401 'Invalid email or password' when the email is missing" in withApp { f =>
      val browser = f.client()
      mustBeRejected(f, browser, browser.requestJson(POST, userLogin, Json.obj("password" -> "keyboard")))
    }

    "answer 401 'Invalid email or password' when the password is missing" in withApp { f =>
      val browser = f.client()
      mustBeRejected(f, browser, browser.requestJson(POST, userLogin, Json.obj("email" -> Accounts.customer.email)))
    }

    "answer 401 'Invalid email or password' when the email and password are empty" in withApp { f =>
      val browser = f.client()
      mustBeRejected(f, browser, browser.requestJson(POST, userLogin, credentials("", "")))
    }

    "answer 401 'Invalid email or password' for an empty JSON object" in withApp { f =>
      val browser = f.client()
      mustBeRejected(f, browser, browser.requestJson(POST, userLogin, Json.obj()))
    }

    "answer 401 'Invalid email or password' when there is no body at all" in withApp { f =>
      val browser = f.client()
      mustBeRejected(f, browser, browser.request(POST, userLogin))
    }

    "treat SQL-injection-like input as plain data: refuse it and pass it unchanged to the model" in withApp { f =>
      val browser   = f.client()
      val injection = "' OR '1'='1' --"
      mustBeRejected(f, browser, browser.requestJson(POST, userLogin, credentials(injection, injection)))
      f.users.calls.map(_.args) must contain(List(injection, injection))
    }

    "not log a customer in on the employee account (classta@email.edu)" in withApp { f =>
      val browser = f.client()
      mustBeRejected(
        f,
        browser,
        browser.requestJson(POST, userLogin, credentials(Accounts.employee.email, Accounts.employeePassword))
      )
    }
  }

  "POST /api/v1/user/logout" must {
    "answer 200 { success: true, message: 'Logged out successfully' } and end the session" in withApp { f =>
      import f.mat
      val browser = f.client()
      loginAsCustomer(browser)
      val result = browser.request(POST, userLogout)
      Answer.status(result) mustBe OK
      Answer.json(result) mustBe Json.obj("success" -> true, "message" -> "Logged out successfully")

      val after = browser.request(GET, userAuthenticate)
      withClue(s"after logout, authenticate must answer 401, got ${Answer.describe(after)}: ") {
        Answer.status(after) mustBe UNAUTHORIZED
        Answer.json(after) mustBe notAuthenticatedUser
      }
    }

    "answer 200 when nobody is logged in" in withApp { f =>
      import f.mat
      val result = f.client().request(POST, userLogout)
      Answer.status(result) mustBe OK
      Answer.json(result) mustBe Json.obj("success" -> true, "message" -> "Logged out successfully")
    }

    "only log out the browser that asked: another customer stays logged in" in withApp { f =>
      import f.mat
      val first  = f.client()
      val second = f.client()
      loginAsCustomer(first)
      loginAsCustomer(second, Accounts.customer2.email, Accounts.customer2Password)
      Answer.status(first.request(POST, userLogout)) mustBe OK

      val stillIn = second.request(GET, userAuthenticate)
      Answer.status(stillIn) mustBe OK
      (Answer.json(stillIn) \ "email").as[String] mustBe Accounts.customer2.email
    }
  }

  "GET /api/v1/user/authenticate" must {
    "answer 401 { success: false, error: 'Not authenticated' } without a session" in withApp { f =>
      import f.mat
      val result = f.client().request(GET, userAuthenticate)
      Answer.status(result) mustBe UNAUTHORIZED
      Answer.json(result) mustBe notAuthenticatedUser
    }

    "answer 200 with the id and email of the logged-in customer" in withApp { f =>
      import f.mat
      val browser = f.client()
      loginAsCustomer(browser)
      val result = browser.request(GET, userAuthenticate)
      Answer.status(result) mustBe OK
      val json = Answer.json(result)
      (json \ "id").as[Int] mustBe 490001
      (json \ "email").as[String] mustBe "jbrown@ics185.edu"
    }

    "never return the password" in withApp { f =>
      import f.mat
      val browser = f.client()
      loginAsCustomer(browser)
      val result = browser.request(GET, userAuthenticate)
      Answer.status(result) mustBe OK
      Answer.body(result) must not include "keyboard"
      Answer.body(result).toLowerCase must not include "password"
    }

    "keep two logged-in customers apart (no session mix-up)" in withApp { f =>
      import f.mat
      val james = f.client()
      val john  = f.client()
      loginAsCustomer(james)
      loginAsCustomer(john, Accounts.customer2.email, Accounts.customer2Password)
      (Answer.json(james.request(GET, userAuthenticate)) \ "email").as[String] mustBe Accounts.customer.email
      (Answer.json(john.request(GET, userAuthenticate)) \ "email").as[String] mustBe Accounts.customer2.email
    }

    "answer 401 for an employee session: a dashboard login is not a customer login" in withApp { f =>
      import f.mat
      val browser = f.client()
      loginAsEmployee(browser)
      val result = browser.request(GET, userAuthenticate)
      Answer.status(result) mustBe UNAUTHORIZED
      Answer.json(result) mustBe notAuthenticatedUser
    }

    "answer 401 for a request that carries an unknown cookie" in withApp { f =>
      import f.mat
      val result = f.client().send(FakeRequest(GET, userAuthenticate).withCookies(play.api.mvc.Cookie("x", "y")))
      Answer.status(result) mustBe UNAUTHORIZED
    }
  }
}
