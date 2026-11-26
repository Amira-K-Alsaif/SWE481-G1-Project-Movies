package support

import auth.{CustomerPrincipal, EmployeePrincipal, SessionStore, Sessions}
import play.api.Application
import play.api.mvc.Cookie

/** Session cookies for the tests that need a logged-in user. A session is made straight in the session store of the
  * running app, without a login request, as another controller would.
  */
object TestSession {

  /** The cookie of a new customer session. */
  def customer(app: Application, id: Int = Accounts.customer.id, email: String = Accounts.customer.email): Cookie =
    Cookie(Sessions.CustomerCookie, app.injector.instanceOf[SessionStore].create(CustomerPrincipal(id, email)))

  /** The cookie of a new employee session (the employee of DB/database-schema.sql by default). */
  def employee(app: Application, email: String = Accounts.employee.email): Cookie =
    Cookie(Sessions.EmployeeCookie, app.injector.instanceOf[SessionStore].create(EmployeePrincipal(email)))
}
