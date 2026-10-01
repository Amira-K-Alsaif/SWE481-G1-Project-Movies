package controllers

import javax.inject._
import play.api.mvc._
import play.api.libs.json.Json
import models.GenreModel

@Singleton
class GenreController @Inject() (cc: ControllerComponents, genreModel: GenreModel)
    extends AbstractController(cc) {

  def list = Action { implicit request =>
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }
}
