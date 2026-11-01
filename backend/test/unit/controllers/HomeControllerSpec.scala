package unit.controllers

import org.apache.pekko.stream.Materializer
import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerTest
import play.api.Application
import play.api.libs.json.JsValue
import play.api.test.FakeRequest
import play.api.test.Helpers._
import support.TestApp

/** Unit tests of GET / and GET /api: a static list of every endpoint. */
class HomeControllerSpec extends PlaySpec with GuiceOneAppPerTest {
  implicit def mat: Materializer = app.materializer

  override def fakeApplication(): Application = TestApp.build(TestApp.emptyDsl)

  "GET /" should {
    "return 200 with the message 'Fabflix API' and a list of endpoints" in {
      val result = route(app, FakeRequest(GET, "/")).get
      status(result) mustBe OK
      (contentAsJson(result) \ "message").as[String] mustBe "Fabflix API"
      (contentAsJson(result) \ "endpoints").as[Seq[JsValue]] must not be empty
    }
  }

  "GET /api" should {
    "return the same answer as GET /" in {
      val result = route(app, FakeRequest(GET, "/api")).get
      status(result) mustBe OK
      (contentAsJson(result) \ "message").as[String] mustBe "Fabflix API"
    }
  }
}
