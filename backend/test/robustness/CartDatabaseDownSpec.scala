package robustness

import org.apache.pekko.stream.Materializer
import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerTest
import play.api.Application
import play.api.libs.json.Json
import play.api.test.FakeRequest
import play.api.test.Helpers._
import support.TestApp

/** Robustness: the database is mocked to throw SQLException while a customer checks out. */
class CartDatabaseDownSpec extends PlaySpec with GuiceOneAppPerTest {
  implicit def mat: Materializer = app.materializer

  override def fakeApplication(): Application = TestApp.build(TestApp.failingDsl)

  "Checkout while the database is down" should {
    "answer with 500 Internal Server Error and not with a success" in {
      val body = Json.obj(
        "customerId" -> 1,
        "firstName"  -> "John",
        "lastName"   -> "Doe",
        "cardNumber" -> "4111111111111111",
        "expiration" -> "2027-01-01",
        "items"      -> Json.arr("tt1375666")
      )
      val result = route(app, FakeRequest(POST, "/api/v1/cart/checkout").withJsonBody(body)).get
      status(result) mustBe INTERNAL_SERVER_ERROR
    }
  }
}
