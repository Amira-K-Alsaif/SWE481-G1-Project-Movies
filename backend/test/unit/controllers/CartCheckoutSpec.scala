package unit.controllers

import models.CartModel
import org.apache.pekko.stream.Materializer
import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerTest
import play.api.Application
import play.api.inject.bind
import play.api.libs.json.{JsObject, Json}
import play.api.mvc.Result
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.collection.mutable.ListBuffer
import scala.concurrent.Future
import support.TestApp

/** Checkout in detail. The CartModel is stubbed to accept one card only. A valid payment must record the sale; empty
  * payment fields must get 400 and record nothing. One test with three cases. It fails with 501 until the endpoint is
  * written.
  */
class CartCheckoutSpec extends PlaySpec with GuiceOneAppPerTest {
  implicit def mat: Materializer = app.materializer

  private val recorded = ListBuffer.empty[(Int, List[String])]

  private val stubModel = new CartModel(TestApp.emptyDsl) {
    override def validateCard(
      customerId: Int,
      firstName: String,
      lastName: String,
      cardNumber: String,
      expiration: String
    ): Boolean =
      customerId == 1 && firstName == "John" && lastName == "Doe" &&
        cardNumber == "4111111111111111" && expiration == "2027-01-01"

    override def recordSales(customerId: Int, items: List[String]): Unit =
      recorded += ((customerId, items))
  }

  override def fakeApplication(): Application =
    TestApp.build(TestApp.emptyDsl, bind[CartModel].toInstance(stubModel))

  private val payment: JsObject = Json.obj(
    "customerId" -> 1,
    "firstName"  -> "John",
    "lastName"   -> "Doe",
    "cardNumber" -> "4111111111111111",
    "expiration" -> "2027-01-01",
    "items"      -> Json.arr("tt1375666", "tt0468569")
  )

  private def checkout(body: JsObject): Future[Result] =
    route(app, FakeRequest(POST, "/api/v1/cart/checkout").withJsonBody(body)).get

  private def mustBeInvalidPayment(result: Future[Result]): Unit = {
    status(result) mustBe BAD_REQUEST
    (contentAsJson(result) \ "success").as[Boolean] mustBe false
    (contentAsJson(result) \ "error").as[String] mustBe "Invalid payment information"
    recorded.toList mustBe Nil
  }

  "POST /api/v1/cart/checkout" should {
    "record the sale for a valid payment and return 400 'Invalid payment information' for empty payment fields" in {
      withClue("valid payment: ") {
        recorded.clear()
        status(checkout(payment)) mustBe OK
        recorded.toList mustBe List((1, List("tt1375666", "tt0468569")))
      }

      withClue("every payment field is empty: ") {
        recorded.clear()
        val empty = payment ++ Json.obj("firstName" -> "", "lastName" -> "", "cardNumber" -> "", "expiration" -> "")
        mustBeInvalidPayment(checkout(empty))
      }

      withClue("only the card number is empty: ") {
        recorded.clear()
        mustBeInvalidPayment(checkout(payment ++ Json.obj("cardNumber" -> "")))
      }
    }
  }
}
