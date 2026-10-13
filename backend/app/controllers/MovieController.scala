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
