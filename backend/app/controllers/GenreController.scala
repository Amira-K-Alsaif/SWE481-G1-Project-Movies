/**package controllers

import javax.inject._
import play.api.mvc._
import play.api.libs.json.Json
import models.GenreModel

@Singleton
class GenreController @Inject() (cc: ControllerComponents, genreModel: GenreModel)
    extends AbstractController(cc) {

  /** All genres, for the "Browse by genre" links on the browse page.
    *
    * Logic:
    *   - Checks that the user is logged in
    *   - Returns every genre sorted by name
    *
    * @request
    *   GET /api/v1/genres
    *
    * @return
    *   200 OK [ { "id": 1, "name": "Action" }, { "id": 8, "name": "Drama" } ]
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    */
  def list = Action { implicit request =>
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
