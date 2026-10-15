package unit.controllers

import controllers.MovieController
import models._
import models.generated.tables.pojos.Genres
import org.apache.pekko.actor.ActorSystem
import org.apache.pekko.stream.Materializer
import org.scalatest.BeforeAndAfterAll
import org.scalatestplus.play.PlaySpec
import play.api.libs.json._
import play.api.mvc.Result
import play.api.test.Helpers._
import play.api.test.FakeRequest
import scala.concurrent.Future
import support._

/** Unit tests for MovieController (Phase 3, backend unit tests).
  *
  * The controller is created with in-memory fake models, so no database is needed. The tests describe what each
  * endpoint of the Movies API must answer, as documented in the Scaladoc of MovieController:
  *   - the status code and JSON shape of every response (200, 400, 404)
  *   - the defaults for page (1), pageSize (12), sortBy (title) and sortOrder (asc)
  *   - the paging/sorting parameters being passed on to the model
  *
  * Until Phase 4 every endpoint answers 501 Not Implemented, so these tests fail with "501 was not equal to 200".
  */
class MovieControllerSpec extends PlaySpec with BeforeAndAfterAll {

  implicit val system: ActorSystem = ActorSystem("movie-controller-spec")
  implicit val mat: Materializer   = Materializer.matFromSystem(system)

  override def afterAll(): Unit = system.terminate()

  private val first     = MovieTestData.matchPoint
  private val others    = (1 to 30).map(MovieTestData.synthetic).toList
  private val allMovies = first :: others

  private val genres = List(new Genres(5, "Biography"), new Genres(6, "Comedy"))

  /** The controller with fake models; `movies` is the whole content of the fake database. */
  private class Fixture(movies: List[MovieDetail] = allMovies) {
    val movieModel = new FakeMovieModel(movies)
    val controller = new MovieController(
      stubControllerComponents(),
      new FakeGenreModel(genres),
      movieModel,
      new FakeStarModel(List(MovieTestData.marlonBrando))
    )
  }

  private def get(action: play.api.mvc.Action[play.api.mvc.AnyContent], query: String = ""): Future[Result] =
    action(FakeRequest(GET, s"/x$query"))

  private def movieJson(m: MovieDetail): JsObject = Json.obj(
    "id"       -> m.id,
    "title"    -> m.title,
    "year"     -> m.year,
    "director" -> m.director,
    "rating"   -> m.rating,
    "genres"   -> JsArray(m.genres.map(g => Json.obj("id" -> g.id, "text" -> g.text))),
    "stars"    -> JsArray(m.stars.map(s => Json.obj("starID" -> s.starID, "name" -> s.name)))
  )

  "GET /api/v1/movie/movie/:movieID (movieDetail)" must {
    "answer 200 with the full movie" in new Fixture {
      val result = get(controller.movieDetail("tt0416320"))
      status(result) mustBe OK
      contentAsJson(result) mustBe movieJson(first)
    }

    "answer 404 with an error message when the movie does not exist" in new Fixture {
      val result = get(controller.movieDetail("tt0000000"))
      status(result) mustBe NOT_FOUND
      contentAsJson(result) mustBe Json.obj("success" -> false, "error" -> "Movie not found")
    }
  }

  "GET /api/v1/movie/genres (getGenres)" must {
    "answer 200 with every genre as { id, text }" in new Fixture {
      val result = get(controller.getGenres())
      status(result) mustBe OK
      contentAsJson(result) mustBe Json.arr(
        Json.obj("id" -> 5, "text" -> "Biography"),
        Json.obj("id" -> 6, "text" -> "Comedy")
      )
    }
  }

  "GET /api/v1/movie/genre/:genre (moviesByGenre)" must {
    "answer 200 with the first 12 movies of the genre and the total count" in new Fixture {
      val result = get(controller.moviesByGenre("6"))
      status(result) mustBe OK
      val json = contentAsJson(result)
      (json \ "totalCount").as[Int] mustBe 30
      (json \ "movies").as[Seq[JsValue]].map(m => (m \ "id").as[String]) mustBe
        others.sortBy(_.title).take(12).map(_.id)
    }

    "only return movies that have the genre" in new Fixture {
      val result = get(controller.moviesByGenre("18"))
      val json   = contentAsJson(result)
      (json \ "totalCount").as[Int] mustBe 1
      (json \ "movies").as[Seq[JsValue]] mustBe Seq(movieJson(first))
    }

    "pass page, pageSize, sortBy and sortOrder on to the model" in new Fixture {
      val result =
        get(controller.moviesByGenre("6"), "?page=2&pageSize=5&sortBy=rating&sortOrder=desc")
      status(result) mustBe OK
      movieModel.calls must contain(Call("findByGenreOptimized", List(6, 2, 5, "rating", "desc")))
    }

    "use page 1, 12 per page, sorted by title ascending when no paging is given" in new Fixture {
      status(get(controller.moviesByGenre("6"))) mustBe OK
      movieModel.calls must contain(Call("findByGenreOptimized", List(6, 1, 12, "title", "asc")))
    }

    "answer 200 with no movies for a genre without movies" in new Fixture {
      val result = get(controller.moviesByGenre("999"))
      status(result) mustBe OK
      contentAsJson(result) mustBe Json.obj("movies" -> Json.arr(), "totalCount" -> 0)
    }
  }

  "GET /api/v1/movie/title/:title (moviesByTitle)" must {
    "answer 200 with the movies whose title starts with the letter" in new Fixture {
      val result = get(controller.moviesByTitle("M"))
      status(result) mustBe OK
      val json = contentAsJson(result)
      (json \ "totalCount").as[Int] mustBe 1
      (json \ "movies").as[Seq[JsValue]].map(m => (m \ "title").as[String]).head mustBe "Match Point"
    }

    "pass the paging and sorting on to the model" in new Fixture {
      status(get(controller.moviesByTitle("S"), "?page=3&pageSize=10&sortBy=title&sortOrder=desc")) mustBe OK
      movieModel.calls must contain(Call("findByTitleOptimized", List("S", 3, 10, "title", "desc")))
    }

    "use page 1, 12 per page, sorted by title ascending when no paging is given" in new Fixture {
      status(get(controller.moviesByTitle("S"))) mustBe OK
      movieModel.calls must contain(Call("findByTitleOptimized", List("S", 1, 12, "title", "asc")))
    }
  }

  "GET /api/v1/movie/star/:starID (starDetail)" must {
    "answer 200 with the star and the filmography" in new Fixture {
      val result = get(controller.starDetail("nm0000008"))
      status(result) mustBe OK
      contentAsJson(result) mustBe Json.obj(
        "id"        -> "nm0000008",
        "name"      -> "Marlon Brando",
        "birthYear" -> 1924,
        "movies" -> Json.arr(
          Json.obj("id" -> "tt0145937", "title" -> "Naqoyqatsi"),
          Json.obj("id" -> "tt0227445", "title" -> "The Score")
        )
      )
    }

    "answer 404 with an error message when the star does not exist" in new Fixture {
      val result = get(controller.starDetail("nm9999999"))
      status(result) mustBe NOT_FOUND
      contentAsJson(result) mustBe Json.obj("error" -> "Star not found")
    }
  }

  "GET /api/v1/movie/fulltext (fullTextSearch)" must {
    "answer 200 with the matching movies and the total count" in new Fixture {
      val result = get(controller.fullTextSearch(), "?q=match")
      status(result) mustBe OK
      contentAsJson(result) mustBe Json.obj("movies" -> Json.arr(movieJson(first)), "totalCount" -> 1)
    }

    "use page 1 and 12 per page by default and pass page and pageSize on" in new Fixture {
      status(get(controller.fullTextSearch(), "?q=synthetic")) mustBe OK
      status(get(controller.fullTextSearch(), "?q=synthetic&page=2&pageSize=5")) mustBe OK
      movieModel.calls must contain(Call("fullTextSearch", List("synthetic", 1, 12)))
      movieModel.calls must contain(Call("fullTextSearch", List("synthetic", 2, 5)))
    }

    "answer 400 'Query is required' when q is missing" in new Fixture {
      val result = get(controller.fullTextSearch())
      status(result) mustBe BAD_REQUEST
      contentAsJson(result) mustBe Json.obj("error" -> "Query is required")
    }

    "answer 400 'Query is required' when q is empty" in new Fixture {
      val result = get(controller.fullTextSearch(), "?q=")
      status(result) mustBe BAD_REQUEST
      contentAsJson(result) mustBe Json.obj("error" -> "Query is required")
    }
  }

  "GET /api/v1/movie/autocomplete (autocomplete)" must {
    "answer 200 with { id, title } suggestions for a query of 3 or more characters" in new Fixture {
      val result = get(controller.autocomplete(), "?q=mat")
      status(result) mustBe OK
      contentAsJson(result) mustBe Json.arr(Json.obj("id" -> "tt0416320", "title" -> "Match Point"))
    }

    "answer 200 with at most 10 suggestions" in new Fixture {
      val json = contentAsJson(get(controller.autocomplete(), "?q=syn"))
      json.as[Seq[JsValue]].size must be <= 10
      json.as[Seq[JsValue]] must not be empty
    }

    "answer 200 with an empty list when the query is shorter than 3 characters" in new Fixture {
      val result = get(controller.autocomplete(), "?q=ma")
      status(result) mustBe OK
      contentAsJson(result) mustBe Json.arr()
    }

    "not query the database when the query is shorter than 3 characters" in new Fixture {
      status(get(controller.autocomplete(), "?q=ma")) mustBe OK
      movieModel.calls.map(_.method) must not contain "autocomplete"
    }

    "answer 200 with an empty list when q is missing" in new Fixture {
      val result = get(controller.autocomplete())
      status(result) mustBe OK
      contentAsJson(result) mustBe Json.arr()
    }
  }

  "POST /api/v1/movie/search (search)" must {
    def post(fixture: Fixture, search: JsObject): Future[Result] =
      fixture.controller.search()(FakeRequest(POST, "/x").withJsonBody(Json.obj("search" -> search)))

    "answer 200 with the movies matching the criteria and the total count" in new Fixture {
      val result = post(this, Json.obj("title" -> "Match", "year" -> 2005, "director" -> "Woody", "star" -> "Scarlett"))
      status(result) mustBe OK
      contentAsJson(result) mustBe Json.obj("movies" -> Json.arr(movieJson(first)), "totalCount" -> 1)
    }

    "answer 200 with no movies when nothing matches" in new Fixture {
      val result = post(this, Json.obj("title" -> "no such title"))
      status(result) mustBe OK
      contentAsJson(result) mustBe Json.obj("movies" -> Json.arr(), "totalCount" -> 0)
    }

    "pass the criteria, paging and sorting on to the model" in new Fixture {
      val body = Json.obj(
        "title"     -> "Match",
        "year"      -> 2005,
        "director"  -> "Woody",
        "star"      -> "Scarlett",
        "page"      -> 2,
        "pageSize"  -> 5,
        "sortBy"    -> "rating",
        "sortOrder" -> "desc"
      )
      status(post(this, body)) mustBe OK
      movieModel.calls must contain(
        Call("search", List("Match", Some(2005), "Woody", "Scarlett", 2, 5, "rating", "desc"))
      )
    }

    "ignore the criteria that are left out and use the default paging" in new Fixture {
      status(post(this, Json.obj("title" -> "Match"))) mustBe OK
      movieModel.calls must contain(Call("search", List("Match", None, "", "", 1, 12, "title", "asc")))
    }

    "return every movie, one page at a time, when no criteria are given" in new Fixture {
      val json = contentAsJson(post(this, Json.obj()))
      (json \ "totalCount").as[Int] mustBe allMovies.size
      (json \ "movies").as[Seq[JsValue]].size mustBe 12
    }
  }
}
