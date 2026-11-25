package auth

import javax.inject.{Inject, Singleton}
import models.User
import play.api.Configuration
import play.api.mvc.{Cookie, RequestHeader, Result}

/** Starts, reads and ends the customer and employee sessions. This is the code the controllers share.
  *
  * Customers and employees have separate cookies (`fabflix_customer_sid` and `fabflix_employee_sid`), so the same
  * browser can be logged in on both sides and logging out of one does not end the other. A cookie only holds the opaque
  * session id; the store also checks the role, so an employee id sent in the customer cookie is refused.
  *
  * The cookies are HttpOnly, SameSite=Lax, path /, and Secure when `app.session.cookieSecure` is true
  * (SESSION_COOKIE_SECURE). They have no Max-Age: the expiry is checked on the server.
  */
@Singleton
class Sessions @Inject() (store: SessionStore, config: Configuration) {

  private val secure: Boolean = config.get[Boolean]("app.session.cookieSecure")

  /** Starts a new customer session and adds its cookie to `result`. Any customer session sent with the request ends
    * first, so a login always gets a new id.
    */
  def startCustomer(user: User)(result: Result)(implicit request: RequestHeader): Result = {
    AuditLog.loginSucceeded("customer", user.id.toString)
    start(Sessions.CustomerCookie, CustomerPrincipal(user.id, user.email), result)
  }

  /** Starts a new employee session and adds its cookie to `result`. */
  def startEmployee(email: String)(result: Result)(implicit request: RequestHeader): Result = {
    AuditLog.loginSucceeded("employee", email)
    start(Sessions.EmployeeCookie, EmployeePrincipal(email), result)
  }

  /** Ends the customer session of the request (if any) and expires its cookie. */
  def endCustomer(result: Result)(implicit request: RequestHeader): Result = {
    customer(request).foreach(c => AuditLog.logout("customer", c.id.toString))
    end(Sessions.CustomerCookie, result)
  }

  /** Ends the employee session of the request (if any) and expires its cookie. */
  def endEmployee(result: Result)(implicit request: RequestHeader): Result = {
    employee(request).foreach(e => AuditLog.logout("employee", e.email))
    end(Sessions.EmployeeCookie, result)
  }

  /** The customer of a live customer session, or None. */
  def customer(request: RequestHeader): Option[CustomerPrincipal] =
    lookup(request, Sessions.CustomerCookie).collect { case customer: CustomerPrincipal => customer }

  /** The employee of a live employee session, or None. */
  def employee(request: RequestHeader): Option[EmployeePrincipal] =
    lookup(request, Sessions.EmployeeCookie).collect { case employee: EmployeePrincipal => employee }

  /** The id of the logged-in customer, or None. */
  def customerId(request: RequestHeader): Option[Int] = customer(request).map(_.id)

  private def lookup(request: RequestHeader, cookieName: String): Option[Principal] =
    request.cookies.get(cookieName).map(_.value).filter(_.nonEmpty).flatMap(store.get)

  private def start(cookieName: String, principal: Principal, result: Result)(implicit
    request: RequestHeader
  ): Result = {
    request.cookies.get(cookieName).foreach(cookie => store.remove(cookie.value))
    result.withCookies(cookie(cookieName, store.create(principal), None))
  }

  private def end(cookieName: String, result: Result)(implicit request: RequestHeader): Result = {
    request.cookies.get(cookieName).foreach(cookie => store.remove(cookie.value))
    result.withCookies(cookie(cookieName, "", Some(Cookie.DiscardedMaxAge)))
  }

  private def cookie(name: String, value: String, maxAge: Option[Int]): Cookie =
    Cookie(
      name = name,
      value = value,
      maxAge = maxAge,
      path = "/",
      domain = None,
      secure = secure,
      httpOnly = true,
      sameSite = Some(Cookie.SameSite.Lax)
    )
}

object Sessions {
  val CustomerCookie: String = "fabflix_customer_sid"
  val EmployeeCookie: String = "fabflix_employee_sid"
}
