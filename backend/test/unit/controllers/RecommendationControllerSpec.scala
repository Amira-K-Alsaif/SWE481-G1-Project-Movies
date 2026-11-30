package unit.controllers

import auth.{CustomerAction, CustomerPrincipal, SessionStore, Sessions}
import controllers.RecommendationController
import models._
import org.apache.pekko.actor.ActorSystem
import org.apache.pekko.stream.Materializer
import org.scalatest.BeforeAndAfterAll
import org.scalatestplus.play.PlaySpec
import play.api.Configuration
import play.api.libs.json._
import play.api.mvc.{BodyParsers, Cookie, Result}
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.Future
import support._
import support.MovieAssertions.expectJson

/** Tests RecommendationController with a fake model, so no database is needed. The customer always comes from the
  * session: the request has no way to name another one.
  */
class RecommendationControllerSpec extends PlaySpec with BeforeAndAfterAll {

  implicit val system: ActorSystem = ActorSystem("recommendation-controller-spec")
  implicit val mat: Materializer   = Materializer.matFromSystem(system)

  override def afterAll(): Unit = system.terminate()

  private val movies = (1 to 30).map(MovieTestData.synthetic).toList

  private val components = stubControllerComponents()

  private val config = Configuration.from(
    Map("app.session.idleTimeout" -> "30 minutes", "app.session.cookieSecure" -> false)
  )

  private val store = new SessionStore(config)

  private val customerAction =
    new CustomerAction(new Sessions(store, config), new BodyParsers.Default(components.parsers))(
      components.executionContext
    )

  private val sessionCookie =
    Cookie(Sessions.CustomerCookie, store.create(CustomerPrincipal(490001, "jbrown@ics185.edu")))

  private class Fixture(model: FakeRecommendationModel = new FakeRecommendationModel(movies)) {
    val recommendations: FakeRecommendationModel = model
    val controller = new RecommendationController(components, customerAction, recommendations)
  }

  private def get(f: Fixture, query: String = "", withSession: Boolean = true): Future[Result] = {
    val request = FakeRequest(GET, s"/api/v1/recommendation$query")
    f.controller.recommended()(if (withSession) request.withCookies(sessionCookie) else request)
  }

  private def ids(json: JsValue): Seq[String] = (json \ "movies").as[Seq[JsValue]].map(m => (m \ "id").as[String])

  "recommended (GET /api/v1/recommendation)" must {
    "answer 200 with the movies of the model, asking for the customer of the session and 6 movies by default" in {
      val f    = new Fixture()
      val json = expectJson(get(f), OK, "recommended")
      ids(json) mustBe movies.take(6).map(_.id)
      (json \ "totalCount").as[Int] mustBe 6
      f.recommendations.calls.toList mustBe List(Call("recommendationsFor", List(490001, 6)))
    }

    "answer each movie with its id, title, year, director, rating, genres and stars" in {
      val first = movies.head
      val json  = expectJson(get(new Fixture()), OK, "recommended")
      (json \ "movies" \ 0).as[JsObject] mustBe Json.obj(
        "id"       -> first.id,
        "title"    -> first.title,
        "year"     -> first.year,
        "director" -> first.director,
        "rating"   -> first.rating,
        "genres"   -> JsArray(first.genres.map(g => Json.obj("id" -> g.id, "text" -> g.text))),
        "stars"    -> JsArray(first.stars.map(s => Json.obj("starID" -> s.starID, "name" -> s.name)))
      )
    }

    "use the limit of the query, at least 1 and at most 20, and 6 when it is not a number" in {
      Seq("?limit=3" -> 3, "?limit=0" -> 1, "?limit=-4" -> 1, "?limit=500" -> 20, "?limit=abc" -> 6, "?limit=" -> 6)
        .foreach { case (query, expected) =>
          withClue(s"$query: ") {
            val f = new Fixture()
            expectJson(get(f, query), OK, s"recommended$query")
            f.recommendations.calls.toList mustBe List(Call("recommendationsFor", List(490001, expected)))
          }
        }
    }

    "answer 200 with an empty list when there is nothing to recommend" in {
      val json = expectJson(get(new Fixture(new FakeRecommendationModel())), OK, "recommended")
      json mustBe Json.obj("movies" -> Json.arr(), "totalCount" -> 0)
    }

    "answer 401 without a session and never ask the model" in {
      val f      = new Fixture()
      val result = get(f, withSession = false)
      status(result) mustBe UNAUTHORIZED
      contentAsJson(result) mustBe Json.obj("error" -> "Not authenticated")
      f.recommendations.calls mustBe empty
    }

    "answer 500 when the model fails" in {
      val f = new Fixture(new FakeRecommendationModel(movies, failing = true))
      expectJson(get(f), INTERNAL_SERVER_ERROR, "recommended") mustBe Json.obj("error" -> "Internal server error")
    }
  }
}
