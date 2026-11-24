package controllers

import javax.inject._
import play.api.mvc._
import play.api.libs.json._
import play.api.Logger
import auth.{AuditLog, Sessions}
import models.UserModel
import scala.util.control.NonFatal

/** Controller for user account actions: login, logout, session check. The customer session is kept on the server (see
  * auth.Sessions); the browser only gets an opaque session id in an HttpOnly cookie.
  */
@Singleton
class UserController @Inject() (
  val controllerComponents: ControllerComponents,
  userModel: UserModel,
  sessions: Sessions
) extends BaseController {

  /** User login
    *
    * Logic:
    *   - Accepts email and password
    *   - Validates credentials against the database
    *   - On success, starts a new customer session and sets its cookie
    *
    * @request
    *   POST /api/v1/user/login
    * @body
    *   { "email": "user@example.com", "password": "123456" }
    * @return
    *   200 { "id": 1, "firstname": "John", "lastname": "Doe", "email": "user@example.com" } 401 { "success": false,
    *   "error": "Invalid email or password" }
    */
  def login() = Action { implicit request =>
    val email    = request.body.asJson.flatMap(json => (json \ "email").asOpt[String]).filter(_.trim.nonEmpty)
    val password = request.body.asJson.flatMap(json => (json \ "password").asOpt[String]).filter(_.nonEmpty)
    try
      (email, password) match {
        // The values are passed unchanged: the query binds them as parameters
        case (Some(e), Some(p)) =>
          userModel.findByCredentials(e, p) match {
            case Some(user) =>
              sessions.startCustomer(user)(
                Ok(
                  Json.obj(
                    "id"        -> user.id,
                    "firstname" -> user.firstname,
                    "lastname"  -> user.lastname,
                    "email"     -> user.email
                  )
                )
              )
            case None => invalidCredentials(email)
          }
        case _ => invalidCredentials(email)
      }
    catch {
      case NonFatal(error) =>
        logger.error("Login failed", error)
        InternalServerError(Json.obj("error" -> "Internal server error"))
    }
  }

  private val logger = Logger(getClass)

  private def invalidCredentials(email: Option[String]): Result = {
    AuditLog.loginFailed("customer", email.getOrElse("-"))
    Unauthorized(Json.obj("success" -> false, "error" -> "Invalid email or password"))
  }

  /** User logout
    *
    * Logic:
    *   - Ends the current user's session on the server and expires its cookie
    *   - Answers 200 even when there is no session
    *
    * @request
    *   POST /api/v1/user/logout
    * @return
    *   200 { "success": true, "message": "Logged out successfully" }
    */
  def logout() = Action { implicit request =>
    sessions.endCustomer(Ok(Json.obj("success" -> true, "message" -> "Logged out successfully")))
  }

  /** Authenticate user session
    *
    * Logic:
    *   - Checks whether the current request has a live customer session (an employee session is not enough)
    *   - Used on app startup to restore login state
    *
    * @request
    *   GET /api/v1/user/authenticate
    * @return
    *   200 { "id": 1, "email": "user@example.com" } 401 { "success": false, "error": "Not authenticated" }
    */
  def authenticate() = Action { implicit request =>
    sessions.customer(request) match {
      case Some(customer) => Ok(Json.obj("id" -> customer.id, "email" -> customer.email))
      case None           => Unauthorized(Json.obj("success" -> false, "error" -> "Not authenticated"))
    }
  }
}
