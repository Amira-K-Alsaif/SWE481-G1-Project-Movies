package controllers

import javax.inject._
import play.api.mvc._
import play.api.libs.json._
import models.{EmployeeModel, XmlImportModel}

/** Controller for employee dashboard actions: login, star/movie management, XML import. */
@Singleton
class DashboardController @Inject() (
  val controllerComponents: ControllerComponents,
  employeeModel: EmployeeModel,
  xmlImportModel: XmlImportModel
) extends BaseController {

  /** Employee login
    *
    * Logic:
    *   - Accepts email and password
    *   - Validates credentials against the database
    *
    * @request
    *   POST /api/v1/dashboard/login
    * @body
    *   { "email": "employee@example.com", "password": "123456" }
    * @return
    *   200 { "email": "employee@example.com", "fullname": "Jane Smith" } 401 { "error": "Invalid credentials" }
    */
  def login() = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
  }

  /** Employee logout
    *
    * Logic:
    *   - Ends the current employee's authenticated state
    *
    * @request
    *   POST /api/v1/dashboard/logout
    * @return
    *   200 { "success": true }
    */
  def logout() = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
  }

  /** Authenticate employee session
    *
    * Logic:
    *   - Checks whether the current request is authenticated as an employee
    *
    * @request
    *   GET /api/v1/dashboard/authenticate
    * @return
    *   200 { "email": "employee@example.com", "fullname": "Jane Smith" } 401 { "error": "Not authenticated" }
    */
  def authenticate() = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
  }

  /** Insert a new star
    *
    * Logic:
    *   - Accepts a star name and optional birth year
    *   - Inserts a new star
    *
    * @request
    *   POST /api/v1/dashboard/star
    * @body
    *   { "name": "John Doe", "birthYear": 1990 }
    * @return
    *   200 { "success": true, "id": "nm1234567", "message": "Star 'John Doe' added successfully" } 400 { "error": "Star
    *   name is required" }
    */
  def insertStar() = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
  }

  /** Get database metadata
    *
    * Logic:
    *   - Returns the database schema (table, column, type) grouped by table, for dashboard form generation
    *
    * @request
    *   GET /api/v1/dashboard/metadata
    * @return
    *   200 [ { "table": "movies", "columns": [ { "name": "id", "type": "character varying" }, ... ] }, ... ]
    */
  def getMetadata() = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
  }

  /** Add a new movie
    *
    * Logic:
    *   - Accepts a movie's core fields plus a single star name and genre name
    *   - Inserts the movie, creating the genre and/or star first if they don't already exist by name
    *
    * @request
    *   POST /api/v1/dashboard/movie
    * @body
    *   { "title": "Inception", "year": 2010, "director": "Christopher Nolan", "starName": "Leonardo DiCaprio",
    *   "genreName": "Sci-Fi" }
    * @return
    *   200 { "success": true, "id": "tt1375666", "message": "Movie 'Inception' added successfully" } 400 { "error":
    *   "All fields are required" }
    */
  def addMovie() = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
  }

  /** Bulk-import movies from XML
    *
    * Logic:
    *   - Accepts a multipart form with three XML files: mains, actors, casts
    *   - Parses and inserts movies, genres, and stars, skipping anything already in the database
    *
    * @request
    *   POST /api/v1/dashboard/import (multipart/form-data, fields: mains, actors, casts)
    * @return
    *   200 { "success": true, "moviesInserted": 42, "moviesSkipped": 3, "genresInserted": 5, "starsInserted": 30,
    *   "starsSkipped": 2, "errorCount": 1, "errors": [ "..." ] } 400 { "error": "Please upload all three files: mains,
    *   actors, casts" }
    */
  def importXml() = Action(parse.multipartFormData) { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
  }
}








/**package controllers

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
**/
