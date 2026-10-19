package support

import org.apache.pekko.stream.Materializer
import org.scalatest.Assertions
import play.api.libs.json.JsValue
import play.api.mvc.Result
import play.api.test.Helpers._
import scala.concurrent.Future

/** Checks the status of a response first, so a wrong answer fails with a clear message instead of a JSON error. */
object MovieAssertions {

  /** Fails with "<what> must answer 200, got 501: <body>" when the status is not the expected one. */
  def expectJson(result: Future[Result], expected: Int = OK, what: String = "the request")(implicit
    mat: Materializer
  ): JsValue = {
    val actual = status(result)
    if (actual != expected)
      Assertions.fail(s"$what must answer $expected, got $actual: ${contentAsString(result)}")
    contentAsJson(result)
  }
}
