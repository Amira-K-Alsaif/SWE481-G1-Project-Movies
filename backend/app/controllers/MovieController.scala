package controllers

import auth.CustomerAction
import javax.inject._
import play.api.mvc._
import play.api.libs.json._
import models.GenreModel
import models.MovieDetail
import models.MovieModel
import models.RecommendationModel
import models.StarModel
import play.api.Logger
import scala.util.control.NonFatal

/** Controller for managing movies: search, details, genre, title, star info. Every endpoint needs a customer session:
  * without one it answers 401 { "error": "Not authenticated" } (see auth.CustomerAction).
  */
@Singleton
class MovieController @Inject() (
  val controllerComponents: ControllerComponents,
  customerAction: CustomerAction,
  genreModel: GenreModel,
  movieModel: MovieModel,
  starModel: StarModel,
  recommendationModel: RecommendationModel
) extends BaseController {

  private val logger = Logger(getClass)

  /** Runs an action's work and turns any failure (for example the database being down) into a clean 500 answer. */
  private def safely(work: => Result): Result =
    try work
    catch {
      case NonFatal(_) => InternalServerError(Json.obj("error" -> "Internal server error"))
    }

  /** Saves that the customer opened a movie, for the recommendations. A failure is only logged: the movie page must
    * open even when the history cannot be saved.
    */
  private def rememberView(customerId: Int, movieId: String): Unit =
    try recommendationModel.recordView(customerId, movieId)
    catch {
      case NonFatal(e) => logger.warn(s"Browsing history not saved: ${e.getClass.getSimpleName}")
    }

  /** A movie as the API returns it: its fields, rating, genres and stars. */
  private def movieJson(movie: MovieDetail): JsObject = Json.obj(
    "id"       -> movie.id,
    "title"    -> movie.title,
    "year"     -> movie.year,
    "director" -> movie.director,
    "rating"   -> movie.rating,
    "genres"   -> JsArray(movie.genres.map(g => Json.obj("id" -> g.id, "text" -> g.text))),
    "stars"    -> JsArray(movie.stars.map(s => Json.obj("starID" -> s.starID, "name" -> s.name)))
  )

  /** A page of movies with the total number of matches, as the list endpoints return them. */
  private def moviesPage(movies: List[MovieDetail], totalCount: Int): Result =
    Ok(Json.obj("movies" -> JsArray(movies.map(movieJson)), "totalCount" -> totalCount))

  /** A number from the query string, or a default when it is missing or not a number. */
  private def queryInt(name: String, default: Int)(implicit request: RequestHeader): Int =
    request.getQueryString(name).flatMap(_.toIntOption).getOrElse(default)

  /** A text from the query string, or a default when it is missing. */
  private def queryText(name: String, default: String)(implicit request: RequestHeader): String =
    request.getQueryString(name).getOrElse(default)

  /** Search for movies
    *
    * Logic:
    *   - Accepts search parameters: title, director, year, star, plus pagination/sorting
    *   - Returns a paginated list of movies matching the criteria, and the total match count
    *
    * @request
    *   POST /api/v1/movie/search
    * @body
    *   { "search": { "title": "Inception", "director": "Steven", "year": 2010, "star": "Leo", "page": 1, "pageSize":
    *   12, "sortBy": "title", "sortOrder": "asc" } }
    * @return
    *   200 { "movies": [ { "id": "tt1375666", "title": "Inception", "year": 2010, "director": "Christopher Nolan",
    *   "rating": 8.8, "genres": [ { "id": 19, "text": "Sci-Fi" }, { "id": 3, "text": "Adventure" } ], "stars": [ {
    *   "starID": "nm0000138", "name": "Leonardo DiCaprio" }, ... ] }, ... ], "totalCount": 42 }
    */
  def search() = customerAction { implicit request =>
    request.body.asJson.flatMap(json => (json \ "search").asOpt[JsObject]) match {
      case None => BadRequest(Json.obj("error" -> "Search criteria are required"))
      case Some(criteria) =>
        def text(name: String, default: String): String = (criteria \ name).asOpt[String].getOrElse(default)

        def number(name: String, default: Int): Int = (criteria \ name).asOpt[Int].getOrElse(default)

        safely {
          val title    = text("title", "")
          val year     = (criteria \ "year").asOpt[Int]
          val director = text("director", "")
          val star     = text("star", "")
          val movies = movieModel.search(
            title,
            year,
            director,
            star,
            number("page", 1),
            number("pageSize", 12),
            text("sortBy", "title"),
            text("sortOrder", "asc")
          )
          moviesPage(movies, movieModel.countSearch(title, year, director, star))
        }
    }
  }

  /** Get movie details
    *
    * Logic:
    *   - Retrieves full information about a movie by ID
    *   - Saves the movie in the browsing history of the customer, for the recommendations
    *
    * @param movieID
    *   The unique movie ID
    * @request
    *   GET /api/v1/movie/movie/:movieID
    * @return
    *   200 { "id": "tt1375666", "title": "Inception", "year": 2010, "director": "Christopher Nolan", "rating": 8.8,
    *   "genres": [ { "id": 19, "text": "Sci-Fi" }, ... ], "stars": [ { "starID": "nm0000138", "name": "Leonardo
    *   DiCaprio" }, ... ] } 404 { "success": false, "error": "Movie not found" }
    */
  def movieDetail(movieID: String) = customerAction { implicit request =>
    safely {
      movieModel.findById(movieID) match {
        case Some(movie) =>
          rememberView(request.customerId, movie.id)
          Ok(movieJson(movie))
        case None => NotFound(Json.obj("success" -> false, "error" -> "Movie not found"))
      }
    }
  }

  /** Get genres
    *
    * Logic:
    *   - Returns all genres
    *
    * @request
    *   GET /api/v1/movie/genres
    * @return
    *   200 [ { "id": 5, "text": "Biography" }, ... ]
    */
  def getGenres() = customerAction { implicit request =>
    safely {
      Ok(JsArray(genreModel.all().map(g => Json.obj("id" -> g.getId.intValue, "text" -> g.getName))))
    }
  }

  /** Get movies by genre
    *
    * Logic:
    *   - Returns a paginated, sorted page of movies tagged with a given genre, and the total match count
    *
    * @param genre
    *   Genre ID
    * @request
    *   GET /api/v1/movie/genre/:genre?page=1&pageSize=12&sortBy=title&sortOrder=asc
    * @return
    *   200 { "movies": [ { "id": "tt1375666", "title": "Inception", "year": 2010, "director": "Christopher Nolan",
    *   "rating": 8.8, "genres": [ { "id": 19, "text": "Sci-Fi" }, ... ], "stars": [ { "starID": "nm0000138", "name":
    *   "Leonardo DiCaprio" }, ... ] }, ... ], "totalCount": 42 }
    */
  def moviesByGenre(genre: String) = customerAction { implicit request =>
    genre.toIntOption match {
      case None => BadRequest(Json.obj("error" -> "Genre must be a number"))
      case Some(genreId) =>
        safely {
          val movies = movieModel.findByGenreOptimized(
            genreId,
            queryInt("page", 1),
            queryInt("pageSize", 12),
            queryText("sortBy", "title"),
            queryText("sortOrder", "asc")
          )
          moviesPage(movies, movieModel.countByGenre(genreId))
        }
    }
  }

  /** Get movies by title (alphabet)
    *
    * Logic:
    *   - Returns a paginated, sorted page of movies whose title starts with a given letter/prefix, and the total match
    *     count
    *
    * @param title
    *   Title prefix (e.g. a single letter)
    * @request
    *   GET /api/v1/movie/title/:title?page=1&pageSize=12&sortBy=title&sortOrder=asc
    * @return
    *   200 { "movies": [ { "id": "tt1375666", "title": "Inception", "year": 2010, "director": "Christopher Nolan",
    *   "rating": 8.8, "genres": [ { "id": 19, "text": "Sci-Fi" }, ... ], "stars": [ { "starID": "nm0000138", "name":
    *   "Leonardo DiCaprio" }, ... ] }, ... ], "totalCount": 42 }
    */
  def moviesByTitle(title: String) = customerAction { implicit request =>
    safely {
      val movies = movieModel.findByTitleOptimized(
        title,
        queryInt("page", 1),
        queryInt("pageSize", 12),
        queryText("sortBy", "title"),
        queryText("sortOrder", "asc")
      )
      moviesPage(movies, movieModel.countByTitle(title))
    }
  }

  /** Get star details
    *
    * Logic:
    *   - Returns information about a star including filmography
    *
    * @param starID
    *   The unique star ID
    * @request
    *   GET /api/v1/movie/star/:starID
    * @return
    *   200 { "id": "nm0000138", "name": "Leonardo DiCaprio", "birthYear": 1974, "movies": [ { "id": "tt1375666",
    *   "title": "Inception" }, ... ] } 404 { "error": "Star not found" }
    */
  def starDetail(starID: String) = customerAction { implicit request =>
    safely {
      starModel.findById(starID) match {
        case Some(star) =>
          Ok(
            Json.obj(
              "id"        -> star.id,
              "name"      -> star.name,
              "birthYear" -> star.birthYear.fold[JsValue](JsNull)(y => JsNumber(y)),
              "movies"    -> JsArray(star.movies.map(m => Json.obj("id" -> m.id, "title" -> m.title)))
            )
          )
        case None => NotFound(Json.obj("error" -> "Star not found"))
      }
    }
  }

  /** Full-text search on movie titles
    *
    * Logic:
    *   - Accepts a free-text query string
    *   - Returns movies whose title matches the query
    *
    * @request
    *   GET /api/v1/movie/fulltext?q=inception&page=1&pageSize=12
    * @return
    *   200 { "movies": [ { "id": "tt1375666", "title": "Inception", "year": 2010, "director": "Christopher Nolan",
    *   "rating": 8.8, "genres": [ { "id": 19, "text": "Sci-Fi" }, ... ], "stars": [ { "starID": "nm0000138", "name":
    *   "Leonardo DiCaprio" }, ... ] }, ... ], "totalCount": 3 } 400 { "error": "Query is required" }
    */
  def fullTextSearch() = customerAction { implicit request =>
    request.getQueryString("q").map(_.trim).filter(_.nonEmpty) match {
      case None => BadRequest(Json.obj("error" -> "Query is required"))
      case Some(query) =>
        safely {
          val movies = movieModel.fullTextSearch(query, queryInt("page", 1), queryInt("pageSize", 12))
          moviesPage(movies, movieModel.countFullTextSearch(query))
        }
    }
  }

  /** Autocomplete movie title suggestions
    *
    * Logic:
    *   - Accepts a partial query string
    *   - Returns up to 10 (id, title) suggestions
    *
    * @request
    *   GET /api/v1/movie/autocomplete?q=inc
    * @return
    *   200 [] — query is shorter than 3 characters 200 [ { "id": "tt1375666", "title": "Inception" }, ... ] — up to 10
    *   matches, when query is 3+ characters
    */
  def autocomplete() = customerAction { implicit request =>
    request.getQueryString("q").map(_.trim).filter(_.length >= 3) match {
      case None => Ok(Json.arr())
      case Some(query) =>
        safely {
          val suggestions = movieModel.autocomplete(query)
          Ok(JsArray(suggestions.map { case (id, title) => Json.obj("id" -> id, "title" -> title) }))
        }
    }
  }
}
