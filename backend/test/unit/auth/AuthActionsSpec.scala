package unit.auth

import auth.{CustomerAction, CustomerPrincipal, EmployeeAction, EmployeePrincipal}
import org.scalatestplus.play.PlaySpec
import play.api.libs.json.Json
import play.api.mvc.{Cookie, Results}
import play.api.test.FakeRequest
import play.api.test.Helpers._
import support._

/** Unit tests of the shared CustomerAction and EmployeeAction:
  *   - CustomerAction: runs with a live customer session and gives its id; otherwise 401 { "error": "Not authenticated"
  *     }
  *   - EmployeeAction: runs with a live employee session; 403 { "error": "Forbidden" } with only a customer session;
  *     401 { "error": "Not authenticated" } with no session
  */
class AuthActionsSpec extends PlaySpec with SessionSteps {

  private val notAuthenticated = Json.obj("error" -> "Not authenticated")
  private val forbidden        = Json.obj("error" -> "Forbidden")
  private val customer         = CustomerPrincipal(490001, "jbrown@ics185.edu")
  private val employee         = EmployeePrincipal("classta@email.edu")

  private def withApp[T](test: SessionFixture => T): T = SessionFixture.run(new SessionFixture())(test)

  private def runCustomer(f: SessionFixture, cookies: Cookie*) = {
    import f.mat
    val action = f.app.injector.instanceOf[CustomerAction]
    call(action(request => Results.Ok(request.customerId.toString)), FakeRequest().withCookies(cookies: _*))
  }

  private def runEmployee(f: SessionFixture, cookies: Cookie*) = {
    import f.mat
    val action = f.app.injector.instanceOf[EmployeeAction]
    call(action(request => Results.Ok(request.employee.email)), FakeRequest().withCookies(cookies: _*))
  }

  "CustomerAction" must {
    "run the action and give the customer id for a live customer session" in withApp { f =>
      import f.mat
      val result = runCustomer(f, customerCookie(f.sessionFor(customer)))
      status(result) mustBe OK
      contentAsString(result) mustBe "490001"
    }

    "answer 401 'Not authenticated' with no cookie, an unknown id or an ended session" in withApp { f =>
      import f.mat
      val ended = f.sessionFor(customer)
      f.store.remove(ended)
      Seq(Nil, Seq(customerCookie("forged-session-id")), Seq(customerCookie(ended))).foreach { cookies =>
        val result = runCustomer(f, cookies: _*)
        status(result) mustBe UNAUTHORIZED
        contentAsJson(result) mustBe notAuthenticated
      }
    }

    "answer 401 for an employee session, in either cookie" in withApp { f =>
      import f.mat
      val id = f.sessionFor(employee)
      Seq(customerCookie(id), employeeCookie(id)).foreach { cookie =>
        status(runCustomer(f, cookie)) mustBe UNAUTHORIZED
      }
    }
  }

  "EmployeeAction" must {
    "run the action and give the employee for a live employee session" in withApp { f =>
      import f.mat
      val result = runEmployee(f, employeeCookie(f.sessionFor(employee)))
      status(result) mustBe OK
      contentAsString(result) mustBe "classta@email.edu"
    }

    "answer 401 'Not authenticated' with no session or an unknown id" in withApp { f =>
      import f.mat
      Seq(Nil, Seq(employeeCookie("forged-session-id"))).foreach { cookies =>
        val result = runEmployee(f, cookies: _*)
        status(result) mustBe UNAUTHORIZED
        contentAsJson(result) mustBe notAuthenticated
      }
    }

    "answer 403 'Forbidden' for a customer session" in withApp { f =>
      import f.mat
      val result = runEmployee(f, customerCookie(f.sessionFor(customer)))
      status(result) mustBe FORBIDDEN
      contentAsJson(result) mustBe forbidden
    }

    "answer 401 when a customer session id is put in the employee cookie" in withApp { f =>
      import f.mat
      status(runEmployee(f, employeeCookie(f.sessionFor(customer)))) mustBe UNAUTHORIZED
    }
  }
}
