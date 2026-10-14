package integration

import org.apache.pekko.stream.Materializer
import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerTest
import play.api.Application
import play.api.libs.json.Json
import play.api.test.FakeRequest
import play.api.test.Helpers._
import support.TestApp

/** Integration: route -> CartController -> CartModel -> jOOQ -> (mock) database, nothing stubbed. */
class CartCheckoutIntegrationSpec extends PlaySpec with GuiceOneAppPerTest {
  implicit def mat: Materializer = app.materializer

  override def fakeApplication(): Application = TestApp.build(TestApp.emptyDsl)

  "Checkout with a card that is not in the database" should {
    "return 400 with 'Invalid payment information'" in {
      val body = Json.obj(
        "customerId" -> 1,
        "firstName"  -> "John",
        "lastName"   -> "Doe",
        "cardNumber" -> "0000000000000000",
        "expiration" -> "2027-01-01",
        "items"      -> Json.arr("tt1375666")
      )
      val result = route(app, FakeRequest(POST, "/api/v1/cart/checkout").withJsonBody(body)).get
      status(result) mustBe BAD_REQUEST
      (contentAsJson(result) \ "error").as[String] mustBe "Invalid payment information"
    }
  }
}
