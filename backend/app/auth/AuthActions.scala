package auth

import auth.AuthActions.{Forbidden, NotAuthenticated, refuse}
import javax.inject.{Inject, Singleton}
import play.api.libs.json.Json
import play.api.mvc._
import scala.concurrent.{ExecutionContext, Future}

/** A request made with a live customer session. */
class CustomerRequest[A](val customer: CustomerPrincipal, request: Request[A]) extends WrappedRequest[A](request) {
  def customerId: Int = customer.id
}

/** A request made with a live employee session. */
class EmployeeRequest[A](val employee: EmployeePrincipal, request: Request[A]) extends WrappedRequest[A](request)

/** Runs the action only for a logged-in customer; otherwise answers 401 { "error": "Not authenticated" }.
  *
  * {{{
  * def checkout() = customerAction { implicit request => ... request.customerId ... }
  * }}}
  */
@Singleton
class CustomerAction @Inject() (sessions: Sessions, val parser: BodyParsers.Default)(implicit
  val executionContext: ExecutionContext
) extends ActionBuilder[CustomerRequest, AnyContent] {

  override def invokeBlock[A](request: Request[A], block: CustomerRequest[A] => Future[Result]): Future[Result] =
    sessions.customer(request) match {
      case Some(customer) => block(new CustomerRequest(customer, request))
      case None           => Future.successful(refuse(request, NotAuthenticated))
    }
}

/** Runs the action only for a logged-in employee. Answers 403 { "error": "Forbidden" } when only a customer session is
  * sent, and 401 { "error": "Not authenticated" } when there is no session at all.
  *
  * {{{
  * def importXml() = employeeAction(parse.multipartFormData) { implicit request => ... request.employee.email ... }
  * }}}
  */
@Singleton
class EmployeeAction @Inject() (sessions: Sessions, val parser: BodyParsers.Default)(implicit
  val executionContext: ExecutionContext
) extends ActionBuilder[EmployeeRequest, AnyContent] {

  override def invokeBlock[A](request: Request[A], block: EmployeeRequest[A] => Future[Result]): Future[Result] =
    sessions.employee(request) match {
      case Some(employee)                               => block(new EmployeeRequest(employee, request))
      case None if sessions.customer(request).isDefined => Future.successful(refuse(request, Forbidden))
      case None                                         => Future.successful(refuse(request, NotAuthenticated))
    }
}

object AuthActions {
  val NotAuthenticated: Result = Results.Unauthorized(Json.obj("error" -> "Not authenticated"))
  val Forbidden: Result        = Results.Forbidden(Json.obj("error" -> "Forbidden"))

  /** Writes the refused request to the audit log and gives back `result`. */
  def refuse(request: RequestHeader, result: Result): Result = {
    AuditLog.accessRefused(request, result.header.status)
    result
  }
}
