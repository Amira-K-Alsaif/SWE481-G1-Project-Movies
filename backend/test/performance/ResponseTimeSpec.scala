package performance

import org.jooq.DSLContext
import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerSuite
import play.api.libs.json.{JsObject, JsValue, Json}
import play.api.mvc.Result
import play.api.test.Helpers._
import scala.concurrent.duration._
import scala.concurrent.{Await, Future}
import scala.jdk.CollectionConverters._
import support.{ApiClient, RestoresBrowsingHistory}

/** Performance tests (Phase 6): every Movies API request must answer in under 500 ms.
  *
  * The application and the real database are used. Each request is sent a few times first so that the JVM and the
  * database are warm, then 20 more times; the 95th percentile of those 20 times must be under 500 ms. The searches are
  * the slowest ones before the indexes of `DB/database-schema.sql` (a star name took about 450 ms).
  */
class ResponseTimeSpec extends PlaySpec with GuiceOneAppPerSuite with RestoresBrowsingHistory {

  implicit lazy val mat: org.apache.pekko.stream.Materializer = app.materializer

  private lazy val api   = new ApiClient(app)
  private val limitMs    = 500.0
  private val warmUps    = 3
  private val timedCalls = 20

  /** Sends a request `warmUps + timedCalls` times and returns the 95th percentile of the timed calls, in ms. */
  private def p95Of(name: String)(request: () => Future[Result]): Double = {
    def once(): Double = {
      val started = System.nanoTime()
      val result  = Await.result(request(), 30.seconds)
      result.header.status mustBe OK
      (System.nanoTime() - started) / 1e6
    }
    (1 to warmUps).foreach(_ => once())
    val times = (1 to timedCalls).map(_ => once()).sorted
    val p95   = times((timedCalls * 95 / 100) - 1)
    println(f"[performance] $name%-36s median ${times(timedCalls / 2)}%6.1f ms   p95 $p95%6.1f ms")
    p95
  }

  private def search(filters: (String, JsValue)*): () => Future[Result] =
    () => api.search(Json.obj("page" -> 1, "pageSize" -> 25) ++ JsObject(filters))

  private val requests: Seq[(String, () => Future[Result])] = Seq(
    "genres"             -> (() => api.get("/api/v1/movie/genres")),
    "movie detail"       -> (() => api.get("/api/v1/movie/movie/tt0416320")),
    "star detail"        -> (() => api.get("/api/v1/movie/star/nm0000008")),
    "browse by genre"    -> (() => api.get("/api/v1/movie/genre/9?page=1&pageSize=25&sortBy=rating&sortOrder=desc")),
    "browse by letter"   -> (() => api.get("/api/v1/movie/title/S?page=20&pageSize=25")),
    "search by title"    -> search("title" -> Json.toJson("love")),
    "search by director" -> search("director" -> Json.toJson("allen")),
    "search by star"     -> search("star" -> Json.toJson("tom")),
    "search by every field" -> search(
      "title"    -> Json.toJson("a"),
      "year"     -> Json.toJson(2005),
      "director" -> Json.toJson("a"),
      "star"     -> Json.toJson("a")
    ),
    "full text search" -> (() => api.get("/api/v1/movie/fulltext?q=the&page=1&pageSize=25")),
    "autocomplete"     -> (() => api.get("/api/v1/movie/autocomplete?q=lov"))
  )

  "Every Movies API request" must {
    requests.foreach { case (name, request) =>
      s"answer $name in under ${limitMs.toInt} ms (95th percentile)" in {
        p95Of(name)(request) must be < limitMs
      }
    }
  }

  "The database" must {
    "have the indexes that keep the searches fast" in {
      val dsl = app.injector.instanceOf[DSLContext]
      val names = dsl
        .fetch("select indexname from pg_indexes where schemaname = 'public'")
        .asScala
        .map(_.get(0, classOf[String]))
        .toSet
      names must contain allOf (
        "genres_in_movies_movieid_idx",
        "stars_in_movies_movieid_idx",
        "movies_title_trgm_idx",
        "movies_director_trgm_idx",
        "stars_name_trgm_idx",
        "movies_title_fts_idx",
        "movies_title_sort_idx"
      )
    }
  }
}
