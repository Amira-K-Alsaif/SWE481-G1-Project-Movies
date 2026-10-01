package controllers

import javax.inject._
import play.api.mvc._
import play.api.libs.json.Json
import models.{EmployeeModel, MovieModel, StarModel}

@Singleton
class DashboardController @Inject() (
    cc: ControllerComponents,
    employeeModel: EmployeeModel,
    starModel: StarModel,
    movieModel: MovieModel
) extends AbstractController(cc) {

  /** Show database metadata (Employee dashboard).
    *
    * Logic:
    *   - Checks that an employee is logged in
    *   - Reads every table in the database with its columns and their types
    *   - Returns 403 if the logged-in user is a customer, not an employee
    *
    * @request
    *   GET /api/v1/dashboard/metadata
    *
    * @return
    *   200 OK [ { "table": "movies", "columns": [ { "name": "id", "type": "varchar(10)" }, {
    *   "name": "title", "type": "varchar(100)" } ] } ]
    *
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    * @return
    *   403 Forbidden { "success": false, "error": "Only employees can access the dashboard" }
    */
  def metadata = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }

  /** Add new star (Employee dashboard).
    *
    * Logic:
    *   - Checks that an employee is logged in
    *   - Validates that name is present (birthYear is optional)
    *   - Generates a new star id and inserts the star
    *   - Returns 403 if the logged-in user is a customer, not an employee
    *
    * @request
    *   POST /api/v1/dashboard/stars
    * @body
    *   { "name": "New Star", "birthYear": 1990 } (birthYear optional)
    *
    * @return
    *   201 Created { "id": "nm9999001", "name": "New Star", "birthYear": 1990 }
    *
    * @return
    *   400 Bad Request { "success": false, "error": "Star name is required" }
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    * @return
    *   403 Forbidden { "success": false, "error": "Only employees can access the dashboard" }
    */
  def addStar = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }

  /** Add new movie (Employee dashboard).
    *
    * Logic:
    *   - Checks that an employee is logged in
    *   - Validates that title, year, director, starName and genreName are present
    *   - Calls the add_movie stored procedure with one star and one genre
    *   - If the star or genre already exists it is linked, otherwise it is created
    *   - A movie is identified by (title, year, director): returns 409 if it already exists
    *   - Returns 403 if the logged-in user is a customer, not an employee
    *
    * @request
    *   POST /api/v1/dashboard/movies
    * @body
    *   { "title": "New Movie", "year": 2026, "director": "Some Director", "starName": "New Star",
    *   "genreName": "Drama" }
    *
    * @return
    *   201 Created { "movieId": "tt9999001", "starId": "nm9999001", "genreId": 8, "messages":
    *   ["Star created", "Genre found and linked"] }
    *
    * @return
    *   400 Bad Request { "success": false, "error": "All movie fields are required" }
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    * @return
    *   403 Forbidden { "success": false, "error": "Only employees can access the dashboard" }
    * @return
    *   409 Conflict { "success": false, "error": "Movie already exists" }
    */
  def addMovie = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }
}
