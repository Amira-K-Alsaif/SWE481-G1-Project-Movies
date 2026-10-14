package stress

import org.apache.pekko.stream.Materializer
import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerTest
import play.api.Application
import play.api.libs.json.Json
import play.api.mvc.Result
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.{Await, Future}
import scala.concurrent.duration._
import support.TestApp

/** Stress: many Cart requests at the same time, and several Cart features running together. */
class CartStressSpec extends PlaySpec with GuiceOneAppPerTest {
  implicit def mat: Materializer = app.materializer

  override def fakeApplication(): Application = TestApp.build(TestApp.emptyDsl)

  private val n = 200

  private def statuses(calls: Seq[Future[Result]]): Seq[Int] = {
    implicit val ec = app.actorSystem.dispatcher
    Await.result(Future.sequence(calls.map(_.map(_.header.status))), 60.seconds)
  }

  private def view() = route(app, FakeRequest(GET, "/api/v1/cart")).get

  private def add(i: Int) = route(
    app,
    FakeRequest(POST, "/api/v1/cart").withJsonBody(Json.obj("movieId" -> s"tt$i"))
  ).get

  private def remove(i: Int) = route(app, FakeRequest(DELETE, s"/api/v1/cart/tt$i")).get

  private def clear() = route(app, FakeRequest(DELETE, "/api/v1/cart")).get

  "The Cart API under load" should {
    s"answer $n concurrent views of the cart with 200" in {
      statuses((1 to n).map(_ => view())).count(_ == OK) mustBe n
    }

    s"answer $n concurrent adds of movies with 200" in {
      statuses((1 to n).map(add)).count(_ == OK) mustBe n
    }

    "answer add, view, remove and clear running at the same time with 200" in {
      val calls = (1 to n).flatMap(i => Seq(add(i), view(), remove(i), clear()))
      statuses(calls).count(_ == OK) mustBe calls.size
    }
  }
}
