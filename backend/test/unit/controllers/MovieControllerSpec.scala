package unit.controllers

import auth.{CustomerAction, CustomerPrincipal, SessionStore, Sessions}
import controllers.MovieController
import models._
import models.generated.tables.pojos.Genres
import org.apache.pekko.actor.ActorSystem
import org.apache.pekko.stream.Materializer
import org.scalatest.BeforeAndAfterAll
import org.scalatestplus.play.PlaySpec
import play.api.Configuration
import play.api.libs.json._
import play.api.mvc.{BodyParsers, Cookie, Result}
import play.api.test.Helpers._
import play.api.test.FakeRequest
import scala.concurrent.Future
import support._
import support.MovieAssertions.expectJson

/** Tests MovieController with fake models, so no database is needed. One test per controller function, with all its
  * cases inside. They fail with 501 until the controller is written.
  */
class MovieControllerSpec extends PlaySpec with BeforeAndAfterAll {

  implicit val system: ActorSystem = ActorSystem("movie-controller-spec")
  implicit val mat: Materializer   = Materializer.matFromSystem(system)

  override def afterAll(): Unit = system.terminate()

  private val first     = MovieTestData.matchPoint
  private val others    = (1 to 30).map(MovieTestData.synthetic).toList
  private val allMovies = first :: others

  private val genres = List(new Genres(5, "Biography"), new Genres(6, "Comedy"))

  // Every Movies endpoint needs a customer session, so the requests below send the cookie of a live one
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

  /** The controller with fake models; `movies` is the whole content of the fake database. */
  private class Fixture(
    movies: List[MovieDetail] = allMovies,
    val recommendations: FakeRecommendationModel = new FakeRecommendationModel()
  ) {
    val movieModel = new FakeMovieModel(movies)
    val controller = new MovieController(
      components,
      customerAction,
      new FakeGenreModel(genres),
      movieModel,
      new FakeStarModel(List(MovieTestData.marlonBrando)),
      recommendations
    )
  }

  private def get(action: play.api.mvc.Action[play.api.mvc.AnyContent], query: String = ""): Future[Result] =
    action(FakeRequest(GET, s"/x$query").withCookies(sessionCookie))

  private def movieJson(m: MovieDetail): JsObject = Json.obj(
    "id"       -> m.id,
    "title"    -> m.title,
    "year"     -> m.year,
    "director" -> m.director,
    "rating"   -> m.rating,
    "genres"   -> JsArray(m.genres.map(g => Json.obj("id" -> g.id, "text" -> g.text))),
    "stars"    -> JsArray(m.stars.map(s => Json.obj("starID" -> s.starID, "name" -> s.name)))
  )

  private def ids(json: JsValue): Seq[String] = (json \ "movies").as[Seq[JsValue]].map(m => (m \ "id").as[String])

  "movieDetail (GET /api/v1/movie/movie/:movieID)" must {
    "answer 200 with the full movie, and 404 when the movie does not exist" in {
      val f = new Fixture()
      withClue("existing movie: ") {
        expectJson(get(f.controller.movieDetail("tt0416320")), OK, "movieDetail(tt0416320)") mustBe movieJson(first)
      }
      withClue("unknown movie: ") {
        expectJson(get(f.controller.movieDetail("tt0000000")), NOT_FOUND, "movieDetail(tt0000000)") mustBe
          Json.obj("success" -> false, "error" -> "Movie not found")
      }
    }
  }

  "movieDetail and the browsing history" must {
    "save the opened movie for the customer of the session, and nothing for an unknown movie" in {
      val f = new Fixture()
      expectJson(get(f.controller.movieDetail("tt0416320")), OK, "movieDetail(tt0416320)")
      f.recommendations.calls.toList mustBe List(Call("recordView", List(490001, "tt0416320")))
      expectJson(get(f.controller.movieDetail("tt0000000")), NOT_FOUND, "movieDetail(tt0000000)")
      f.recommendations.calls.toList mustBe List(Call("recordView", List(490001, "tt0416320")))
    }

    "still answer 200 with the movie when the history cannot be saved" in {
      val f = new Fixture(recommendations = new FakeRecommendationModel(failing = true))
      expectJson(get(f.controller.movieDetail("tt0416320")), OK, "movieDetail(tt0416320)") mustBe movieJson(first)
    }
  }

  "getGenres (GET /api/v1/movie/genres)" must {
    "answer 200 with every genre as { id, text }" in {
      val f = new Fixture()
      expectJson(get(f.controller.getGenres()), OK, "getGenres") mustBe Json.arr(
        Json.obj("id" -> 5, "text" -> "Biography"),
        Json.obj("id" -> 6, "text" -> "Comedy")
      )
    }
  }

  "moviesByGenre (GET /api/v1/movie/genre/:genre)" must {
    "list the movies of a genre with the total count, the default paging and the given paging" in {
      withClue("first page of a genre: ") {
        val f    = new Fixture()
        val json = expectJson(get(f.controller.moviesByGenre("6")), OK, "moviesByGenre(6)")
        (json \ "totalCount").as[Int] mustBe 30
        ids(json) mustBe others.sortBy(_.title).take(12).map(_.id)
        f.movieModel.calls must contain(Call("findByGenreOptimized", List(6, 1, 12, "title", "asc")))
      }
      withClue("only the movies that have the genre: ") {
        val json = expectJson(get(new Fixture().controller.moviesByGenre("18")), OK, "moviesByGenre(18)")
        (json \ "totalCount").as[Int] mustBe 1
        (json \ "movies").as[Seq[JsValue]] mustBe Seq(movieJson(first))
      }
      withClue("page, pageSize, sortBy and sortOrder are passed on to the model: ") {
        val f = new Fixture()
        expectJson(
          get(f.controller.moviesByGenre("6"), "?page=2&pageSize=5&sortBy=rating&sortOrder=desc"),
          OK,
          "moviesByGenre(6) with paging"
        )
        f.movieModel.calls must contain(Call("findByGenreOptimized", List(6, 2, 5, "rating", "desc")))
      }
      withClue("a genre without movies: ") {
        expectJson(get(new Fixture().controller.moviesByGenre("999")), OK, "moviesByGenre(999)") mustBe
          Json.obj("movies" -> Json.arr(), "totalCount" -> 0)
      }
    }
  }

  "moviesByTitle (GET /api/v1/movie/title/:title)" must {
    "list the movies whose title starts with the letter, with the default paging and the given paging" in {
      withClue("title starting with M: ") {
        val json = expectJson(get(new Fixture().controller.moviesByTitle("M")), OK, "moviesByTitle(M)")
        (json \ "totalCount").as[Int] mustBe 1
        (json \ "movies").as[Seq[JsValue]].map(m => (m \ "title").as[String]) mustBe Seq("Match Point")
      }
      withClue("default paging: ") {
        val f = new Fixture()
        expectJson(get(f.controller.moviesByTitle("S")), OK, "moviesByTitle(S)")
        f.movieModel.calls must contain(Call("findByTitleOptimized", List("S", 1, 12, "title", "asc")))
      }
      withClue("paging and sorting are passed on to the model: ") {
        val f = new Fixture()
        expectJson(
          get(f.controller.moviesByTitle("S"), "?page=3&pageSize=10&sortBy=title&sortOrder=desc"),
          OK,
          "moviesByTitle(S) with paging"
        )
        f.movieModel.calls must contain(Call("findByTitleOptimized", List("S", 3, 10, "title", "desc")))
      }
    }
  }

  "starDetail (GET /api/v1/movie/star/:starID)" must {
    "answer 200 with the star and the filmography, and 404 when the star does not exist" in {
      val f = new Fixture()
      withClue("existing star: ") {
        expectJson(get(f.controller.starDetail("nm0000008")), OK, "starDetail(nm0000008)") mustBe Json.obj(
          "id"        -> "nm0000008",
          "name"      -> "Marlon Brando",
          "birthYear" -> 1924,
          "movies" -> Json.arr(
            Json.obj("id" -> "tt0145937", "title" -> "Naqoyqatsi"),
            Json.obj("id" -> "tt0227445", "title" -> "The Score")
          )
        )
      }
      withClue("unknown star: ") {
        expectJson(get(f.controller.starDetail("nm9999999")), NOT_FOUND, "starDetail(nm9999999)") mustBe
          Json.obj("error" -> "Star not found")
      }
    }
  }

  "fullTextSearch (GET /api/v1/movie/fulltext)" must {
    "answer with the matching movies and the paging, and 400 when the query is missing or empty" in {
      withClue("matching movies: ") {
        val json = expectJson(get(new Fixture().controller.fullTextSearch(), "?q=match"), OK, "fullTextSearch(match)")
        json mustBe Json.obj("movies" -> Json.arr(movieJson(first)), "totalCount" -> 1)
      }
      withClue("default paging and given paging: ") {
        val f = new Fixture()
        expectJson(get(f.controller.fullTextSearch(), "?q=synthetic"), OK, "fullTextSearch(synthetic)")
        expectJson(
          get(f.controller.fullTextSearch(), "?q=synthetic&page=2&pageSize=5"),
          OK,
          "fullTextSearch(synthetic) with paging"
        )
        f.movieModel.calls must contain(Call("fullTextSearch", List("synthetic", 1, 12)))
        f.movieModel.calls must contain(Call("fullTextSearch", List("synthetic", 2, 5)))
      }
      withClue("missing query: ") {
        expectJson(get(new Fixture().controller.fullTextSearch()), BAD_REQUEST, "fullTextSearch()") mustBe
          Json.obj("error" -> "Query is required")
      }
      withClue("empty query: ") {
        expectJson(get(new Fixture().controller.fullTextSearch(), "?q="), BAD_REQUEST, "fullTextSearch(q=)") mustBe
          Json.obj("error" -> "Query is required")
      }
    }
  }

  "autocomplete (GET /api/v1/movie/autocomplete)" must {
    "suggest titles for 3 or more characters, and answer an empty list for a short or missing query" in {
      withClue("3 or more characters: ") {
        expectJson(get(new Fixture().controller.autocomplete(), "?q=mat"), OK, "autocomplete(mat)") mustBe
          Json.arr(Json.obj("id" -> "tt0416320", "title" -> "Match Point"))
      }
      withClue("at most 10 suggestions: ") {
        val suggestions = expectJson(get(new Fixture().controller.autocomplete(), "?q=syn"), OK, "autocomplete(syn)")
          .as[Seq[JsValue]]
        suggestions must not be empty
        suggestions.size must be <= 10
      }
      withClue("shorter than 3 characters: ") {
        val f = new Fixture()
        expectJson(get(f.controller.autocomplete(), "?q=ma"), OK, "autocomplete(ma)") mustBe Json.arr()
        f.movieModel.calls.map(_.method) must not contain "autocomplete"
      }
      withClue("missing query: ") {
        expectJson(get(new Fixture().controller.autocomplete()), OK, "autocomplete()") mustBe Json.arr()
      }
    }
  }

  "search (POST /api/v1/movie/search)" must {
    def post(f: Fixture, search: JsObject): Future[Result] =
      f.controller.search()(
        FakeRequest(POST, "/x").withJsonBody(Json.obj("search" -> search)).withCookies(sessionCookie)
      )

    "answer with the movies matching the criteria, pass the criteria on, and use the defaults for what is left out" in {
      withClue("all criteria: ") {
        val json = expectJson(
          post(
            new Fixture(),
            Json.obj("title" -> "Match", "year" -> 2005, "director" -> "Woody", "star" -> "Scarlett")
          ),
          OK,
          "search with all criteria"
        )
        json mustBe Json.obj("movies" -> Json.arr(movieJson(first)), "totalCount" -> 1)
      }
      withClue("nothing matches: ") {
        expectJson(post(new Fixture(), Json.obj("title" -> "no such title")), OK, "search(no such title)") mustBe
          Json.obj("movies" -> Json.arr(), "totalCount" -> 0)
      }
      withClue("criteria, paging and sorting are passed on to the model: ") {
        val f = new Fixture()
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
        expectJson(post(f, body), OK, "search with paging")
        f.movieModel.calls must contain(
          Call("search", List("Match", Some(2005), "Woody", "Scarlett", 2, 5, "rating", "desc"))
        )
      }
      withClue("criteria left out use the default paging: ") {
        val f = new Fixture()
        expectJson(post(f, Json.obj("title" -> "Match")), OK, "search(title only)")
        f.movieModel.calls must contain(Call("search", List("Match", None, "", "", 1, 12, "title", "asc")))
      }
      withClue("no criteria returns every movie, one page at a time: ") {
        val json = expectJson(post(new Fixture(), Json.obj()), OK, "search with no criteria")
        (json \ "totalCount").as[Int] mustBe allMovies.size
        ids(json).size mustBe 12
      }
    }
  }
  "Every Movies action" must {
    "answer 401 'Not authenticated' without a customer session, and never ask the model" in {
      val f            = new Fixture()
      val c            = f.controller
      val unauthorized = Json.obj("error" -> "Not authenticated")
      val gets = Seq(
        "movieDetail"    -> c.movieDetail("tt0416320"),
        "getGenres"      -> c.getGenres(),
        "moviesByGenre"  -> c.moviesByGenre("5"),
        "moviesByTitle"  -> c.moviesByTitle("A"),
        "starDetail"     -> c.starDetail("nm0000008"),
        "fullTextSearch" -> c.fullTextSearch(),
        "autocomplete"   -> c.autocomplete()
      )
      gets.foreach { case (name, action) =>
        withClue(s"$name: ") {
          val result = action(FakeRequest(GET, "/x?q=match"))
          status(result) mustBe UNAUTHORIZED
          contentAsJson(result) mustBe unauthorized
        }
      }
      withClue("search: ") {
        val body   = Json.obj("search" -> Json.obj("title" -> "Match"))
        val result = c.search()(FakeRequest(POST, "/x").withJsonBody(body))
        status(result) mustBe UNAUTHORIZED
        contentAsJson(result) mustBe unauthorized
      }
      f.movieModel.calls mustBe empty
    }

    "answer 401 for a session id that does not exist" in {
      val forged = Cookie(Sessions.CustomerCookie, "forged-session-id")
      val result = new Fixture().controller.getGenres()(FakeRequest(GET, "/x").withCookies(forged))
      status(result) mustBe UNAUTHORIZED
    }
  }
}
