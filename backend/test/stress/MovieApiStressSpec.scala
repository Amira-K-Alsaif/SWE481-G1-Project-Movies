package stress

import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerSuite
import play.api.libs.json._
import play.api.mvc.Result
import play.api.test.Helpers._
import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.duration._
import scala.concurrent.{Await, Future}
import support.{ApiClient, RestoresBrowsingHistory}

/** Stress tests for the Movies API (Phase 3).
  *
  * The application and the real database are used. Many requests are sent at the same moment and every one of them must
  * get the correct answer, and the whole batch must finish in a reasonable time. Scenarios:
  *   1. 200 simultaneous requests to ONE feature (movie detail) 2. 100 simultaneous paged requests to one feature
  *      (genre pages), every page different 3. TWO features at the same time (search + autocomplete), 100 requests each
  *      4. ALL eight Movies endpoints together, 25 rounds
  *
  * Until Phase 4 every request answers 501, so the tests fail with "501 was not equal to 200".
  */
class MovieApiStressSpec extends PlaySpec with GuiceOneAppPerSuite with RestoresBrowsingHistory {

  implicit lazy val mat: org.apache.pekko.stream.Materializer = app.materializer

  private lazy val api = new ApiClient(app)
  private val maxWait  = 60.seconds

  /** Sends all the requests at once and waits for all the answers. */
  private def all(requests: Seq[() => Future[Result]]): Seq[Result] = {
    val started = requests.map(r => r())
    Await.result(Future.sequence(started), maxWait)
  }

  private def bodyOf(result: Result): JsValue = contentAsJson(Future.successful(result))

  "The Movies API under load" must {
    "answer 200 simultaneous requests for the same movie correctly" in {
      val started = System.nanoTime()
      val results = all(Seq.fill(200)(() => api.get("/api/v1/movie/movie/tt0416320")))
      results.map(_.header.status).distinct mustBe Seq(OK)
      results.foreach(r => (bodyOf(r) \ "title").as[String] mustBe "Match Point")
      ((System.nanoTime() - started) / 1000000L) must be < 30000L
    }

    "answer 100 simultaneous requests for different pages of one genre" in {
      val results = all((1 to 100).map(p => () => api.get(s"/api/v1/movie/genre/1?page=$p&pageSize=5")))
      results.map(_.header.status).distinct mustBe Seq(OK)
      results.foreach(r => (bodyOf(r) \ "totalCount").as[Int] mustBe 926)
    }

    "run two features at the same time without mixing the answers" in {
      val searches    = Seq.fill(100)(() => api.search(Json.obj("director" -> "woody allen")))
      val suggestions = Seq.fill(100)(() => api.get("/api/v1/movie/autocomplete?q=casabl"))
      val results     = all(searches ++ suggestions)
      results.map(_.header.status).distinct mustBe Seq(OK)
      results.take(100).foreach(r => (bodyOf(r) \ "totalCount").as[Int] mustBe 4)
      results
        .drop(100)
        .foreach(r =>
          bodyOf(r).as[Seq[JsValue]] must contain(
            Json.obj("id" -> "tt0381077", "title" -> "Casablanca Driver")
          )
        )
    }

    "answer every endpoint correctly when all eight are used together" in {
      val round: Seq[() => Future[Result]] = Seq(
        () => api.search(Json.obj("title" -> "Match Point")),
        () => api.get("/api/v1/movie/movie/tt0416320"),
        () => api.get("/api/v1/movie/genres"),
        () => api.get("/api/v1/movie/genre/2"),
        () => api.get("/api/v1/movie/title/A"),
        () => api.get("/api/v1/movie/star/nm0000008"),
        () => api.get("/api/v1/movie/fulltext?q=match%20point"),
        () => api.get("/api/v1/movie/autocomplete?q=mat")
      )
      val results = all(Seq.fill(25)(round).flatten)
      results.map(_.header.status).distinct mustBe Seq(OK)
    }
  }
}
