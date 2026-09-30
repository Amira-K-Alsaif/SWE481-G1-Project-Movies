package controllers

import javax.inject._
import play.api.mvc._
import play.api.libs.json.Json
import models.StarModel

@Singleton
class StarController @Inject() (cc: ControllerComponents, starModel: StarModel)
    extends AbstractController(cc) {

  /** Get a single star by its id (Single star page).
    *
    * Logic:
    *   - Checks that the user is logged in
    *   - Retrieves the star by id
    *   - Includes every movie the star acted in (with id, so they can link to the movie page)
    *   - birthYear can be null
    *   - Returns 404 if no star has this id
    *
    * @request
    *   GET /api/v1/stars/:id
    * @param id
    *   star id (path)
    *
    * @return
    *   200 OK { "id": "nm0000209", "name": "Tim Robbins", "birthYear": 1958, "movies": [ { "id":
    *   "tt0111161", "title": "The Shawshank Redemption", "year": 1994 } ] }
    *
    * @return
    *   401 Unauthorized { "success": false, "error": "User is not logged in" }
    * @return
    *   404 Not Found { "success": false, "error": "Star not found" }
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
