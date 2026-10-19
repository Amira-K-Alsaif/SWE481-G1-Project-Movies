package unit.controllers

import models.CartModel
import org.apache.pekko.stream.Materializer
import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerTest
import play.api.Application
import play.api.inject.bind
import play.api.libs.json.{JsValue, Json}
import play.api.test.FakeRequest
import play.api.test.Helpers._
import support.TestApp

/** Unit tests of the Cart API (view, add, delete, clear, checkout). The CartModel is stubbed.
  *
  * There is one test per endpoint. The checkout test goes through its two cases (valid payment, invalid card).
  */
class CartControllerSpec extends PlaySpec with GuiceOneAppPerTest {
  implicit def mat: Materializer = app.materializer

  private var cardIsValid = true

  private val stubModel = new CartModel(TestApp.emptyDsl) {
    override def validateCard(
      customerId: Int,
      firstName: String,
      lastName: String,
      cardNumber: String,
      expiration: String
    ): Boolean = cardIsValid

    override def recordSales(customerId: Int, items: List[String]): Unit = ()
  }

  override def fakeApplication(): Application =
    TestApp.build(TestApp.emptyDsl, bind[CartModel].toInstance(stubModel))

  private val payment = Json.obj(
    "customerId" -> 1,
    "firstName"  -> "John",
    "lastName"   -> "Doe",
    "cardNumber" -> "4111111111111111",
    "expiration" -> "2027-01-01",
    "items"      -> Json.arr("tt1375666", "tt0468569")
  )

  "GET /api/v1/cart" should {
    "return 200 with a 'cart' array" in {
      val result = route(app, FakeRequest(GET, "/api/v1/cart")).get
      status(result) mustBe OK
      (contentAsJson(result) \ "cart").as[Seq[JsValue]] mustBe empty
    }
  }

  "POST /api/v1/cart" should {
    "return 200 with 'Movie added to cart'" in {
      val body   = Json.obj("movieId" -> "tt1375666")
      val result = route(app, FakeRequest(POST, "/api/v1/cart").withJsonBody(body)).get
      status(result) mustBe OK
      (contentAsJson(result) \ "message").as[String] mustBe "Movie added to cart"
    }
  }

  "DELETE /api/v1/cart/:movieID" should {
    "return 200 with 'Movie removed from cart'" in {
      val result = route(app, FakeRequest(DELETE, "/api/v1/cart/tt1375666")).get
      status(result) mustBe OK
      (contentAsJson(result) \ "message").as[String] mustBe "Movie removed from cart"
    }
  }

  "DELETE /api/v1/cart" should {
    "return 200 with 'Cart cleared successfully'" in {
      val result = route(app, FakeRequest(DELETE, "/api/v1/cart")).get
      status(result) mustBe OK
      (contentAsJson(result) \ "message").as[String] mustBe "Cart cleared successfully"
    }
  }

  "POST /api/v1/cart/checkout" should {
    "return 200 with 'Checkout successful' for a valid payment and 400 with 'Invalid payment information' for an invalid card" in {
      withClue("valid payment: ") {
        cardIsValid = true
        val result = route(app, FakeRequest(POST, "/api/v1/cart/checkout").withJsonBody(payment)).get
        status(result) mustBe OK
        (contentAsJson(result) \ "message").as[String] mustBe "Checkout successful"
      }

      withClue("invalid card: ") {
        cardIsValid = false
        val result = route(app, FakeRequest(POST, "/api/v1/cart/checkout").withJsonBody(payment)).get
        status(result) mustBe BAD_REQUEST
        (contentAsJson(result) \ "success").as[Boolean] mustBe false
        (contentAsJson(result) \ "error").as[String] mustBe "Invalid payment information"
      }
    }
  }
}
