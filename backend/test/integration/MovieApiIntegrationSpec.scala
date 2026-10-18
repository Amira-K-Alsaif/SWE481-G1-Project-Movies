package integration

import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerSuite
import play.api.libs.json._
import play.api.test.Helpers._
import support.ApiClient
import support.MovieAssertions.expectJson

/** Integration tests for the Movies API (Phase 3).
  *
  * The whole application is started (router, controller, model, jOOQ) and the requests go to the real PostgreSQL
  * database loaded with DB/database-schema.sql and DB/data-loading.sql. The expected values are real facts of that
  * dataset (9052 movies, 23 genres, ...).
  *
  * There is one test per endpoint; each test goes through all the cases of that endpoint. The database settings come
  * from DB_DRIVER, DB_URL, DB_USER and DB_PASSWORD (backend/.env locally, workflow variables in CI). Until Phase 4 the
  * endpoints answer 501, so the tests fail with "... must answer 200, got 501".
  */
class MovieApiIntegrationSpec extends PlaySpec with GuiceOneAppPerSuite {

  implicit lazy val mat: org.apache.pekko.stream.Materializer = app.materializer

  private lazy val api = new ApiClient(app)

  private def ids(json: JsValue): Seq[String] = (json \ "movies").as[Seq[JsValue]].map(m => (m \ "id").as[String])
  private def titles(json: JsValue): Seq[String] =
    (json \ "movies").as[Seq[JsValue]].map(m => (m \ "title").as[String])

  private def getJson(url: String, expected: Int = OK): JsValue = expectJson(api.get(url), expected, s"GET $url")

  private def searchJson(criteria: JsObject): JsValue =
    expectJson(api.search(criteria), OK, s"POST /api/v1/movie/search $criteria")

  "GET /api/v1/movie/genres" must {
    "return the 23 genres of the database" in {
      val genres = getJson("/api/v1/movie/genres").as[Seq[JsValue]]
      genres.size mustBe 23
      genres must contain(Json.obj("id" -> 1, "text" -> "Action"))
      genres must contain(Json.obj("id" -> 9, "text" -> "Drama"))
    }
  }

  "GET /api/v1/movie/movie/:movieID" must {
    "return Match Point with its details, and answer 404 for a movie that does not exist" in {
      withClue("existing movie: ") {
        val json = getJson("/api/v1/movie/movie/tt0416320")
        (json \ "title").as[String] mustBe "Match Point"
        (json \ "year").as[Int] mustBe 2005
        (json \ "director").as[String] mustBe "Woody Allen"
        (json \ "rating").as[Double] mustBe 7.7
        (json \ "genres" \\ "text").map(_.as[String]) must contain allOf ("Romance", "Drama", "Thriller")
        (json \ "stars" \\ "name").map(_.as[String]) must contain allOf ("Matthew Goode", "Scarlett Johansson")
      }
      withClue("unknown movie: ") {
        getJson("/api/v1/movie/movie/tt0000000", NOT_FOUND) mustBe
          Json.obj("success" -> false, "error" -> "Movie not found")
      }
    }
  }

  "GET /api/v1/movie/genre/:genre" must {
    "list the movies of a genre with the total count, the paging and the sorting" in {
      withClue("genre with 7 movies: ") {
        val json = getJson("/api/v1/movie/genre/2")
        (json \ "totalCount").as[Int] mustBe 7
        ids(json).size mustBe 7
      }
      withClue("first page of 12 out of 926: ") {
        val json = getJson("/api/v1/movie/genre/1?page=1&pageSize=12")
        (json \ "totalCount").as[Int] mustBe 926
        ids(json).size mustBe 12
      }
      withClue("last page with the 2 remaining movies: ") {
        ids(getJson("/api/v1/movie/genre/1?page=78&pageSize=12")).size mustBe 2
      }
      withClue("sort by title: ") {
        val asc  = titles(getJson("/api/v1/movie/genre/1?sortBy=title&sortOrder=asc"))
        val desc = titles(getJson("/api/v1/movie/genre/1?sortBy=title&sortOrder=desc"))
        asc mustBe asc.sortBy(_.toLowerCase)
        desc mustBe desc.sortBy(_.toLowerCase).reverse
      }
      withClue("sort by rating from the best rated: ") {
        val ratings = (getJson("/api/v1/movie/genre/1?sortBy=rating&sortOrder=desc") \ "movies")
          .as[Seq[JsValue]]
          .map(m => (m \ "rating").as[Double])
        ratings mustBe ratings.sorted.reverse
      }
      withClue("different pages give different movies: ") {
        val first  = ids(getJson("/api/v1/movie/genre/1?page=1&pageSize=12"))
        val second = ids(getJson("/api/v1/movie/genre/1?page=2&pageSize=12"))
        first.intersect(second) mustBe empty
      }
    }
  }

  "GET /api/v1/movie/title/:title" must {
    "return the 597 movies whose title starts with A" in {
      val json = getJson("/api/v1/movie/title/A")
      (json \ "totalCount").as[Int] mustBe 597
      titles(json).foreach(_.toUpperCase must startWith("A"))
    }
  }

  "GET /api/v1/movie/star/:starID" must {
    "return Marlon Brando with his two movies, and answer 404 for a star that does not exist" in {
      withClue("existing star: ") {
        val json = getJson("/api/v1/movie/star/nm0000008")
        (json \ "name").as[String] mustBe "Marlon Brando"
        (json \ "birthYear").as[Int] mustBe 1924
        (json \ "movies" \\ "title").map(_.as[String]) must contain allOf ("Naqoyqatsi", "The Score")
      }
      withClue("unknown star: ") {
        getJson("/api/v1/movie/star/nm9999999", NOT_FOUND) mustBe Json.obj("error" -> "Star not found")
      }
    }
  }

  "GET /api/v1/movie/fulltext" must {
    "find Match Point for 'match point', and answer 400 when the query is missing" in {
      withClue("existing title: ") {
        val json = getJson("/api/v1/movie/fulltext?q=match%20point")
        titles(json) must contain("Match Point")
        (json \ "totalCount").as[Int] mustBe 2
      }
      withClue("missing query: ") {
        getJson("/api/v1/movie/fulltext", BAD_REQUEST) mustBe Json.obj("error" -> "Query is required")
      }
    }
  }

  "GET /api/v1/movie/autocomplete" must {
    "suggest titles for 3 or more characters, and answer an empty list for a short query or an unknown title" in {
      withClue("'casabl': ") {
        getJson("/api/v1/movie/autocomplete?q=casabl").as[Seq[JsValue]] must contain(
          Json.obj("id" -> "tt0381077", "title" -> "Casablanca Driver")
        )
      }
      withClue("at most 10 suggestions for 'mat': ") {
        val suggestions = getJson("/api/v1/movie/autocomplete?q=mat").as[Seq[JsValue]]
        suggestions must not be empty
        suggestions.size must be <= 10
      }
      withClue("query shorter than 3 characters: ") {
        getJson("/api/v1/movie/autocomplete?q=ma") mustBe Json.arr()
      }
      withClue("title that is not in the database: ") {
        getJson("/api/v1/movie/autocomplete?q=inception") mustBe Json.arr()
      }
    }
  }

  "POST /api/v1/movie/search" must {
    "search by the criteria, alone or combined, and return all movies when there are none" in {
      withClue("director: ") {
        (searchJson(Json.obj("director" -> "woody allen")) \ "totalCount").as[Int] mustBe 4
      }
      withClue("title, year and star combined: ") {
        val json = searchJson(Json.obj("title" -> "Match Point", "year" -> 2005, "star" -> "Scarlett Johansson"))
        ids(json) mustBe Seq("tt0416320")
      }
      withClue("title that is not in the database: ") {
        val json = searchJson(Json.obj("title" -> "Inception"))
        (json \ "totalCount").as[Int] mustBe 0
        ids(json) mustBe empty
      }
      withClue("no criteria, first page of 12 of all 9052 movies: ") {
        val json = searchJson(Json.obj())
        (json \ "totalCount").as[Int] mustBe 9052
        ids(json).size mustBe 12
      }
    }
  }
}
