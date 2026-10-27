package controllers

import javax.inject._
import play.api.mvc._
import play.api.libs.json._
import play.api.Logger
import models.UserModel
import scala.util.control.NonFatal

/** Controller for user account actions: login, logout, session check. */
@Singleton
class UserController @Inject() (
  val controllerComponents: ControllerComponents,
  userModel: UserModel
) extends BaseController {

  /** User login
    *
    * Logic:
    *   - Accepts email and password
    *   - Validates credentials against the database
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
              Ok(
                Json.obj(
                  "id"        -> user.id,
                  "firstname" -> user.firstname,
                  "lastname"  -> user.lastname,
                  "email"     -> user.email
                )
              )
            case None => invalidCredentials
          }
        case _ => invalidCredentials
      }
    catch {
      case NonFatal(error) =>
        logger.error("Login failed", error)
        InternalServerError(Json.obj("error" -> "Internal server error"))
    }
  }

  private val logger = Logger(getClass)

  private def invalidCredentials: Result =
    Unauthorized(Json.obj("success" -> false, "error" -> "Invalid email or password"))

  /** User logout
    *
    * Logic:
    *   - Ends the current user's authenticated state
    *
    * @request
    *   POST /api/v1/user/logout
    * @return
    *   200 { "success": true, "message": "Logged out successfully" }
    */
  def logout() = Action { implicit request =>
    // No server session yet (Phase 6), so there is nothing to end here
    Ok(Json.obj("success" -> true, "message" -> "Logged out successfully"))
  }

  /** Authenticate user session
    *
    * Logic:
    *   - Checks whether the current request is authenticated
    *   - Used on app startup to restore login state
    *
    * @request
    *   GET /api/v1/user/authenticate
    * @return
    *   200 { "id": 1, "email": "user@example.com" } 401 { "success": false, "error": "Not authenticated" }
    */
  def authenticate() = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
  }
}
