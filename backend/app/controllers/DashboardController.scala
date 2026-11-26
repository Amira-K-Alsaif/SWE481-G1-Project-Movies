package controllers

import java.nio.file.Path
import javax.inject._
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.jooq.{Configuration, DSLContext}
import org.jooq.impl.{DSL, SQLDataType}
import org.w3c.dom.{Document, Element}
import org.xml.sax.helpers.DefaultHandler
import play.api.Logger
import play.api.mvc._
import play.api.libs.json._
import auth.{AuditLog, AuthActions, EmployeeAction, Sessions}
import models.{EmployeeModel, MovieAlreadyExistsException, XmlImportModel}
import scala.collection.mutable
import scala.util.Try
import scala.util.control.NonFatal

/** Controller for employee dashboard actions: login, star/movie management, XML import. */
@Singleton
class DashboardController @Inject() (
  val controllerComponents: ControllerComponents,
  employeeModel: EmployeeModel,
  xmlImportModel: XmlImportModel,
  dsl: DSLContext,
  sessions: Sessions,
  employeeAction: EmployeeAction
) extends BaseController {

  /** Employee login
    *
    * Logic:
    *   - Accepts email and password
    *   - Validates credentials against the database
    *   - On success starts an employee session (cookie `fabflix_employee_sid`); a refused login is written to the audit
    *     log and sets no cookie
    *
    * @request
    *   POST /api/v1/dashboard/login
    * @body
    *   { "email": "employee@example.com", "password": "123456" }
    * @return
    *   200 { "email": "employee@example.com", "fullname": "Jane Smith" } 401 { "error": "Invalid credentials" }
    */
  def login() = Action { implicit request =>
    val invalidCredentials = Unauthorized(Json.obj("error" -> "Invalid credentials"))
    safely("Employee login") {
      // The values are passed unchanged: the query binds them as parameters
      (textField("email"), textField("password")) match {
        case (Some(email), Some(password)) =>
          employeeModel
            .authenticate(email, password)
            .map(e => sessions.startEmployee(e.email)(Ok(Json.obj("email" -> e.email, "fullname" -> e.fullname))))
            .getOrElse {
              AuditLog.loginFailed("employee", email)
              invalidCredentials
            }
        case (email, _) =>
          AuditLog.loginFailed("employee", email.getOrElse("-"))
          invalidCredentials
      }
    }
  }

  /** Employee logout
    *
    * Logic:
    *   - Ends the employee session of the request on the server and expires its cookie (still 200 with no session). A
    *     customer session of the same browser is kept
    *
    * @request
    *   POST /api/v1/dashboard/logout
    * @return
    *   200 { "success": true }
    */
  def logout() = Action { implicit request =>
    sessions.endEmployee(Ok(Json.obj("success" -> true)))
  }

  /** Authenticate employee session
    *
    * Logic:
    *   - Checks whether the current request has a live employee session (a customer session is not enough)
    *   - Used by the frontend guard of the dashboard page
    *
    * @request
    *   GET /api/v1/dashboard/authenticate
    * @return
    *   200 { "email": "employee@example.com", "fullname": "Jane Smith" } 401 { "error": "Not authenticated" } 403 {
    *   "error": "Forbidden" } (customer session only)
    */
  def authenticate() = employeeAction { implicit request =>
    safely("Employee authenticate") {
      employeeModel
        .findByEmail(request.employee.email)
        .map(e => Ok(Json.obj("email" -> e.email, "fullname" -> e.fullname)))
        .getOrElse(AuthActions.NotAuthenticated)
    }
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
    *   name is required" } 401 { "error": "Not authenticated" } (no session) 403 { "error": "Forbidden" } (customer
    *   session only)
    */
  def insertStar() = employeeAction { implicit request =>
    (textField("name").map(_.trim), optionalField("birthYear")) match {
      case (None, _)                                => badRequest("Star name is required")
      case (Some(name), _) if name.length > MaxName => badRequest("Star name is too long")
      case (Some(name), birthYear) if birthYear.exists(year => wholeNumber(year, 1, currentYear).isEmpty) =>
        badRequest("Invalid birth year")
      case (Some(name), birthYear) =>
        safely("Insert star") {
          val id = employeeModel.insertStar(name, birthYear.flatMap(wholeNumber(_, 1, currentYear)))
          logger.info(s"Star added: id=$id employee=${AuditLog.sanitize(request.employee.email)}")
          Ok(Json.obj("success" -> true, "id" -> id, "message" -> s"Star '$name' added successfully"))
        }
    }
  }

  /** Get database metadata
    *
    * Logic:
    *   - Returns the database schema (table, column, type) grouped by table, for dashboard form generation
    *
    * @request
    *   GET /api/v1/dashboard/metadata
    * @return
    *   200 [ { "table": "movies", "columns": [ { "name": "id", "type": "character varying" }, ... ] }, ... ] 401 / 403
    *   without an employee session
    */
  def getMetadata() = employeeAction { implicit request =>
    safely("Metadata") {
      val rows = employeeModel.getMetadata()
      // One entry per table, in the order the rows come in, with its columns in their order
      val tables = rows.map(_("table")).distinct.map { table =>
        Json.obj(
          "table" -> table,
          "columns" -> rows
            .filter(_("table") == table)
            .map(row => Json.obj("name" -> row("column"), "type" -> row("type")))
        )
      }
      Ok(JsArray(tables))
    }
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
    *   "All fields are required" } 401 / 403 without an employee session
    */
  def addMovie() = employeeAction { implicit request =>
    val texts = Seq("title", "director", "starName", "genreName").map(field => textField(field).map(_.trim))
    (texts, optionalField("year")) match {
      case (Seq(Some(title), Some(director), Some(starName), Some(genreName)), Some(yearValue)) =>
        val tooLong = Seq(
          "Title"      -> (title, MaxName),
          "Director"   -> (director, MaxName),
          "Star name"  -> (starName, MaxName),
          "Genre name" -> (genreName, MaxGenre)
        ).collectFirst { case (label, (text, max)) if text.length > max => label }
        (wholeNumber(yearValue, 1, currentYear + 10), tooLong) match {
          case (None, _)        => badRequest("Invalid year")
          case (_, Some(label)) => badRequest(s"$label is too long")
          case (Some(year), None) =>
            safely("Add movie") {
              try {
                val id = employeeModel.addMovie(title, year, director, starName, genreName)
                logger.info(s"Movie added: id=$id employee=${AuditLog.sanitize(request.employee.email)}")
                Ok(Json.obj("success" -> true, "id" -> id, "message" -> s"Movie '$title' added successfully"))
              } catch {
                case _: MovieAlreadyExistsException =>
                  logger.warn("Movie not added, it already exists")
                  Conflict(Json.obj("error" -> "Movie already exists"))
              }
            }
        }
      case _ => badRequest("All fields are required")
    }
  }

  private val logger = Logger(getClass)

  /** Runs an action's work and turns any failure (for example the database being down) into a clean 500 answer. The
    * cause is only logged on the server, never sent to the client.
    */
  private def safely(action: String)(work: => Result): Result =
    try work
    catch {
      case NonFatal(error) =>
        logger.error(s"$action failed", error)
        InternalServerError(Json.obj("error" -> "Internal server error"))
    }

  /** The text of `field` in the JSON body, unchanged, or None when the body is not JSON or the field is missing, not a
    * string or blank.
    */
  private def textField(field: String)(implicit request: Request[AnyContent]): Option[String] =
    request.body.asJson.flatMap(json => (json \ field).asOpt[String]).filter(_.trim.nonEmpty)

  /** The value of `field` in the JSON body, or None when the body is not JSON or the field is missing or null. */
  private def optionalField(field: String)(implicit request: Request[AnyContent]): Option[JsValue] =
    request.body.asJson.flatMap(json => (json \ field).toOption).filterNot(_ == JsNull)

  /** The value as a whole number between `min` and `max`, or None when it is text, a fraction or out of range. */
  private def wholeNumber(value: JsValue, min: Int, max: Int): Option[Int] = value match {
    case JsNumber(n) if n.isValidInt && n.toInt >= min && n.toInt <= max => Some(n.toInt)
    case _                                                               => None
  }

  private def currentYear: Int = java.time.Year.now().getValue

  private def badRequest(error: String): Result = BadRequest(Json.obj("error" -> error))

  /** The longest text the database columns accept: stars.name, movies.title, movies.director and genres.name. */
  private val MaxName  = 100
  private val MaxGenre = 32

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
    *   actors, casts" } 401 / 403 without an employee session
    */
  def importXml() = employeeAction(parse.multipartFormData) { implicit request =>
    def file(name: String): Option[Path] = request.body.file(name).map(_.ref.path)

    (file("mains"), file("actors"), file("casts")) match {
      case (Some(m), Some(a), Some(c)) =>
        (parseXml(m), parseXml(a), parseXml(c)) match {
          case (Some(mains), Some(actors), Some(casts)) =>
            // One transaction: if anything fails in the middle, nothing from the files is kept
            Try(dsl.transactionResult { (config: Configuration) =>
              /** Waits for any employee write in progress, so the star IDs computed during the import cannot collide.
                */
              DSL
                .using(config)
                .select(
                  DSL.function(
                    "pg_advisory_xact_lock",
                    SQLDataType.OTHER,
                    DSL.value(Long.box(EmployeeModel.WriteLockKey))
                  )
                )
                .fetch()
              importFiles(mains, actors, casts)
            }).map { summary =>
              logger.info(s"XML import done: employee=${AuditLog.sanitize(request.employee.email)}")
              Ok(summary)
            }.getOrElse(InternalServerError(Json.obj("error" -> "The import failed, nothing was saved")))
          case _ => BadRequest(Json.obj("error" -> "Invalid XML file"))
        }
      case _ => BadRequest(Json.obj("error" -> "Please upload all three files: mains, actors, casts"))
    }
  }

  /** Parses an uploaded file, or None when it is not well-formed XML. External entities and external DTDs are never
    * loaded, so a file cannot make the server read local files (XXE).
    */
  private def parseXml(path: Path): Option[Document] = Try {
    val factory = DocumentBuilderFactory.newInstance()
    factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
    factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
    factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
    factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
    factory.setXIncludeAware(false)
    factory.setExpandEntityReferences(false)
    val builder = factory.newDocumentBuilder()
    builder.setErrorHandler(new DefaultHandler) // fail on bad XML without printing to the console
    builder.parse(path.toFile)
  }.toOption

  /** Every element with this tag inside `parent`. */
  private def elements(parent: Element, tag: String): Seq[Element] = {
    val nodes = parent.getElementsByTagName(tag)
    (0 until nodes.getLength).map(i => nodes.item(i).asInstanceOf[Element])
  }

  /** The trimmed text of the first `tag` inside `parent`, or None when it is missing or empty. */
  private def text(parent: Element, tag: String): Option[String] =
    elements(parent, tag).headOption.map(_.getTextContent.trim).filter(_.nonEmpty)

  /** Inserts the films (with their genres), then the actors, then the cast links, and returns the summary. Invalid
    * entries are skipped and listed in "errors" so they never reach the database.
    */
  private def importFiles(mains: Document, actors: Document, casts: Document): JsObject = {
    val errors    = mutable.ListBuffer.empty[String]
    val movieIds  = mutable.Set.empty[String] ++ xmlImportModel.loadExistingMovieIds()
    val genres    = xmlImportModel.loadExistingGenres()
    val stars     = xmlImportModel.loadExistingStars()
    var nextStar  = stars.values.collect { case id if id.matches("nm\\d+") => id.drop(2).toInt }.maxOption.getOrElse(0)
    var moviesIn  = 0
    var moviesOut = 0
    var genresIn  = 0
    var starsIn   = 0
    var starsOut  = 0

    for (group <- elements(mains.getDocumentElement, "directorfilms"); film <- elements(group, "film")) {
      val director = text(film, "dirn").orElse(text(group, "dirname"))
      (text(film, "fid"), text(film, "t"), text(film, "year")) match {
        case (None, title, _)                   => errors += s"Film '${title.getOrElse("?")}' has no id"
        case (Some(id), _, _) if id.length > 10 => errors += s"Film $id has an id longer than 10 characters"
        case (Some(id), None, _)                => errors += s"Film $id has no title"
        case (Some(id), Some(title), _) if title.length > 100 => errors += s"Film $id has a title too long"
        case (Some(id), _, year) if year.flatMap(_.toIntOption).isEmpty =>
          errors += s"Film $id has an invalid year '${year.getOrElse("")}'"
        case (Some(id), _, _) if director.forall(_.length > 100) => errors += s"Film $id has no valid director"
        case (Some(id), _, _) if movieIds.contains(id)           => moviesOut += 1
        case (Some(id), Some(title), Some(year)) =>
          xmlImportModel.insertMovie(id, title, year.toInt, director.get)
          movieIds += id
          moviesIn += 1
          for (name <- elements(film, "cat").map(_.getTextContent.trim).filter(_.nonEmpty).distinct)
            if (name.length > 32) errors += s"Genre '$name' of film $id is longer than 32 characters"
            else {
              val genreId = genres.getOrElseUpdate(name, { genresIn += 1; xmlImportModel.insertGenre(name) })
              xmlImportModel.linkGenreToMovie(genreId, id)
            }
        case _ => errors += "A film could not be read"
      }
    }

    for (actor <- elements(actors.getDocumentElement, "actor"))
      text(actor, "stagename") match {
        case None                               => errors += "An actor has no name"
        case Some(name) if name.length > 100    => errors += s"Actor '${name.take(30)}...' has a name too long"
        case Some(name) if stars.contains(name) => starsOut += 1
        case Some(name) =>
          val dob = text(actor, "dob")
          if (dob.exists(_.toIntOption.isEmpty)) errors += s"Actor '$name' has an invalid birth year '${dob.get}'"
          nextStar += 1
          val id = f"nm$nextStar%07d"
          xmlImportModel.insertStar(id, name, dob.flatMap(_.toIntOption))
          stars(name) = id
          starsIn += 1
      }

    for (cast <- elements(casts.getDocumentElement, "m"))
      (text(cast, "f"), text(cast, "a")) match {
        case (Some(movieId), Some(name)) if !movieIds.contains(movieId) =>
          errors += s"Cast of '$name' refers to an unknown film $movieId"
        case (Some(movieId), Some(name)) if !stars.contains(name) =>
          errors += s"Cast of film $movieId refers to an unknown actor '$name'"
        case (Some(movieId), Some(name)) => xmlImportModel.linkStarToMovie(stars(name), movieId)
        case _                           => errors += "A cast entry has no film id or no actor"
      }

    Json.obj(
      "success"        -> true,
      "moviesInserted" -> moviesIn,
      "moviesSkipped"  -> moviesOut,
      "genresInserted" -> genresIn,
      "starsInserted"  -> starsIn,
      "starsSkipped"   -> starsOut,
      "errorCount"     -> errors.size,
      "errors"         -> errors.take(100) // the real files can have thousands; the count stays exact
    )
  }
}
