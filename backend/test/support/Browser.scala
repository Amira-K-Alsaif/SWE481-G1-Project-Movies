package support

import org.apache.pekko.stream.Materializer
import play.api.Application
import play.api.http.Writeable
import play.api.mvc._
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.{Await, ExecutionContext, Future}
import scala.concurrent.duration._

/** A tiny browser for API tests: it sends requests through the real router of a Play app and keeps the cookies that the
  * app sets, like a real browser does. This way the tests do not depend on how the session is stored (Play session,
  * custom cookie, ...): whatever cookie login sets is sent back on the next requests, and a cookie that the app
  * discards (empty value or Max-Age <= 0) is forgotten.
  */
class Browser(app: Application) {

  implicit val mat: Materializer = app.materializer

  private val cookieEncoding = app.injector.instanceOf[CookieHeaderEncoding]
  private val sessionBaker   = app.injector.instanceOf[SessionCookieBaker]
  private val flashBaker     = app.injector.instanceOf[FlashCookieBaker]

  @volatile private var jar: Map[String, Cookie] = Map.empty

  /** The cookies the browser currently holds. */
  def cookies: Seq[Cookie] = jar.values.toSeq

  /** Replaces every cookie of the browser (used to send tampered or foreign cookies). */
  def setCookies(cookies: Seq[Cookie]): Unit = jar = cookies.map(c => c.name -> c).toMap

  /** Sends the request with the browser's cookies and waits for the answer (30 seconds at most). */
  def send[T: Writeable](request: FakeRequest[T]): Result =
    Await.result(sendAsync(request)(implicitly[Writeable[T]], app.actorSystem.dispatcher), 30.seconds)

  /** Sends the request without waiting; the cookies are updated when the answer arrives. */
  def sendAsync[T: Writeable](request: FakeRequest[T])(implicit ec: ExecutionContext): Future[Result] =
    route(app, request.withCookies(cookies: _*)).get.map { result =>
      // Session and flash are only turned into Set-Cookie headers by the server; do the same here.
      val baked = result.bakeCookies(cookieEncoding, sessionBaker, flashBaker)
      baked.header.headers.get(SET_COOKIE).foreach { header =>
        cookieEncoding.decodeSetCookieHeader(header).foreach { cookie =>
          if (cookie.value.isEmpty || cookie.maxAge.exists(_ <= 0)) jar -= cookie.name
          else jar += cookie.name -> cookie
        }
      }
      baked
    }

  def get(url: String): Result = send(FakeRequest(GET, url))

  def postJson(url: String, body: play.api.libs.json.JsValue): Result =
    send(FakeRequest(POST, url).withJsonBody(body))

  def post(url: String): Result = send(FakeRequest(POST, url))
}

/** Reads the status and body of a Result that is already complete. */
object Answer {
  def status(result: Result): Int = result.header.status

  def body(result: Result)(implicit mat: Materializer): String =
    Await.result(result.body.consumeData, 30.seconds).utf8String

  def json(result: Result)(implicit mat: Materializer): play.api.libs.json.JsValue =
    play.api.libs.json.Json.parse(body(result))

  /** "501: {...}" — printed in failure messages so the reason of a failure is visible in the CI log. */
  def describe(result: Result)(implicit mat: Materializer): String = s"${status(result)}: ${body(result).take(300)}"
}
