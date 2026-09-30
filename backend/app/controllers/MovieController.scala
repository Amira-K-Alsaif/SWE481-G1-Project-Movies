package controllers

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
}
