package support

import auth.{CustomerPrincipal, SessionStore, Sessions}
import org.apache.pekko.stream.Materializer
import play.api.Application
import play.api.libs.json.{JsValue, Json}
import play.api.mvc.{Cookie, Result}
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.Future

/** Small helper that sends requests through the real router of a running Play application. The Movies API needs a
  * customer session, so `get` and `search` send the cookie of a new customer session; `getWithoutSession` and
  * `searchWithoutSession` send no cookie.
  */
class ApiClient(app: Application) {

  implicit val mat: Materializer = app.materializer

  private val cookie: Cookie = ApiClient.customerCookie(app)

  def get(url: String): Future[Result] = route(app, FakeRequest(GET, url).withCookies(cookie)).get

  def getWithoutSession(url: String): Future[Result] = route(app, FakeRequest(GET, url)).get

  def search(search: JsValue): Future[Result] =
    route(app, searchRequest(search).withCookies(cookie)).get

  def searchWithoutSession(search: JsValue): Future[Result] = route(app, searchRequest(search)).get

  private def searchRequest(search: JsValue) =
    FakeRequest(POST, "/api/v1/movie/search").withJsonBody(Json.obj("search" -> search))
}

object ApiClient {

  /** The customer of the requests: 490001 (jbrown@ics185.edu). */
  val CustomerId: Int = 490001

  /** The cookie of a new session of customer 490001 (jbrown@ics185.edu), made straight in the session store. */
  def customerCookie(app: Application): Cookie =
    Cookie(
      Sessions.CustomerCookie,
      app.injector.instanceOf[SessionStore].create(CustomerPrincipal(CustomerId, "jbrown@ics185.edu"))
    )
}
