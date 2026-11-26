package unit.controllers

import auth.Sessions
import models.CartModel
import org.apache.pekko.stream.Materializer
import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerTest
import play.api.Application
import play.api.inject.bind
import play.api.libs.json.{JsValue, Json}
import play.api.mvc.{Cookie, Result}
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.Future
import support.{TestApp, TestSession}

/** Unit tests of the Cart API (view, add, delete, clear, checkout). The CartModel is stubbed.
  *
  * There is one test per endpoint, sent with the session of a customer. The checkout test goes through its two cases
  * (valid payment, invalid card). Every endpoint answers 401 without a customer session, and each customer has their
  * own cart.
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

    /** Every movie id has the title "Title of <id>", so the cart view shows what is in the cart. */
    override def findTitles(movieIds: List[String]): Map[String, String] =
      movieIds.map(id => id -> s"Title of $id").toMap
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

  /** The cookie of a new session of customer `id`. */
  private def session(id: Int = 1): Cookie = TestSession.customer(app, id = id)

  private def call(method: String, url: String, cookies: Cookie*): Future[Result] =
    route(app, FakeRequest(method, url).withCookies(cookies: _*)).get

  private def callJson(method: String, url: String, body: JsValue, cookies: Cookie*): Future[Result] =
    route(app, FakeRequest(method, url).withJsonBody(body).withCookies(cookies: _*)).get

  "GET /api/v1/cart" should {
    "return 200 with a 'cart' array" in {
      val result = call(GET, "/api/v1/cart", session())
      status(result) mustBe OK
      (contentAsJson(result) \ "cart").as[Seq[JsValue]] mustBe empty
    }
  }

  "POST /api/v1/cart" should {
    "return 200 with 'Movie added to cart'" in {
      val body   = Json.obj("movieId" -> "tt1375666")
      val result = callJson(POST, "/api/v1/cart", body, session())
      status(result) mustBe OK
      (contentAsJson(result) \ "message").as[String] mustBe "Movie added to cart"
    }
  }

  "DELETE /api/v1/cart/:movieID" should {
    "return 200 with 'Movie removed from cart'" in {
      val result = call(DELETE, "/api/v1/cart/tt1375666", session())
      status(result) mustBe OK
      (contentAsJson(result) \ "message").as[String] mustBe "Movie removed from cart"
    }
  }

  "DELETE /api/v1/cart" should {
    "return 200 with 'Cart cleared successfully'" in {
      val result = call(DELETE, "/api/v1/cart", session())
      status(result) mustBe OK
      (contentAsJson(result) \ "message").as[String] mustBe "Cart cleared successfully"
    }
  }

  "POST /api/v1/cart/checkout" should {
    "return 200 with 'Checkout successful' for a valid payment and 400 with 'Invalid payment information' for an invalid card" in {
      withClue("valid payment: ") {
        cardIsValid = true
        val result = callJson(POST, "/api/v1/cart/checkout", payment, session())
        status(result) mustBe OK
        (contentAsJson(result) \ "message").as[String] mustBe "Checkout successful"
      }

      withClue("invalid card: ") {
        cardIsValid = false
        val result = callJson(POST, "/api/v1/cart/checkout", payment, session())
        status(result) mustBe BAD_REQUEST
        (contentAsJson(result) \ "success").as[Boolean] mustBe false
        (contentAsJson(result) \ "error").as[String] mustBe "Invalid payment information"
      }
    }
  }

  /** One valid request for each Cart endpoint, sent with the given cookies. */
  private def cartRequests(cookies: Cookie*): Seq[(String, Future[Result])] = {
    val movie = Json.obj("movieId" -> "tt1375666")
    Seq(
      "GET /api/v1/cart"             -> call(GET, "/api/v1/cart", cookies: _*),
      "POST /api/v1/cart"            -> callJson(POST, "/api/v1/cart", movie, cookies: _*),
      "DELETE /api/v1/cart/:movieID" -> call(DELETE, "/api/v1/cart/tt1375666", cookies: _*),
      "DELETE /api/v1/cart"          -> call(DELETE, "/api/v1/cart", cookies: _*),
      "POST /api/v1/cart/checkout"   -> callJson(POST, "/api/v1/cart/checkout", payment, cookies: _*)
    )
  }

  "Every Cart endpoint" should {
    "answer 401 { error: 'Not authenticated' } with no cookie, a forged session id or an employee session" in {
      val cases = Seq(
        "no cookie"         -> Seq.empty[Cookie],
        "forged session id" -> Seq(Cookie(Sessions.CustomerCookie, "forged-session-id")),
        "employee session"  -> Seq(TestSession.employee(app))
      )
      cases.foreach { case (name, cookies) =>
        cartRequests(cookies: _*).foreach { case (endpoint, result) =>
          withClue(s"$endpoint with $name: ") {
            status(result) mustBe UNAUTHORIZED
            (contentAsJson(result) \ "error").as[String] mustBe "Not authenticated"
          }
        }
      }
    }
  }

  private def add(customer: Cookie, movieId: String): Unit = {
    status(callJson(POST, "/api/v1/cart", Json.obj("movieId" -> movieId), customer)) mustBe OK
    ()
  }

  private def movieIdsOf(customer: Cookie): Seq[String] = {
    val cart = (contentAsJson(call(GET, "/api/v1/cart", customer)) \ "cart").as[Seq[JsValue]]
    cart.map(item => (item \ "movieId").as[String])
  }

  "Each customer" should {
    "have their own cart: what one customer adds, removes or clears does not change the cart of another" in {
      val (first, second) = (session(1), session(2))
      add(first, "tt1375666")
      add(second, "tt0468569")
      movieIdsOf(first) mustBe Seq("tt1375666")
      movieIdsOf(second) mustBe Seq("tt0468569")

      status(call(DELETE, "/api/v1/cart/tt1375666", second)) mustBe OK
      movieIdsOf(first) mustBe Seq("tt1375666")
      movieIdsOf(second) mustBe Seq("tt0468569")

      status(call(DELETE, "/api/v1/cart", first)) mustBe OK
      movieIdsOf(first) mustBe empty
      movieIdsOf(second) mustBe Seq("tt0468569")
    }

    "find their cart again with a new session: the cart belongs to the customer, not to the cookie" in {
      add(session(1), "tt1375666")
      movieIdsOf(session(1)) mustBe Seq("tt1375666")
    }

    "have an empty cart after a successful checkout, while the cart of another customer stays" in {
      add(session(1), "tt1375666")
      add(session(2), "tt0468569")
      cardIsValid = true
      status(callJson(POST, "/api/v1/cart/checkout", payment, session(1))) mustBe OK
      movieIdsOf(session(1)) mustBe empty
      movieIdsOf(session(2)) mustBe Seq("tt0468569")
    }
  }
}
