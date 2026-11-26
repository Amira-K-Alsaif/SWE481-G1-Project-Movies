package robustness

import org.apache.pekko.stream.Materializer
import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerTest
import play.api.Application
import play.api.libs.json.Json
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.{Await, Future}
import scala.concurrent.duration._
import support.{TestApp, TestSession}

/** Robustness: the database is mocked to throw SQLException while customers check out. */
class CartDatabaseDownSpec extends PlaySpec with GuiceOneAppPerTest {
  implicit def mat: Materializer = app.materializer

  override def fakeApplication(): Application = TestApp.build(TestApp.failingDsl)

  private val body = Json.obj(
    "customerId" -> 1,
    "firstName"  -> "John",
    "lastName"   -> "Doe",
    "cardNumber" -> "4111111111111111",
    "expiration" -> "2027-01-01",
    "items"      -> Json.arr("tt1375666")
  )

  private def checkout() =
    route(
      app,
      FakeRequest(POST, "/api/v1/cart/checkout").withJsonBody(body).withCookies(TestSession.customer(app, id = 1))
    ).get

  "Checkout while the database is down" should {
    "answer with 500 Internal Server Error and not with a success" in {
      val result = checkout()
      status(result) mustBe INTERNAL_SERVER_ERROR
    }

    "answer 50 checkouts at the same time with 500" in {
      implicit val ec = app.actorSystem.dispatcher
      val calls       = (1 to 50).map(_ => checkout())
      val statuses    = Await.result(Future.sequence(calls.map(_.map(_.header.status))), 60.seconds)
      statuses.count(_ == INTERNAL_SERVER_ERROR) mustBe 50
    }
  }
}
