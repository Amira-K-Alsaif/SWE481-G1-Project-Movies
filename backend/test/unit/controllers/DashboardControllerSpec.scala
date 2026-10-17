package unit.controllers

import org.scalatestplus.play.PlaySpec
import play.api.libs.Files.TemporaryFile
import play.api.libs.json._
import play.api.mvc.MultipartFormData
import play.api.test.FakeRequest
import play.api.test.Helpers._
import support._

/** Unit tests of DashboardController: every endpoint under /api/v1/dashboard, one block per endpoint.
  *
  * The requests go through the real router and DashboardController with in-memory models (support.FakeEmployeeModel,
  * support.FakeXmlImportModel, support.FakeUserModel), so no database is needed. The session is followed like a browser
  * does (support.ApiClient), so the tests do not depend on how the session is stored. Expected answers come from the
  * DashboardController Scaladoc and the Phase 3 decisions:
  *   - login: 200 { email, fullname } or 401 { "error": "Invalid credentials" } (also for missing or empty fields)
  *   - logout: 200 { "success": true }
  *   - authenticate: 200 { email, fullname } or 401 { "error": "Not authenticated" }, also for a customer session; the
  *     employee and customer sessions are separate
  *   - star: 200 { success, id, message: "Star '<name>' added successfully" }, 400 { "error": "Star name is required" }
  *   - metadata: 200 [ { table, columns: [ { name, type } ] } ], grouped from EmployeeModel.getMetadata rows
  *     Map("table", "column", "type")
  *   - movie: 200 { success, id, message: "Movie '<title>' added successfully" }, 400 "All fields are required", 400
  *     "Invalid year", 409 "Movie already exists" (EmployeeModel.addMovie throws MovieAlreadyExistsException)
  *   - import: 200 { success, moviesInserted, moviesSkipped, genresInserted, starsInserted, starsSkipped, errorCount,
  *     errors }, 400 "Please upload all three files: mains, actors, casts", 400 "Invalid XML file"
  *   - star, metadata, movie and import answer 401 { "error": "Not authenticated" } without an employee session
  *
  * Until Phase 4 every endpoint answers 501 Not Implemented, so the tests fail with messages such as "employee login
  * must answer 200 and start a session, got 501: ...".
  */
class DashboardControllerSpec extends PlaySpec with AuthSteps {

  private val invalidCredentials = Json.obj("error" -> "Invalid credentials")
  private val employeeJson       = Json.obj("email" -> "classta@email.edu", "fullname" -> "TA CS122B")

  private def withApp[T](test: UserDashboardFixture => T): T =
    UserDashboardFixture.run(new UserDashboardFixture())(test)

  /** Checks that the login failed with 401 and that no employee session was started. */
  private def mustRefuseLogin(fixture: UserDashboardFixture, browser: ApiClient, body: JsValue): Unit = {
    import fixture.mat
    val result = browser.requestJson(POST, dashLogin, body)
    withClue(s"employee login must be refused with 401, got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe UNAUTHORIZED
      Answer.json(result) mustBe invalidCredentials
    }
    val check = browser.request(GET, dashAuthenticate)
    withClue(s"a refused login must not start a session, authenticate answered ${Answer.describe(check)}: ") {
      Answer.status(check) mustBe UNAUTHORIZED
    }
  }

  "POST /api/v1/dashboard/login" must {
    "answer 200 with the employee's email and full name" in withApp { f =>
      import f.mat
      Answer.json(loginAsEmployee(f.client())) mustBe employeeJson
    }

    "check exactly the email and password that were sent" in withApp { f =>
      loginAsEmployee(f.client())
      f.employees.calls must contain(Call("authenticate", List("classta@email.edu", "classta")))
    }

    "never return the password" in withApp { f =>
      import f.mat
      val body = Answer.body(loginAsEmployee(f.client()))
      body must not include "classta\""
      body.toLowerCase must not include "password"
    }

    "answer 401 'Invalid credentials' for a wrong password" in withApp { f =>
      mustRefuseLogin(f, f.client(), credentials(Accounts.employee.email, "wrong"))
    }

    "answer 401 'Invalid credentials' for an unknown email" in withApp { f =>
      mustRefuseLogin(f, f.client(), credentials("nobody@example.com", "classta"))
    }

    "answer 401 'Invalid credentials' for a customer's email and password" in withApp { f =>
      mustRefuseLogin(f, f.client(), credentials(Accounts.customer.email, Accounts.customerPassword))
    }

    "answer 401 'Invalid credentials' when the email is missing" in withApp { f =>
      mustRefuseLogin(f, f.client(), Json.obj("password" -> "classta"))
    }

    "answer 401 'Invalid credentials' when the password is missing" in withApp { f =>
      mustRefuseLogin(f, f.client(), Json.obj("email" -> Accounts.employee.email))
    }

    "answer 401 'Invalid credentials' when the email and password are empty" in withApp { f =>
      mustRefuseLogin(f, f.client(), credentials("", ""))
    }

    "treat SQL-injection-like input as plain data: refuse it and pass it unchanged to the model" in withApp { f =>
      val injection = "admin' --"
      mustRefuseLogin(f, f.client(), credentials(injection, "' OR 1=1 --"))
      f.employees.calls.map(_.args) must contain(List(injection, "' OR 1=1 --"))
    }
  }

  "POST /api/v1/dashboard/logout" must {
    "answer 200 { success: true } and end the employee session" in withApp { f =>
      import f.mat
      val browser = f.client()
      loginAsEmployee(browser)
      val result = browser.request(POST, dashLogout)
      Answer.status(result) mustBe OK
      Answer.json(result) mustBe Json.obj("success" -> true)

      val after = browser.request(GET, dashAuthenticate)
      withClue(s"after logout, authenticate must answer 401, got ${Answer.describe(after)}: ") {
        Answer.status(after) mustBe UNAUTHORIZED
        Answer.json(after) mustBe notAuthenticatedDashboard
      }
    }

    "answer 200 when nobody is logged in" in withApp { f =>
      import f.mat
      val result = f.client().request(POST, dashLogout)
      Answer.status(result) mustBe OK
      Answer.json(result) mustBe Json.obj("success" -> true)
    }

    "end only the employee session: the customer logged in on the same browser stays logged in" in withApp { f =>
      import f.mat
      val browser = f.client()
      loginAsCustomer(browser)
      loginAsEmployee(browser)
      Answer.status(browser.request(POST, dashLogout)) mustBe OK
      Answer.status(browser.request(GET, dashAuthenticate)) mustBe UNAUTHORIZED
      withClue("logging out of the dashboard must not log the customer out: ") {
        Answer.status(browser.request(GET, userAuthenticate)) mustBe OK
      }
    }
  }

  "GET /api/v1/dashboard/authenticate" must {
    "answer 401 { error: 'Not authenticated' } without a session" in withApp { f =>
      import f.mat
      val result = f.client().request(GET, dashAuthenticate)
      Answer.status(result) mustBe UNAUTHORIZED
      Answer.json(result) mustBe notAuthenticatedDashboard
    }

    "answer 200 with the email and full name of the logged-in employee" in withApp { f =>
      import f.mat
      val browser = f.client()
      loginAsEmployee(browser)
      val result = browser.request(GET, dashAuthenticate)
      Answer.status(result) mustBe OK
      Answer.json(result) mustBe employeeJson
    }

    "answer 401 for a customer session: a customer is not an employee" in withApp { f =>
      import f.mat
      val browser = f.client()
      loginAsCustomer(browser)
      val result = browser.request(GET, dashAuthenticate)
      Answer.status(result) mustBe UNAUTHORIZED
      Answer.json(result) mustBe notAuthenticatedDashboard
    }

    "keep the employee logged in when the customer of the same browser logs out" in withApp { f =>
      import f.mat
      val browser = f.client()
      loginAsEmployee(browser)
      loginAsCustomer(browser)
      Answer.status(browser.request(POST, userLogout)) mustBe OK
      withClue("logging out as a customer must not log the employee out: ") {
        Answer.status(browser.request(GET, dashAuthenticate)) mustBe OK
      }
    }
  }

  private def withEmployee[T](test: (UserDashboardFixture, ApiClient) => T): T =
    UserDashboardFixture.run(new UserDashboardFixture()) { f =>
      val browser = f.client()
      loginAsEmployee(browser)
      test(f, browser)
    }

  private def mustBeNameRequired(f: UserDashboardFixture, body: JsValue, browser: ApiClient): Unit = {
    import f.mat
    val result = browser.requestJson(POST, dashStar, body)
    withClue(s"expected 400 'Star name is required', got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe BAD_REQUEST
      Answer.json(result) mustBe Json.obj("error" -> "Star name is required")
    }
    f.employees.dataCalls mustBe empty
  }

  "POST /api/v1/dashboard/star" must {
    "answer 200 with the new star id and a message for a star with a birth year" in withEmployee { (f, browser) =>
      import f.mat
      val result = browser.requestJson(POST, dashStar, Json.obj("name" -> "John Doe", "birthYear" -> 1990))
      Answer.status(result) mustBe OK
      Answer.json(result) mustBe Json.obj(
        "success" -> true,
        "id"      -> f.employees.stars.keys.head,
        "message" -> "Star 'John Doe' added successfully"
      )
      f.employees.dataCalls mustBe List(Call("insertStar", List("John Doe", Some(1990))))
    }

    "insert a star without a birth year when birthYear is left out" in withEmployee { (f, browser) =>
      import f.mat
      val result = browser.requestJson(POST, dashStar, Json.obj("name" -> "Jane Doe"))
      Answer.status(result) mustBe OK
      (Answer.json(result) \ "success").as[Boolean] mustBe true
      f.employees.dataCalls mustBe List(Call("insertStar", List("Jane Doe", None)))
    }

    "insert a star without a birth year when birthYear is null" in withEmployee { (f, browser) =>
      import f.mat
      val result = browser.requestJson(POST, dashStar, Json.obj("name" -> "Jane Doe", "birthYear" -> JsNull))
      Answer.status(result) mustBe OK
      f.employees.dataCalls mustBe List(Call("insertStar", List("Jane Doe", None)))
    }

    "return the id given by the model, so the new star can be found" in withEmployee { (f, browser) =>
      import f.mat
      val first  = Answer.json(browser.requestJson(POST, dashStar, Json.obj("name" -> "Star A")))
      val second = Answer.json(browser.requestJson(POST, dashStar, Json.obj("name" -> "Star B")))
      List((first \ "id").as[String], (second \ "id").as[String]) mustBe f.employees.stars.keys.toList
    }

    "answer 400 'Star name is required' when the name is missing" in withEmployee { (f, browser) =>
      mustBeNameRequired(f, Json.obj("birthYear" -> 1990), browser)
    }

    "answer 400 'Star name is required' when the name is empty" in withEmployee { (f, browser) =>
      mustBeNameRequired(f, Json.obj("name" -> "", "birthYear" -> 1990), browser)
    }

    "answer 400 'Star name is required' when the name is only spaces" in withEmployee { (f, browser) =>
      mustBeNameRequired(f, Json.obj("name" -> "   "), browser)
    }

    "store SQL-injection-like names as plain text" in withEmployee { (f, browser) =>
      import f.mat
      val name   = "Robert'); DROP TABLE stars; --"
      val result = browser.requestJson(POST, dashStar, Json.obj("name" -> name))
      Answer.status(result) mustBe OK
      (Answer.json(result) \ "message").as[String] mustBe s"Star '$name' added successfully"
      f.employees.dataCalls mustBe List(Call("insertStar", List(name, None)))
    }

    "answer 401 'Not authenticated' without an employee session" in
      UserDashboardFixture.run(new UserDashboardFixture()) { f =>
        mustRequireEmployee(f)(_.requestJson(POST, dashStar, Json.obj("name" -> "John Doe", "birthYear" -> 1990)))
      }
  }

  private def column(name: String, kind: String) = Json.obj("name" -> name, "type" -> kind)

  "GET /api/v1/dashboard/metadata" must {
    "answer 200 with every table and its columns and types, grouped by table" in
      UserDashboardFixture.run(new UserDashboardFixture()) { f =>
        import f.mat
        val browser = f.client()
        loginAsEmployee(browser)
        val result = browser.request(GET, dashMetadata)
        Answer.status(result) mustBe OK
        Answer.json(result) mustBe Json.arr(
          Json.obj(
            "table" -> "movies",
            "columns" -> Json.arr(
              column("id", "character varying"),
              column("title", "character varying"),
              column("year", "integer"),
              column("director", "character varying")
            )
          ),
          Json.obj(
            "table" -> "stars",
            "columns" -> Json.arr(
              column("id", "character varying"),
              column("name", "character varying"),
              column("birthyear", "integer")
            )
          ),
          Json.obj(
            "table"   -> "genres",
            "columns" -> Json.arr(column("id", "integer"), column("name", "character varying"))
          )
        )
        f.employees.dataCalls mustBe List(Call("getMetadata", Nil))
      }

    "answer 200 with an empty list when the database has no tables" in
      UserDashboardFixture.run(new UserDashboardFixture(employees = new FakeEmployeeModel(metadata = Nil))) { f =>
        import f.mat
        val browser = f.client()
        loginAsEmployee(browser)
        val result = browser.request(GET, dashMetadata)
        Answer.status(result) mustBe OK
        Answer.json(result) mustBe Json.arr()
      }

    "answer 401 'Not authenticated' without an employee session" in
      UserDashboardFixture.run(new UserDashboardFixture()) { f =>
        mustRequireEmployee(f)(_.request(GET, dashMetadata))
      }
  }

  private val inception = Json.obj(
    "title"     -> "Inception",
    "year"      -> 2010,
    "director"  -> "Christopher Nolan",
    "starName"  -> "Leonardo DiCaprio",
    "genreName" -> "Sci-Fi"
  )

  private def mustRefuseMovie(f: UserDashboardFixture, browser: ApiClient, body: JsValue, error: String): Unit = {
    import f.mat
    val result = browser.requestJson(POST, dashMovie, body)
    withClue(s"expected 400 '$error' for $body, got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe BAD_REQUEST
      Answer.json(result) mustBe Json.obj("error" -> error)
    }
    withClue("an invalid movie must not reach the model: ") {
      f.employees.dataCalls mustBe empty
    }
  }

  "POST /api/v1/dashboard/movie" must {
    "answer 200 with the new movie id and a message, and add the movie with its star and genre" in withEmployee {
      (f, browser) =>
        import f.mat
        val result = browser.requestJson(POST, dashMovie, inception)
        Answer.status(result) mustBe OK
        Answer.json(result) mustBe Json.obj(
          "success" -> true,
          "id"      -> f.employees.movies.keys.head,
          "message" -> "Movie 'Inception' added successfully"
        )
        f.employees.dataCalls mustBe List(
          Call("addMovie", List("Inception", 2010, "Christopher Nolan", "Leonardo DiCaprio", "Sci-Fi"))
        )
    }

    "answer 409 'Movie already exists' for a movie with the same title, year and director" in withEmployee {
      (f, browser) =>
        import f.mat
        Answer.status(browser.requestJson(POST, dashMovie, inception)) mustBe OK
        val again =
          browser.requestJson(POST, dashMovie, inception ++ Json.obj("starName" -> "Other", "genreName" -> "Other"))
        withClue(s"expected 409, got ${Answer.describe(again)}: ") {
          Answer.status(again) mustBe CONFLICT
          Answer.json(again) mustBe Json.obj("error" -> "Movie already exists")
        }
        f.employees.movies.size mustBe 1
    }

    "accept the same title with another year or director (not a duplicate)" in withEmployee { (f, browser) =>
      import f.mat
      Answer.status(browser.requestJson(POST, dashMovie, inception)) mustBe OK
      Answer.status(browser.requestJson(POST, dashMovie, inception ++ Json.obj("year" -> 2011))) mustBe OK
      Answer.status(browser.requestJson(POST, dashMovie, inception ++ Json.obj("director" -> "Someone Else"))) mustBe OK
      f.employees.movies.size mustBe 3
    }

    for (field <- Seq("title", "year", "director", "starName", "genreName"))
      s"answer 400 'All fields are required' when $field is missing" in withEmployee { (f, browser) =>
        mustRefuseMovie(f, browser, inception - field, "All fields are required")
      }

    for (field <- Seq("title", "director", "starName", "genreName"))
      s"answer 400 'All fields are required' when $field is empty or blank" in withEmployee { (f, browser) =>
        mustRefuseMovie(f, browser, inception ++ Json.obj(field -> ""), "All fields are required")
        mustRefuseMovie(f, browser, inception ++ Json.obj(field -> "   "), "All fields are required")
      }

    "answer 400 'All fields are required' for an empty JSON object" in withEmployee { (f, browser) =>
      mustRefuseMovie(f, browser, Json.obj(), "All fields are required")
    }

    "answer 400 'Invalid year' when the year is text" in withEmployee { (f, browser) =>
      mustRefuseMovie(f, browser, inception ++ Json.obj("year" -> "twenty-ten"), "Invalid year")
    }

    "answer 400 'Invalid year' when the year is negative" in withEmployee { (f, browser) =>
      mustRefuseMovie(f, browser, inception ++ Json.obj("year" -> -2010), "Invalid year")
    }

    "answer 400 'Invalid year' when the year is not a whole number" in withEmployee { (f, browser) =>
      mustRefuseMovie(f, browser, inception ++ Json.obj("year" -> 2010.5), "Invalid year")
    }

    "store SQL-injection-like values as plain text" in withEmployee { (f, browser) =>
      import f.mat
      val title  = "Inception'; DELETE FROM movies; --"
      val result = browser.requestJson(POST, dashMovie, inception ++ Json.obj("title" -> title))
      Answer.status(result) mustBe OK
      (Answer.json(result) \ "message").as[String] mustBe s"Movie '$title' added successfully"
      f.employees.dataCalls.map(_.args.head) mustBe List(title)
    }

    "answer 401 'Not authenticated' without an employee session" in
      UserDashboardFixture.run(new UserDashboardFixture()) { f =>
        mustRequireEmployee(f)(_.requestJson(POST, dashMovie, inception))
      }
  }

  private def upload(browser: ApiClient, form: MultipartFormData[TemporaryFile]) =
    browser.send(FakeRequest(POST, dashImport).withMultipartFormDataBody(form))

  private def importOk(f: UserDashboardFixture, browser: ApiClient, form: MultipartFormData[TemporaryFile]): JsValue = {
    import f.mat
    val result = upload(browser, form)
    withClue(s"expected 200 with the import summary, got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe OK
    }
    Answer.json(result)
  }

  private def mustRefuseImport(
    f: UserDashboardFixture,
    browser: ApiClient,
    form: MultipartFormData[TemporaryFile],
    error: String
  ): Unit = {
    import f.mat
    val result = upload(browser, form)
    withClue(s"expected 400 '$error', got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe BAD_REQUEST
      Answer.json(result) mustBe Json.obj("error" -> error)
    }
    withClue("a refused import must not insert anything: ") {
      f.imports.insertedMovieIds mustBe empty
      f.imports.insertedStarNames mustBe empty
      f.imports.insertedGenreNames mustBe empty
    }
  }

  "POST /api/v1/dashboard/import" must {
    "answer 200 with the summary of a valid import" in withEmployee { (f, browser) =>
      val json = importOk(f, browser, XmlFixtures.validForm)
      (json \ "success").as[Boolean] mustBe true
      (json \ "moviesInserted").as[Int] mustBe 3
      (json \ "moviesSkipped").as[Int] mustBe 2
      (json \ "genresInserted").as[Int] mustBe 1
      (json \ "starsInserted").as[Int] mustBe 2
      (json \ "starsSkipped").as[Int] mustBe 1
      (json \ "errorCount").as[Int] mustBe 0
      (json \ "errors").as[Seq[String]] mustBe empty
    }

    "insert the new movies, stars and genre with their fields" in withEmployee { (f, browser) =>
      importOk(f, browser, XmlFixtures.validForm)
      f.imports.callsOf("insertMovie").map(_.args).toSet mustBe Set(
        List("P3X0001", "P3X Movie One", 2001, "P3X Director"),
        List("P3X0002", "P3X Movie Two", 2002, "P3X Director"),
        List("P3X0003", "P3X Movie Three", 2003, "P3X Director")
      )
      f.imports.insertedStarNames.toSet mustBe XmlFixtures.newStarNames
      f.imports.callsOf("insertStar").map(c => c.args(1) -> c.args(2)).toSet mustBe
        Set("P3X Actor One" -> Some(1970), "P3X Actor Two" -> None)
      f.imports.insertedGenreNames mustBe List(XmlFixtures.newGenreName)
    }

    "link every new movie to its genre and to its star" in withEmployee { (f, browser) =>
      importOk(f, browser, XmlFixtures.validForm)
      f.imports.callsOf("linkGenreToMovie").map(_.args(1)).toSet mustBe XmlFixtures.newMovieIds
      f.imports.callsOf("linkGenreToMovie").map(_.args.head) must contain(9) // existing "Drama"
      val starLinks = f.imports.callsOf("linkStarToMovie").map(c => c.args(1) -> c.args.head).toMap
      starLinks.keySet mustBe XmlFixtures.newMovieIds
      starLinks("P3X0003") mustBe "nm0000008" // existing "Marlon Brando" is reused, not inserted again
    }

    "skip duplicates: an existing movie, a movie listed twice and an existing star are never inserted" in withEmployee {
      (f, browser) =>
        importOk(f, browser, XmlFixtures.validForm)
        f.imports.insertedMovieIds must not contain "tt0416320"
        f.imports.insertedMovieIds.count(_ == "P3X0001") mustBe 1
        f.imports.insertedStarNames must not contain "Marlon Brando"
        f.imports.insertedGenreNames must not contain "Drama"
    }

    "report inconsistent entries in errors and still import the valid ones" in withEmployee { (f, browser) =>
      val json = importOk(
        f,
        browser,
        XmlFixtures.form(
          Some(XmlFixtures.inconsistentMains),
          Some(XmlFixtures.inconsistentActors),
          Some(XmlFixtures.inconsistentCasts)
        )
      )
      (json \ "moviesInserted").as[Int] mustBe 1
      (json \ "errorCount").as[Int] must be >= 2
      (json \ "errors").as[Seq[String]] must not be empty
      f.imports.insertedMovieIds mustBe List("P3X0001")
    }

    for (missing <- Seq("mains", "actors", "casts"))
      s"answer 400 'Please upload all three files' when the $missing file is missing" in withEmployee { (f, browser) =>
        val files = Map(
          "mains"  -> XmlFixtures.validMains,
          "actors" -> XmlFixtures.validActors,
          "casts"  -> XmlFixtures.validCasts
        ) - missing
        mustRefuseImport(
          f,
          browser,
          XmlFixtures.form(files.get("mains"), files.get("actors"), files.get("casts")),
          "Please upload all three files: mains, actors, casts"
        )
      }

    "answer 400 'Please upload all three files' when no file is sent" in withEmployee { (f, browser) =>
      mustRefuseImport(
        f,
        browser,
        XmlFixtures.form(None, None, None),
        "Please upload all three files: mains, actors, casts"
      )
    }

    for (broken <- Seq("mains", "actors", "casts"))
      s"answer 400 'Invalid XML file' when the $broken file is malformed XML" in withEmployee { (f, browser) =>
        val files = Map(
          "mains"  -> XmlFixtures.validMains,
          "actors" -> XmlFixtures.validActors,
          "casts"  -> XmlFixtures.validCasts
        ) + (broken -> XmlFixtures.malformed)
        mustRefuseImport(
          f,
          browser,
          XmlFixtures.form(files.get("mains"), files.get("actors"), files.get("casts")),
          "Invalid XML file"
        )
      }

    "answer 400 'Invalid XML file' when the files are not XML (plain text)" in withEmployee { (f, browser) =>
      val text = Some(XmlFixtures.notXml)
      mustRefuseImport(f, browser, XmlFixtures.form(text, text, text, ".txt", "text/plain"), "Invalid XML file")
    }

    "answer 400 'Invalid XML file' when the files are JSON" in withEmployee { (f, browser) =>
      val json = Some("""{"movies": []}""")
      mustRefuseImport(f, browser, XmlFixtures.form(json, json, json, ".json", "application/json"), "Invalid XML file")
    }

    "never read local files through an XML external entity (XXE)" in withEmployee { (f, browser) =>
      import f.mat
      val result = upload(
        browser,
        XmlFixtures.form(Some(XmlFixtures.xxeMains), Some(XmlFixtures.validActors), Some(XmlFixtures.validCasts))
      )
      withClue(s"expected a controlled answer (200 or 400), got ${Answer.describe(result)}: ") {
        Seq(OK, BAD_REQUEST) must contain(Answer.status(result))
      }
      Answer.body(result) must not include "root:"
      f.imports.callsOf("insertMovie").map(_.args(1).toString).filter(_.contains("root:")) mustBe empty
    }

    "answer 401 'Not authenticated' without an employee session" in
      UserDashboardFixture.run(new UserDashboardFixture()) { f =>
        mustRequireEmployee(f)(b => upload(b, XmlFixtures.validForm))
      }
  }
}
