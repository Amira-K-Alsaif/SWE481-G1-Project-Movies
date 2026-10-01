package controllers

import javax.inject._
import play.api.mvc._
import play.api.libs.json.Json

@Singleton
class ImportController @Inject() (cc: ControllerComponents) extends AbstractController(cc) {

  def start = Action { implicit request =>
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }

  def status(importId: String) = Action { implicit request =>
    NotImplemented(
      Json.obj(
        "success" -> false,
        "error" -> "Not yet implemented"
      )
    )
  }
}
