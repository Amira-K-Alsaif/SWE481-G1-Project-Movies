package controllers

import javax.inject._
import play.api.mvc._
import play.api.libs.json.Json
import models.{CustomerModel, EmployeeModel}

@Singleton
class AuthController @Inject() (
    cc: ControllerComponents,
    customerModel: CustomerModel,
    employeeModel: EmployeeModel
) extends AbstractController(cc) {

  /** Customer login.
    *
    * Logic:
    *   - Finds the customer by email and checks the password
    *   - Returns the customer without the password
    *
    * @request
    *   POST /api/v1/auth/login { "email": "a@email.com", "password": "..." }
    *
    * @return
    *   200 OK { "id": 961, "firstName": "Ali", "lastName": "Saad", "email": "a@email.com" }
    * @return
    *   400 Bad Request { "success": false, "error": "Email and password are required" }
    * @return
    *   401 Unauthorized { "success": false, "error": "Invalid email or password" }
    */
  def login = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }

  /** Customer logout.
    *
    * @request
    *   POST /api/v1/auth/logout
    *
    * @return
    *   204 No Content
    */
  def logout = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }

  /** Employee login for the dashboard.
    *
    * Logic:
    *   - Finds the employee by email and checks the password
    *   - Returns the employee without the password
    *
    * @request
    *   POST /api/v1/dashboard/auth/login { "email": "employee@email.com", "password": "..." }
    *
    * @return
    *   200 OK { "email": "employee@email.com", "fullname": "Employee Name" }
    * @return
    *   400 Bad Request { "success": false, "error": "Email and password are required" }
    * @return
    *   401 Unauthorized { "success": false, "error": "Invalid email or password" }
    */
  def employeeLogin = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }

  /** Employee logout from the dashboard.
    *
    * @request
    *   POST /api/v1/dashboard/auth/logout
    *
    * @return
    *   204 No Content
    */
  def employeeLogout = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }
}
