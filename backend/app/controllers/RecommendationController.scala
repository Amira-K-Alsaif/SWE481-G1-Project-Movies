package controllers

import auth.CustomerAction
import javax.inject._
import models.{MovieDetail, RecommendationModel}
import play.api.libs.json._
import play.api.mvc._
import scala.util.control.NonFatal

/** Recommends movies to the logged-in customer. The endpoint needs a customer session: without one it answers 401 {
  * "error": "Not authenticated" } (see auth.CustomerAction).
  */
@Singleton
class RecommendationController @Inject() (
  val controllerComponents: ControllerComponents,
  customerAction: CustomerAction,
  recommendationModel: RecommendationModel
) extends BaseController {

  /** A movie as the Movies API returns it: its fields, rating, genres and stars. */
  private def movieJson(movie: MovieDetail): JsObject = Json.obj(
    "id"       -> movie.id,
    "title"    -> movie.title,
    "year"     -> movie.year,
    "director" -> movie.director,
    "rating"   -> movie.rating,
    "genres"   -> JsArray(movie.genres.map(g => Json.obj("id" -> g.id, "text" -> g.text))),
    "stars"    -> JsArray(movie.stars.map(s => Json.obj("starID" -> s.starID, "name" -> s.name)))
  )

  /** Get the movies recommended for the customer
    *
    * Logic:
    *   - The customer comes from the session, never from the request
    *   - Movies are ranked by the genres, stars and director they share with the movies the customer opened
    *   - A customer who opened nothing gets the best rated movies
    *   - The movies the customer already opened are never recommended
    *
    * @request
    *   GET /api/v1/recommendation?limit=6
    * @return
    *   200 { "movies": [ { "id": "tt0416320", "title": "Match Point", ... }, ... ], "totalCount": 6 } The limit is 6
    *   when it is missing or not a number, and never more than 20.
    */
  def recommended() = customerAction { implicit request =>
    val limit = request
      .getQueryString("limit")
      .flatMap(_.toIntOption)
      .map(n => math.min(math.max(n, 1), RecommendationModel.MaxLimit))
      .getOrElse(RecommendationModel.DefaultLimit)
    try {
      val movies = recommendationModel.recommendationsFor(request.customerId, limit)
      Ok(Json.obj("movies" -> JsArray(movies.map(movieJson)), "totalCount" -> movies.size))
    } catch {
      case NonFatal(_) => InternalServerError(Json.obj("error" -> "Internal server error"))
    }
  }
}
