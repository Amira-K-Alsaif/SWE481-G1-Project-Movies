package controllers

import java.nio.file.Path
import javax.inject._
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.jooq.{Configuration, DSLContext}
import org.w3c.dom.{Document, Element}
import org.xml.sax.helpers.DefaultHandler
import play.api.mvc._
import play.api.libs.json._
import models.{EmployeeModel, XmlImportModel}
import scala.collection.mutable
import scala.util.Try

/** Controller for employee dashboard actions: login, star/movie management, XML import. */
@Singleton
class DashboardController @Inject() (
  val controllerComponents: ControllerComponents,
  employeeModel: EmployeeModel,
  xmlImportModel: XmlImportModel,
  dsl: DSLContext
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
    def file(name: String): Option[Path] = request.body.file(name).map(_.ref.path)

    (file("mains"), file("actors"), file("casts")) match {
      case (Some(m), Some(a), Some(c)) =>
        (parseXml(m), parseXml(a), parseXml(c)) match {
          case (Some(mains), Some(actors), Some(casts)) =>
            // One transaction: if anything fails in the middle, nothing from the files is kept
            Try(dsl.transactionResult((_: Configuration) => importFiles(mains, actors, casts)))
              .map(summary => Ok(summary))
              .getOrElse(InternalServerError(Json.obj("error" -> "The import failed, nothing was saved")))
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
