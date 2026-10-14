package integration

import org.scalatestplus.play.PlaySpec
import org.scalatestplus.play.guice.GuiceOneAppPerSuite
import play.api.libs.json._
import play.api.test.Helpers._
import support.ApiClient

/** Integration tests for the Movies API (Phase 3).
  *
  * The whole application is started (router, controller, model, jOOQ) and the requests go to the real PostgreSQL
  * database loaded with DB/database-schema.sql and DB/data-loading.sql. The expected values are real facts of that
  * dataset (9052 movies, 23 genres, ...).
  *
  * The database settings come from DB_DRIVER, DB_URL, DB_USER and DB_PASSWORD (backend/.env locally, workflow variables
  * in CI). Until Phase 4 the endpoints answer 501, so the tests fail with "501 was not equal to 200".
  */
class MovieApiIntegrationSpec extends PlaySpec with GuiceOneAppPerSuite {

  implicit lazy val mat: org.apache.pekko.stream.Materializer = app.materializer

  private lazy val api = new ApiClient(app)

  private def ids(json: JsValue): Seq[String] = (json \ "movies").as[Seq[JsValue]].map(m => (m \ "id").as[String])
  private def titles(json: JsValue): Seq[String] =
    (json \ "movies").as[Seq[JsValue]].map(m => (m \ "title").as[String])

  "GET /api/v1/movie/genres" must {
    "return the 23 genres of the database" in {
      val result = api.get("/api/v1/movie/genres")
      status(result) mustBe OK
      val genres = contentAsJson(result).as[Seq[JsValue]]
      genres.size mustBe 23
      genres must contain(Json.obj("id" -> 1, "text" -> "Action"))
      genres must contain(Json.obj("id" -> 9, "text" -> "Drama"))
    }
  }

  "GET /api/v1/movie/movie/:movieID" must {
    "return Match Point with its director, rating, genres and stars" in {
      val result = api.get("/api/v1/movie/movie/tt0416320")
      status(result) mustBe OK
      val json = contentAsJson(result)
      (json \ "title").as[String] mustBe "Match Point"
      (json \ "year").as[Int] mustBe 2005
      (json \ "director").as[String] mustBe "Woody Allen"
      (json \ "rating").as[Double] mustBe 7.7
      (json \ "genres" \\ "text").map(_.as[String]) must contain allOf ("Romance", "Drama", "Thriller")
      (json \ "stars" \\ "name").map(_.as[String]) must contain allOf ("Matthew Goode", "Scarlett Johansson")
    }

    "answer 404 for a movie that does not exist" in {
      val result = api.get("/api/v1/movie/movie/tt0000000")
      status(result) mustBe NOT_FOUND
      contentAsJson(result) mustBe Json.obj("success" -> false, "error" -> "Movie not found")
    }
  }

  "GET /api/v1/movie/genre/:genre" must {
    "return the 7 Adult movies" in {
      val result = api.get("/api/v1/movie/genre/2")
      status(result) mustBe OK
      val json = contentAsJson(result)
      (json \ "totalCount").as[Int] mustBe 7
      ids(json).size mustBe 7
    }

    "return the first page of 12 Action movies out of 926" in {
      val json = contentAsJson(api.get("/api/v1/movie/genre/1?page=1&pageSize=12"))
      (json \ "totalCount").as[Int] mustBe 926
      ids(json).size mustBe 12
    }

    "return the last page with the 2 remaining Action movies" in {
      val json = contentAsJson(api.get("/api/v1/movie/genre/1?page=78&pageSize=12"))
      ids(json).size mustBe 2
    }

    "sort by title ascending and descending" in {
      val asc  = titles(contentAsJson(api.get("/api/v1/movie/genre/1?sortBy=title&sortOrder=asc")))
      val desc = titles(contentAsJson(api.get("/api/v1/movie/genre/1?sortBy=title&sortOrder=desc")))
      asc mustBe asc.sortBy(_.toLowerCase)
      desc mustBe desc.sortBy(_.toLowerCase).reverse
    }

    "sort by rating from the best rated" in {
      val ratings = (contentAsJson(api.get("/api/v1/movie/genre/1?sortBy=rating&sortOrder=desc")) \ "movies")
        .as[Seq[JsValue]]
        .map(m => (m \ "rating").as[Double])
      ratings mustBe ratings.sorted.reverse
    }

    "give different movies on different pages" in {
      val first  = ids(contentAsJson(api.get("/api/v1/movie/genre/1?page=1&pageSize=12")))
      val second = ids(contentAsJson(api.get("/api/v1/movie/genre/1?page=2&pageSize=12")))
      first.intersect(second) mustBe empty
    }
  }

  "GET /api/v1/movie/title/:title" must {
    "return the 597 movies whose title starts with A" in {
      val json = contentAsJson(api.get("/api/v1/movie/title/A"))
      (json \ "totalCount").as[Int] mustBe 597
      titles(json).foreach(_.toUpperCase must startWith("A"))
    }
  }

  "GET /api/v1/movie/star/:starID" must {
    "return Marlon Brando with his two movies" in {
      val result = api.get("/api/v1/movie/star/nm0000008")
      status(result) mustBe OK
      val json = contentAsJson(result)
      (json \ "name").as[String] mustBe "Marlon Brando"
      (json \ "birthYear").as[Int] mustBe 1924
      (json \ "movies" \\ "title").map(_.as[String]) must contain allOf ("Naqoyqatsi", "The Score")
    }

    "answer 404 for a star that does not exist" in {
      val result = api.get("/api/v1/movie/star/nm9999999")
      status(result) mustBe NOT_FOUND
      contentAsJson(result) mustBe Json.obj("error" -> "Star not found")
    }
  }

  "GET /api/v1/movie/fulltext" must {
    "find Match Point when searching for 'match point'" in {
      val result = api.get("/api/v1/movie/fulltext?q=match%20point")
      status(result) mustBe OK
      val json = contentAsJson(result)
      titles(json) must contain("Match Point")
      (json \ "totalCount").as[Int] mustBe 2
    }

    "answer 400 when the query is missing" in {
      val result = api.get("/api/v1/movie/fulltext")
      status(result) mustBe BAD_REQUEST
      contentAsJson(result) mustBe Json.obj("error" -> "Query is required")
    }
  }

  "GET /api/v1/movie/autocomplete" must {
    "suggest Casablanca Driver for 'casabl'" in {
      val result = api.get("/api/v1/movie/autocomplete?q=casabl")
      status(result) mustBe OK
      contentAsJson(result).as[Seq[JsValue]] must contain(
        Json.obj("id" -> "tt0381077", "title" -> "Casablanca Driver")
      )
    }

    "suggest at most 10 titles for 'mat'" in {
      val suggestions = contentAsJson(api.get("/api/v1/movie/autocomplete?q=mat")).as[Seq[JsValue]]
      suggestions must not be empty
      suggestions.size must be <= 10
    }

    "return an empty list for a query shorter than 3 characters" in {
      contentAsJson(api.get("/api/v1/movie/autocomplete?q=ma")) mustBe Json.arr()
    }

    "return an empty list for a title that is not in the database" in {
      contentAsJson(api.get("/api/v1/movie/autocomplete?q=inception")) mustBe Json.arr()
    }
  }

  "POST /api/v1/movie/search" must {
    "find the 4 movies directed by Woody Allen" in {
      val result = api.search(Json.obj("director" -> "woody allen"))
      status(result) mustBe OK
      (contentAsJson(result) \ "totalCount").as[Int] mustBe 4
    }

    "combine title, year and star" in {
      val result = api.search(Json.obj("title" -> "Match Point", "year" -> 2005, "star" -> "Scarlett Johansson"))
      status(result) mustBe OK
      ids(contentAsJson(result)) mustBe Seq("tt0416320")
    }

    "return nothing for a title that is not in the database" in {
      val json = contentAsJson(api.search(Json.obj("title" -> "Inception")))
      (json \ "totalCount").as[Int] mustBe 0
      ids(json) mustBe empty
    }

    "return the first page of 12 of all 9052 movies when no criteria are given" in {
      val json = contentAsJson(api.search(Json.obj()))
      (json \ "totalCount").as[Int] mustBe 9052
      ids(json).size mustBe 12
    }
  }
}
