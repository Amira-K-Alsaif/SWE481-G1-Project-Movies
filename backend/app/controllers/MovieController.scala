package controllers

import javax.inject._
import play.api.mvc._
import play.api.libs.json._
import models.GenreModel
import models.MovieModel
import models.StarModel

/** Controller for managing movies: search, details, genre, title, star info. */
@Singleton
class MovieController @Inject() (
  val controllerComponents: ControllerComponents,
  genreModel: GenreModel,
  movieModel: MovieModel,
  starModel: StarModel
) extends BaseController {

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
  def search() = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
  }

  /** Get movie details
    *
    * Logic:
    *   - Retrieves full information about a movie by ID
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
  def movieDetail(movieID: String) = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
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
  def getGenres() = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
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
  def moviesByGenre(genre: String) = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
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
  def moviesByTitle(title: String) = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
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
  def starDetail(starID: String) = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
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
  def fullTextSearch() = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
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
  def autocomplete() = Action { implicit request =>
    NotImplemented(Json.obj("message" -> "not implemented yet"))
  }
}






/**package controllers

import javax.inject._
import play.api.mvc._
import play.api.libs.json.Json
import models.MovieModel

@Singleton
class MovieController @Inject() (cc: ControllerComponents, movieModel: MovieModel)
    extends AbstractController(cc) {

  /** Get a single movie by its id (Single movie page).
    *
    * Logic:
    *   - Checks that the user is logged in
    *   - Retrieves the movie by id with its rating
    *   - Includes all genres (with id, so they can link to browsing)
    *   - Includes all stars (with id, so they can link to the star page)
    *   - Returns 404 if no movie has this id
    *
    * @request
    *   GET /api/v1/movies/:id
    * @param id
    *   movie id (path)
    *
    * @return
    *   200 OK { "id": "tt0111161", "title": "The Shawshank Redemption", "year": 1994, "director":
    *   "Frank Darabont", "rating": 9.3, "genres": [ { "id": 8, "name": "Drama" } ], "stars": [ {
    *   "id": "nm0000209", "name": "Tim Robbins" } ] }
    *
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    * @return
    *   404 Not Found { "success": false, "error": "Movie not found" }
    */
  def getById(id: String) = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }

  /** Advanced search from the search form (title, year, director, star).
    *
    * Logic:
    *   - Checks that the user is logged in
    *   - All fields are optional, but at least one is required; they are combined with AND
    *   - title, director and star match any part of the text (case-insensitive); year is exact
    *   - Sorts by sortBy (title | rating, default rating) and order (asc | desc, default desc)
    *   - Returns one page of results (page default 1; limit 10 | 25 | 50 | 100, default 25)
    *   - Each movie has its first 3 genres and first 3 stars
    *
    * @request
    *   GET /api/v1/movies/search?title=&year=&director=&star=&sortBy=&order=&page=&limit=
    *
    * @return
    *   200 OK { "items": [ { "id": "tt0111161", "title": "The Shawshank Redemption", "year": 1994,
    *   "director": "Frank Darabont", "rating": 9.3, "genres": [ { "id": 8, "name": "Drama" } ],
    *   "stars": [ { "id": "nm0000209", "name": "Tim Robbins" } ] } ], "page": 1, "limit": 25,
    *   "totalItems": 42, "totalPages": 2 }
    * @return
    *   400 Bad Request { "success": false, "error": "At least one search field is required" }
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    */
  def search(
      title: Option[String],
      year: Option[Int],
      director: Option[String],
      star: Option[String],
      sortBy: Option[String],
      order: Option[String],
      page: Option[Int],
      limit: Option[Int]
  ) = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }

  /** Full-text search on movie title (main search box, "Search" button or Enter).
    *
    * Logic:
    *   - Checks that the user is logged in
    *   - Splits q into words; every word is treated as a prefix ("good u" matches "The Good, the
    *     Bad and the Ugly" and "Goodbye Uncle Tom")
    *   - Same sorting and paging as search
    *
    * @request
    *   GET /api/v1/movies/fulltext-search?q=good u&sortBy=&order=&page=&limit=
    *
    * @return
    *   200 OK same body as search (no results: "items": [])
    * @return
    *   400 Bad Request { "success": false, "error": "Search text is required" }
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    */
  def fulltextSearch(
      q: String,
      sortBy: Option[String],
      order: Option[String],
      page: Option[Int],
      limit: Option[Int]
  ) = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }

  /** Autocomplete suggestions while the user types in the main search box.
    *
    * Logic:
    *   - Checks that the user is logged in
    *   - Uses the same full-text matching on title as fulltextSearch
    *   - Returns at most 10 suggestions
    *
    * @request
    *   GET /api/v1/movies/autocomplete?q=good
    *
    * @return
    *   200 OK [ { "id": "tt0119217", "title": "Good Will Hunting", "year": 1997 } ]
    * @return
    *   400 Bad Request { "success": false, "error": "Type at least 3 characters" }
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    */
  def autocomplete(q: String) = Action { implicit request =>
    // TODO: Implement after defining API contracts and writing tests
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }

  /** Movie list from browsing: by genre or by the first character of the title.
    *
    * Logic:
    *   - Checks that the user is logged in
    *   - Exactly one of genreId or startsWith is required
    *   - startsWith: one character A-Z, 0-9 or * (other first characters), case-insensitive
    *   - Same sorting and paging as search
    *   - Next / Previous send the same request with page + 1 / page - 1
    *
    * @request
    *   GET /api/v1/movies?genreId=&startsWith=&sortBy=&order=&page=&limit=
    *
    * @return
    *   200 OK same body as search (no results: "items": [])
    * @return
    *   400 Bad Request { "success": false, "error": "Use either genreId or startsWith" }
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    */
  def list(
      genreId: Option[Int],
      startsWith: Option[String],
      sortBy: Option[String],
      order: Option[String],
      page: Option[Int],
      limit: Option[Int]
  ) = Action { implicit request =>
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
