package stress

import java.sql.{Connection, DriverManager}
import org.apache.pekko.stream.Materializer
import org.jooq.SQLDialect
import org.jooq.impl.DSL
import org.scalatest.BeforeAndAfterAll
import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerTest
import play.api.Application
import play.api.libs.json.Json
import play.api.mvc.Result
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.{Await, Future}
import scala.concurrent.duration._
import support.{ApiClient, TestApp}

/** Stress: many Cart requests at the same time, and several Cart features running together, on the real PostgreSQL
  * database.
  */
class CartStressSpec extends PlaySpec with GuiceOneAppPerTest with BeforeAndAfterAll {
  implicit def mat: Materializer = app.materializer

  private var connection: Connection = _

  override def beforeAll(): Unit = {
    val env = sys.env
    connection = DriverManager.getConnection(env("DB_URL"), env("DB_USER"), env("DB_PASSWORD"))
  }

  override def afterAll(): Unit = if (connection != null) connection.close()

  override def fakeApplication(): Application =
    TestApp.build(DSL.using(connection, SQLDialect.POSTGRES))

  private val n = 200

  private def statuses(calls: Seq[Future[Result]]): Seq[Int] = {
    implicit val ec = app.actorSystem.dispatcher
    Await.result(Future.sequence(calls.map(_.map(_.header.status))), 60.seconds)
  }

  /** Every request is from customer 490001 (a new session each time), so all of them use the same cart. */
  private def cookie = ApiClient.customerCookie(app)

  private def view() = route(app, FakeRequest(GET, "/api/v1/cart").withCookies(cookie)).get

  private def add(i: Int) = route(
    app,
    FakeRequest(POST, "/api/v1/cart").withJsonBody(Json.obj("movieId" -> s"tt$i")).withCookies(cookie)
  ).get

  private def remove(i: Int) = route(app, FakeRequest(DELETE, s"/api/v1/cart/tt$i").withCookies(cookie)).get

  private def clear() = route(app, FakeRequest(DELETE, "/api/v1/cart").withCookies(cookie)).get

  "The Cart API under load" should {
    s"answer $n concurrent views of the cart with 200" in {
      statuses((1 to n).map(_ => view())).count(_ == OK) mustBe n
    }

    s"answer $n concurrent adds of movies with 200" in {
      statuses((1 to n).map(add)).count(_ == OK) mustBe n
    }

    "answer add, view, remove and clear running at the same time with 200 in less than 30 seconds" in {
      val start = System.nanoTime()
      val calls = (1 to n).flatMap(i => Seq(add(i), view(), remove(i), clear()))
      val all   = statuses(calls)
      all.count(_ == OK) mustBe calls.size
      ((System.nanoTime() - start) / 1e9) must be < 30.0
    }
  }
}
