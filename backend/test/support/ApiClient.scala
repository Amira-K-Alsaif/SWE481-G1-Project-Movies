package support

import org.apache.pekko.stream.Materializer
import play.api.Application
import play.api.libs.json.{JsValue, Json}
import play.api.mvc.Result
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.Future

/** Small helper that sends requests through the real router of a running Play application. */
class ApiClient(app: Application) {

  implicit val mat: Materializer = app.materializer

  def get(url: String): Future[Result] = route(app, FakeRequest(GET, url)).get

  def search(search: JsValue): Future[Result] =
    route(app, FakeRequest(POST, "/api/v1/movie/search").withJsonBody(Json.obj("search" -> search))).get
}
