package support

import org.apache.pekko.stream.Materializer
import play.api.Application
import play.api.http.Writeable
import play.api.libs.json.{JsValue, Json}
import play.api.mvc.{Cookie, CookieHeaderEncoding, FlashCookieBaker, Result, SessionCookieBaker}
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.{Await, ExecutionContext, Future}
import scala.concurrent.duration._

/** Small helper that sends requests through the real router of a running Play application. */
class ApiClient(app: Application) {

  implicit val mat: Materializer = app.materializer

  def get(url: String): Future[Result] = route(app, FakeRequest(GET, url)).get

  def search(search: JsValue): Future[Result] =
    route(app, FakeRequest(POST, "/api/v1/movie/search").withJsonBody(Json.obj("search" -> search))).get

  // Requests with a session (User and Dashboard tests). These keep the cookies that the app sets, like a browser, and
  // send them back on the next request; a cookie that the app discards (empty value or Max-Age <= 0) is forgotten.
  // `get` and `search` above do not use these cookies.

  private lazy val cookieEncoding = app.injector.instanceOf[CookieHeaderEncoding]
  private lazy val sessionBaker   = app.injector.instanceOf[SessionCookieBaker]
  private lazy val flashBaker     = app.injector.instanceOf[FlashCookieBaker]

  @volatile private var jar: Map[String, Cookie] = Map.empty

  /** The cookies kept so far. */
  def cookies: Seq[Cookie] = jar.values.toSeq

  /** Replaces the kept cookies (used to send tampered or forged cookies). */
  def setCookies(cookies: Seq[Cookie]): Unit = jar = cookies.map(c => c.name -> c).toMap

  /** Sends the request with the kept cookies, without waiting; the cookies are updated when the answer arrives. */
  def sendAsync[T: Writeable](request: FakeRequest[T])(implicit ec: ExecutionContext): Future[Result] =
    route(app, request.withCookies(cookies: _*)).get.map { result =>
      // the session is only turned into a Set-Cookie header by the server: do the same here
      val baked = result.bakeCookies(cookieEncoding, sessionBaker, flashBaker)
      baked.header.headers.get(SET_COOKIE).foreach { header =>
        cookieEncoding.decodeSetCookieHeader(header).foreach { cookie =>
          if (cookie.value.isEmpty || cookie.maxAge.exists(_ <= 0)) jar -= cookie.name
          else jar += cookie.name -> cookie
        }
      }
      baked
    }

  /** Sends the request with the kept cookies and waits for the answer (30 seconds at most). */
  def send[T: Writeable](request: FakeRequest[T]): Result =
    Await.result(sendAsync(request)(implicitly[Writeable[T]], app.actorSystem.dispatcher), 30.seconds)

  def request(method: String, url: String): Result = send(FakeRequest(method, url))

  def requestJson(method: String, url: String, body: JsValue): Result =
    send(FakeRequest(method, url).withJsonBody(body))
}

/** Reads the status and body of a Result that is already complete. */
object Answer {
  def status(result: Result): Int = result.header.status

  def body(result: Result)(implicit mat: Materializer): String =
    Await.result(result.body.consumeData, 30.seconds).utf8String

  def json(result: Result)(implicit mat: Materializer): JsValue = Json.parse(body(result))

  /** "501: {...}", printed in failure messages so the reason of a failure is visible in the CI log. */
  def describe(result: Result)(implicit mat: Materializer): String = s"${status(result)}: ${body(result).take(300)}"
}
