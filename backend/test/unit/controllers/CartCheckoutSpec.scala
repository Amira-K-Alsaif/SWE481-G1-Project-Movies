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
import support.{TestApp, TestSession}

/** Checkout in detail. The CartModel is stubbed to accept one card only. A valid payment must record the sale; empty
  * payment fields, and a first name or last name that is missing or empty, must get 400 and record nothing. They fail
  * with 501 until the endpoint is written.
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

  /** Checkout as customer 1, the customer the stubbed card belongs to. The customer is the one of the session, not the
    * "customerId" of the body.
    */
  private def checkout(body: JsObject): Future[Result] =
    route(
      app,
      FakeRequest(POST, "/api/v1/cart/checkout").withJsonBody(body).withCookies(TestSession.customer(app, id = 1))
    ).get

  private def mustBeInvalidPayment(result: Future[Result]): Unit = {
    status(result) mustBe BAD_REQUEST
    (contentAsJson(result) \ "success").as[Boolean] mustBe false
    (contentAsJson(result) \ "error").as[String] mustBe "Invalid payment information"
    recorded.toList mustBe Nil
  }

  "POST /api/v1/cart/checkout" should {
    "use the customer of the session and ignore the customerId of the body" in {
      recorded.clear()
      status(checkout(payment ++ Json.obj("customerId" -> 2))) mustBe OK
      recorded.toList mustBe List((1, List("tt1375666", "tt0468569")))

      withClue("no customerId in the body: ") {
        recorded.clear()
        status(checkout(payment - "customerId")) mustBe OK
        recorded.toList mustBe List((1, List("tt1375666", "tt0468569")))
      }
    }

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

    "return 400 'Invalid payment information' when the first name, the last name or both are missing or empty" in {
      val cases: List[(String, JsObject)] = List(
        "first name missing: "          -> (payment - "firstName"),
        "last name missing: "           -> (payment - "lastName"),
        "first and last name missing: " -> (payment - "firstName" - "lastName"),
        "first name empty: "            -> (payment ++ Json.obj("firstName" -> "")),
        "last name empty: "             -> (payment ++ Json.obj("lastName" -> "")),
        "first and last name empty: "   -> (payment ++ Json.obj("firstName" -> "", "lastName" -> ""))
      )

      cases.foreach { case (clue, body) =>
        withClue(clue) {
          recorded.clear()
          mustBeInvalidPayment(checkout(body))
        }
      }
    }
  }
}
