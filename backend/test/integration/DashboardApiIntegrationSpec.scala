package integration

import java.sql.{Connection, DriverManager}
import org.jooq.SQLDialect
import org.jooq.impl.DSL
import org.scalatest.BeforeAndAfterAll
import org.scalatestplus.play.PlaySpec
import play.api.Application
import play.api.libs.json._
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.Await
import scala.concurrent.duration._
import support._

/** Integration tests for the Dashboard API on the real PostgreSQL database: route, DashboardController, EmployeeModel,
  * XmlImportModel and jOOQ. The employee is classta@email.edu / classta (DB/database-schema.sql). The database settings
  * come from DB_URL, DB_USER and DB_PASSWORD.
  *
  * Rows written by the tests start with "P3T" (forms) or "P3X" (XML import) and are deleted after each test.
  */
class DashboardApiIntegrationSpec extends PlaySpec with BeforeAndAfterAll with AuthSteps {

  private var connection: Connection = _
  private var app: Application       = _

  override def beforeAll(): Unit = {
    val env = sys.env
    connection = DriverManager.getConnection(env("DB_URL"), env("DB_USER"), env("DB_PASSWORD"))
    cleanup()
    app = TestApp.build(DSL.using(connection, SQLDialect.POSTGRES))
  }

  override def afterAll(): Unit = {
    if (app != null) Await.result(app.stop(), 30.seconds)
    if (connection != null) { cleanup(); connection.close() }
  }

  private def cleanup(): Unit = {
    DashboardDb.cleanup(connection, "P3T")
    DashboardDb.cleanup(connection, "P3X")
  }

  /** Runs `test` with a browser logged in as the employee, then deletes the rows the test wrote. */
  private def asEmployee[T](test: ApiClient => T): T = {
    val b = new ApiClient(app)
    try {
      loginAsEmployee(b)
      test(b)
    } finally cleanup()
  }

  private def count(sql: String, params: String*): Int = DashboardDb.queryInt(connection, sql, params: _*)

  private val tables = Set(
    "movies",
    "stars",
    "stars_in_movies",
    "genres",
    "genres_in_movies",
    "creditcards",
    "customers",
    "sales",
    "ratings",
    "employees"
  )

  "POST /api/v1/dashboard/login with the real database" must {
    "answer 200 with the employee of the employees table" in {
      val b = new ApiClient(app)
      import b.mat
      Answer.json(loginAsEmployee(b)) mustBe Json.obj("email" -> "classta@email.edu", "fullname" -> "TA CS122B")
    }

    "answer 401 for a customer's email and password" in {
      val b = new ApiClient(app)
      import b.mat
      Answer.status(b.requestJson(POST, dashLogin, credentials("jbrown@ics185.edu", "keyboard"))) mustBe UNAUTHORIZED
    }

    "treat SQL injection as data: no login, and the employees table is unchanged" in {
      val b = new ApiClient(app)
      import b.mat
      Answer.status(b.requestJson(POST, dashLogin, credentials("classta@email.edu' --", "x"))) mustBe UNAUTHORIZED
      Answer.status(
        b.requestJson(POST, dashLogin, credentials("x'; DROP TABLE employees; --", "x"))
      ) mustBe UNAUTHORIZED
      count("SELECT COUNT(*) FROM employees") mustBe 1
    }
  }

  "GET /api/v1/dashboard/authenticate and POST /api/v1/dashboard/logout with the real database" must {
    "follow the session: login -> authenticate 200 -> logout -> authenticate 401" in {
      val b = new ApiClient(app)
      import b.mat
      loginAsEmployee(b)
      Answer.status(b.request(GET, dashAuthenticate)) mustBe OK
      Answer.status(b.request(POST, dashLogout)) mustBe OK
      Answer.status(b.request(GET, dashAuthenticate)) mustBe UNAUTHORIZED
    }

    "refuse a customer session" in {
      val b = new ApiClient(app)
      import b.mat
      loginAsCustomer(b)
      Answer.status(b.request(GET, dashAuthenticate)) mustBe UNAUTHORIZED
    }
  }

  "GET /api/v1/dashboard/metadata with the real database" must {
    "answer 200 with every table of the database and its columns and types" in asEmployee { b =>
      import b.mat
      val result = b.request(GET, dashMetadata)
      Answer.status(result) mustBe OK
      val byTable = Answer
        .json(result)
        .as[Seq[JsValue]]
        .map { t =>
          (t \ "table").as[String] -> (t \ "columns")
            .as[Seq[JsValue]]
            .map(c => (c \ "name").as[String] -> (c \ "type").as[String])
            .toMap
        }
        .toMap
      byTable.keySet mustBe tables
      byTable("movies") mustBe Map(
        "id"       -> "character varying",
        "title"    -> "character varying",
        "year"     -> "integer",
        "director" -> "character varying"
      )
      byTable("stars") mustBe Map("id" -> "character varying", "name" -> "character varying", "birthyear" -> "integer")
      byTable("employees").keySet mustBe Set("email", "password", "fullname")
    }

    "answer 401 without a session" in {
      val b = new ApiClient(app)
      import b.mat
      Answer.status(b.request(GET, dashMetadata)) mustBe UNAUTHORIZED
    }
  }

  "POST /api/v1/dashboard/star with the real database" must {
    "insert a star with a birth year and return its id" in asEmployee { b =>
      import b.mat
      val result = b.requestJson(POST, dashStar, Json.obj("name" -> "P3T Star One", "birthYear" -> 1990))
      Answer.status(result) mustBe OK
      val id = (Answer.json(result) \ "id").as[String]
      count("SELECT COUNT(*) FROM stars WHERE id = ? AND name = 'P3T Star One' AND birthYear = 1990", id) mustBe 1
    }

    "insert a star without a birth year (birthYear is NULL)" in asEmployee { b =>
      import b.mat
      val result = b.requestJson(POST, dashStar, Json.obj("name" -> "P3T Star Two"))
      Answer.status(result) mustBe OK
      val id = (Answer.json(result) \ "id").as[String]
      count("SELECT COUNT(*) FROM stars WHERE id = ? AND birthYear IS NULL", id) mustBe 1
    }

    "give every new star a new id" in asEmployee { b =>
      import b.mat
      val ids =
        (1 to 3).map(i =>
          (Answer.json(b.requestJson(POST, dashStar, Json.obj("name" -> s"P3T Star $i"))) \ "id").as[String]
        )
      ids.distinct.size mustBe 3
    }

    "store an SQL-injection-like name as plain text" in asEmployee { b =>
      import b.mat
      val name = "P3T'); DROP TABLE stars; --"
      Answer.status(b.requestJson(POST, dashStar, Json.obj("name" -> name))) mustBe OK
      DashboardDb.tableExists(connection, "stars") mustBe true
      count("SELECT COUNT(*) FROM stars WHERE name = ?", name) mustBe 1
    }

    "insert nothing for a missing name" in asEmployee { b =>
      import b.mat
      val before = count("SELECT COUNT(*) FROM stars")
      Answer.status(b.requestJson(POST, dashStar, Json.obj("birthYear" -> 1990))) mustBe BAD_REQUEST
      count("SELECT COUNT(*) FROM stars") mustBe before
    }

    "insert nothing for an invalid birth year" in asEmployee { b =>
      import b.mat
      val before = count("SELECT COUNT(*) FROM stars")
      val result = b.requestJson(POST, dashStar, Json.obj("name" -> "P3T Bad Birth Year", "birthYear" -> "abc"))
      withClue(s"expected 400 'Invalid birth year', got ${Answer.describe(result)}: ") {
        Answer.status(result) mustBe BAD_REQUEST
        Answer.json(result) mustBe Json.obj("error" -> "Invalid birth year")
      }
      count("SELECT COUNT(*) FROM stars") mustBe before
    }
  }

  "POST /api/v1/dashboard/movie with the real database" must {
    def movie(title: String, star: String, genre: String) = Json.obj(
      "title"     -> title,
      "year"      -> 2010,
      "director"  -> "P3T Director",
      "starName"  -> star,
      "genreName" -> genre
    )

    "create the movie, a new star and a new genre, and link them" in asEmployee { b =>
      import b.mat
      val result = b.requestJson(POST, dashMovie, movie("P3T Movie New", "P3T New Star", "P3T New Genre"))
      Answer.status(result) mustBe OK
      val id = (Answer.json(result) \ "id").as[String]
      count("SELECT COUNT(*) FROM movies WHERE id = ? AND title = 'P3T Movie New' AND year = 2010", id) mustBe 1
      count("SELECT COUNT(*) FROM stars WHERE name = 'P3T New Star'") mustBe 1
      count("SELECT COUNT(*) FROM genres WHERE name = 'P3T New Genre'") mustBe 1
      count(
        "SELECT COUNT(*) FROM stars_in_movies sm JOIN stars s ON s.id = sm.starId WHERE sm.movieId = ? AND s.name = 'P3T New Star'",
        id
      ) mustBe 1
      count(
        "SELECT COUNT(*) FROM genres_in_movies gm JOIN genres g ON g.id = gm.genreId WHERE gm.movieId = ? AND g.name = 'P3T New Genre'",
        id
      ) mustBe 1
    }

    "reuse an existing star and genre instead of creating them again" in asEmployee { b =>
      import b.mat
      val stars  = count("SELECT COUNT(*) FROM stars WHERE name = 'Marlon Brando'")
      val genres = count("SELECT COUNT(*) FROM genres WHERE name = 'Drama'")
      val result = b.requestJson(POST, dashMovie, movie("P3T Movie Existing", "Marlon Brando", "Drama"))
      Answer.status(result) mustBe OK
      val id = (Answer.json(result) \ "id").as[String]
      count("SELECT COUNT(*) FROM stars WHERE name = 'Marlon Brando'") mustBe stars
      count("SELECT COUNT(*) FROM genres WHERE name = 'Drama'") mustBe genres
      count("SELECT COUNT(*) FROM stars_in_movies WHERE movieId = ? AND starId = 'nm0000008'", id) mustBe 1
      count("SELECT COUNT(*) FROM genres_in_movies WHERE movieId = ? AND genreId = 9", id) mustBe 1
    }

    "make the new movie visible through the Movies API" in asEmployee { b =>
      import b.mat
      val result = b.requestJson(POST, dashMovie, movie("P3T Movie Visible", "P3T Visible Star", "Drama"))
      Answer.status(result) mustBe OK
      val id     = (Answer.json(result) \ "id").as[String]
      val detail = b.request(GET, s"/api/v1/movie/movie/$id")
      withClue(s"the movie added from the dashboard must be found, got ${Answer.describe(detail)}: ") {
        Answer.status(detail) mustBe OK
        (Answer.json(detail) \ "title").as[String] mustBe "P3T Movie Visible"
      }
    }

    "answer 409 'Movie already exists' for a duplicate movie and store nothing new" in asEmployee { b =>
      import b.mat
      Answer.status(b.requestJson(POST, dashMovie, movie("P3T Movie Twice", "P3T Twice Star", "Drama"))) mustBe OK
      val imdbMovie = Json.obj(
        "title"     -> "Match Point",
        "year"      -> 2005,
        "director"  -> "Woody Allen",
        "starName"  -> "P3T Never Created",
        "genreName" -> "P3T Never Created"
      )
      eachCase(
        "movie added twice from the dashboard" -> movie("P3T Movie Twice", "P3T Second Star", "Drama"),
        "movie of the IMDb data (Match Point, 2005, Woody Allen)" -> imdbMovie
      ) { body =>
        val title    = (body \ "title").as[String]
        val year     = (body \ "year").as[Int]
        val director = (body \ "director").as[String]
        val star     = (body \ "starName").as[String]
        val result   = b.requestJson(POST, dashMovie, body)
        withClue(s"expected 409 'Movie already exists', got ${Answer.describe(result)}: ") {
          Answer.status(result) mustBe CONFLICT
          Answer.json(result) mustBe Json.obj("error" -> "Movie already exists")
        }
        withClue(s"exactly one movie '$title' ($year, $director) must exist: ") {
          count(
            "SELECT COUNT(*) FROM movies WHERE title = ? AND year = CAST(? AS INTEGER) AND director = ?",
            title,
            year.toString,
            director
          ) mustBe 1
        }
        count("SELECT COUNT(*) FROM stars WHERE name = ?", star) mustBe 0
      }
    }

    "insert nothing for an invalid year or a missing field" in asEmployee { b =>
      import b.mat
      Answer.status(
        b.requestJson(POST, dashMovie, movie("P3T Bad Year", "P3T S", "P3T G") ++ Json.obj("year" -> "abc"))
      ) mustBe
        BAD_REQUEST
      Answer.status(
        b.requestJson(POST, dashMovie, movie("P3T No Director", "P3T S", "P3T G") - "director")
      ) mustBe BAD_REQUEST
      count("SELECT COUNT(*) FROM movies WHERE title LIKE 'P3T%'") mustBe 0
      count("SELECT COUNT(*) FROM stars WHERE name LIKE 'P3T%'") mustBe 0
    }
  }

  "POST /api/v1/dashboard/import with the real database" must {
    def upload(b: ApiClient) = b.send(FakeRequest(POST, dashImport).withMultipartFormDataBody(XmlFixtures.validForm))

    "insert the movies, stars, genres and links of the files and answer the summary" in asEmployee { b =>
      import b.mat
      val result = upload(b)
      Answer.status(result) mustBe OK
      val json = Answer.json(result)
      (json \ "moviesInserted").as[Int] mustBe 3
      (json \ "moviesSkipped").as[Int] mustBe 2
      (json \ "starsInserted").as[Int] mustBe 2
      (json \ "starsSkipped").as[Int] mustBe 1
      (json \ "genresInserted").as[Int] mustBe 1
      count("SELECT COUNT(*) FROM movies WHERE id LIKE 'P3X%'") mustBe 3
      count("SELECT COUNT(*) FROM stars WHERE name LIKE 'P3X Actor%'") mustBe 2
      count("SELECT COUNT(*) FROM genres WHERE name = 'P3X Genre'") mustBe 1
      count("SELECT COUNT(*) FROM stars_in_movies WHERE movieId LIKE 'P3X%'") mustBe 3
      count("SELECT COUNT(*) FROM genres_in_movies WHERE movieId LIKE 'P3X%'") mustBe 3
      count("SELECT COUNT(*) FROM movies WHERE id = 'tt0416320' AND title = 'Match Point'") mustBe 1
    }

    "skip everything the second time the same files are imported (no row inserted twice)" in asEmployee { b =>
      import b.mat
      Answer.status(upload(b)) mustBe OK
      val second = upload(b)
      Answer.status(second) mustBe OK
      (Answer.json(second) \ "moviesInserted").as[Int] mustBe 0
      (Answer.json(second) \ "starsInserted").as[Int] mustBe 0
      (Answer.json(second) \ "genresInserted").as[Int] mustBe 0
      count("SELECT COUNT(*) FROM movies WHERE id LIKE 'P3X%'") mustBe 3
      count("SELECT COUNT(*) FROM stars WHERE name LIKE 'P3X Actor%'") mustBe 2
      count("SELECT COUNT(*) FROM genres WHERE name = 'P3X Genre'") mustBe 1
    }

    "insert nothing for a malformed file" in asEmployee { b =>
      import b.mat
      val form =
        XmlFixtures.form(Some(XmlFixtures.validMains), Some(XmlFixtures.validActors), Some(XmlFixtures.malformed))
      Answer.status(b.send(FakeRequest(POST, dashImport).withMultipartFormDataBody(form))) mustBe BAD_REQUEST
      count("SELECT COUNT(*) FROM movies WHERE id LIKE 'P3X%'") mustBe 0
      count("SELECT COUNT(*) FROM stars WHERE name LIKE 'P3X%'") mustBe 0
    }
  }
}
