package support

import models._
import org.apache.pekko.stream.Materializer
import org.jooq.DSLContext
import org.scalatest.Inspectors
import org.scalatest.matchers.must.Matchers
import play.api.Application
import play.api.inject.bind
import play.api.libs.json.{JsObject, JsValue, Json}
import play.api.mvc.Result
import play.api.test.Helpers.POST
import scala.collection.mutable
import scala.concurrent.Await
import scala.concurrent.duration._

/** Accounts used by the User and Dashboard tests. They are real rows of DB/database-schema.sql and DB/data-loading.sql,
  * so the same values work with the fakes and with the real database.
  */
object Accounts {

  /** Customer 490001 of DB/data-loading.sql. */
  val customer: User            = User(490001, "James", "Brown", "jbrown@ics185.edu")
  val customerPassword: String  = "keyboard"
  val customer2: User           = User(490002, "John", "Black", "jblack@ics185.edu")
  val customer2Password: String = "paper"

  /** The employee inserted by DB/database-schema.sql. */
  val employee: Employee       = Employee("classta@email.edu", "TA CS122B")
  val employeePassword: String = "classta"
}

/** An in-memory UserModel: it knows the given customers and records every credential lookup. */
class FakeUserModel(accounts: Map[(String, String), User] = FakeUserModel.default) extends UserModel(null) {

  val calls: mutable.ListBuffer[Call] = mutable.ListBuffer.empty[Call]

  override def findByCredentials(email: String, password: String): Option[User] = synchronized {
    calls += Call("findByCredentials", List(email, password))
    accounts.get((email, password))
  }
}

object FakeUserModel {
  val default: Map[(String, String), User] = Map(
    (Accounts.customer.email, Accounts.customerPassword)   -> Accounts.customer,
    (Accounts.customer2.email, Accounts.customer2Password) -> Accounts.customer2
  )
}

/** An in-memory EmployeeModel. It knows one employee, stores stars and movies in memory, gives them ids nm99000NN /
  * tt99000NN, answers MovieAlreadyExistsException for a movie with the same title, year and director, and records every
  * call so a test can check what the controller asked for.
  */
class FakeEmployeeModel(
  accounts: Map[(String, String), Employee] = Map(
    (Accounts.employee.email, Accounts.employeePassword) -> Accounts.employee
  ),
  metadata: List[Map[String, String]] = FakeEmployeeModel.metadata
) extends EmployeeModel(null) {

  val calls: mutable.ListBuffer[Call]                              = mutable.ListBuffer.empty[Call]
  val stars: mutable.LinkedHashMap[String, (String, Option[Int])]  = mutable.LinkedHashMap.empty
  val movies: mutable.LinkedHashMap[String, (String, Int, String)] = mutable.LinkedHashMap.empty

  /** Methods that touch the data (everything except authenticate). */
  def dataCalls: List[Call] = synchronized(calls.toList.filterNot(_.method == "authenticate"))

  override def authenticate(email: String, password: String): Option[Employee] = synchronized {
    calls += Call("authenticate", List(email, password))
    accounts.get((email, password))
  }

  override def insertStar(name: String, birthYear: Option[Int]): String = synchronized {
    calls += Call("insertStar", List(name, birthYear))
    val id = f"nm99${stars.size + 1}%05d"
    stars += id -> (name, birthYear)
    id
  }

  override def getMetadata(): List[Map[String, String]] = synchronized {
    calls += Call("getMetadata", Nil)
    metadata
  }

  override def addMovie(title: String, year: Int, director: String, starName: String, genreName: String): String =
    synchronized {
      calls += Call("addMovie", List(title, year, director, starName, genreName))
      if (movies.values.exists(_ == (title, year, director)))
        throw new MovieAlreadyExistsException(s"Movie '$title' already exists")
      val id = f"tt99${movies.size + 1}%05d"
      movies += id -> (title, year, director)
      id
    }
}

object FakeEmployeeModel {

  /** Rows as EmployeeModel.getMetadata returns them: one map per column with the keys "table", "column" and "type". */
  val metadata: List[Map[String, String]] = List(
    ("movies", "id", "character varying"),
    ("movies", "title", "character varying"),
    ("movies", "year", "integer"),
    ("movies", "director", "character varying"),
    ("stars", "id", "character varying"),
    ("stars", "name", "character varying"),
    ("stars", "birthyear", "integer"),
    ("genres", "id", "integer"),
    ("genres", "name", "character varying")
  ).map { case (t, c, ty) => Map("table" -> t, "column" -> c, "type" -> ty) }
}

/** An in-memory XmlImportModel. It starts with the given movies, genres and stars ("already in the database") and
  * records every insert and link.
  */
class FakeXmlImportModel(
  existingMovieIds: Set[String] = Set("tt0416320"),
  existingGenres: Map[String, Int] = Map("Drama" -> 9, "Comedy" -> 6),
  existingStars: Map[String, String] = Map("Marlon Brando" -> "nm0000008")
) extends XmlImportModel(null) {

  val calls: mutable.ListBuffer[Call] = mutable.ListBuffer.empty[Call]

  private def record(method: String, args: Any*): Unit = synchronized(calls += Call(method, args.toList))

  def callsOf(method: String): List[Call] = synchronized(calls.toList.filter(_.method == method))

  /** The ids passed to insertMovie, in order. */
  def insertedMovieIds: List[String] = callsOf("insertMovie").map(_.args.head.toString)

  /** The names passed to insertStar, in order. */
  def insertedStarNames: List[String] = callsOf("insertStar").map(_.args(1).toString)

  /** The names passed to insertGenre, in order. */
  def insertedGenreNames: List[String] = callsOf("insertGenre").map(_.args.head.toString)

  private var nextGenreId = 1000

  override def loadExistingMovieIds(): Set[String] = { record("loadExistingMovieIds"); existingMovieIds }

  override def loadExistingGenres(): mutable.Map[String, Int] = {
    record("loadExistingGenres"); mutable.Map(existingGenres.toSeq: _*)
  }

  override def loadExistingStars(): mutable.Map[String, String] = {
    record("loadExistingStars"); mutable.Map(existingStars.toSeq: _*)
  }

  override def insertMovie(id: String, title: String, year: Int, director: String): Unit =
    record("insertMovie", id, title, year, director)

  override def insertGenre(name: String): Int = synchronized {
    record("insertGenre", name)
    nextGenreId += 1
    nextGenreId
  }

  override def linkGenreToMovie(genreId: Int, movieId: String): Unit = record("linkGenreToMovie", genreId, movieId)

  override def insertStar(id: String, name: String, birthYear: Option[Int]): Unit =
    record("insertStar", id, name, birthYear)

  override def linkStarToMovie(starId: String, movieId: String): Unit = record("linkStarToMovie", starId, movieId)
}

/** The fake models above in a Play app (TestApp.build): the real router and controllers, no PostgreSQL. `dsl` is the
  * database seen by every other model (empty by default) and `config` is extra Play configuration (for example a short
  * session lifetime).
  */
class UserDashboardFixture(
  val users: FakeUserModel = new FakeUserModel(),
  val employees: FakeEmployeeModel = new FakeEmployeeModel(),
  val imports: FakeXmlImportModel = new FakeXmlImportModel(),
  dsl: DSLContext = TestApp.emptyDsl,
  config: Map[String, Any] = Map.empty
) {
  val app: Application = TestApp.build(
    dsl,
    config,
    bind[UserModel].toInstance(users),
    bind[EmployeeModel].toInstance(employees),
    bind[XmlImportModel].toInstance(imports)
  )

  implicit val mat: Materializer = app.materializer

  /** A new client with no cookies (a new browser). */
  def client(): ApiClient = new ApiClient(app)

  def stop(): Unit = Await.result(app.stop(), 30.seconds)
}

object UserDashboardFixture {

  /** Runs `test` with a fresh app and stops the app afterwards. */
  def run[T](fixture: => UserDashboardFixture)(test: UserDashboardFixture => T): T = {
    val f = fixture
    try test(f)
    finally f.stop()
  }
}

/** Steps shared by the User and Dashboard specs. Each step checks that it worked before the test goes on. */
trait AuthSteps extends Matchers with Inspectors {

  /** Runs `check` for every named case. Every failing case is reported with its name. */
  def eachCase[A](cases: (String, A)*)(check: A => Unit): Unit =
    forEvery(cases) { case (name, input) => withClue(s"[$name] ")(check(input)) }

  val userLogin        = "/api/v1/user/login"
  val userLogout       = "/api/v1/user/logout"
  val userAuthenticate = "/api/v1/user/authenticate"
  val dashLogin        = "/api/v1/dashboard/login"
  val dashLogout       = "/api/v1/dashboard/logout"
  val dashAuthenticate = "/api/v1/dashboard/authenticate"
  val dashStar         = "/api/v1/dashboard/star"
  val dashMetadata     = "/api/v1/dashboard/metadata"
  val dashMovie        = "/api/v1/dashboard/movie"
  val dashImport       = "/api/v1/dashboard/import"

  val notAuthenticatedDashboard: JsObject = Json.obj("error" -> "Not authenticated")
  val notAuthenticatedUser: JsObject      = Json.obj("success" -> false, "error" -> "Not authenticated")

  def credentials(email: String, password: String): JsValue = Json.obj("email" -> email, "password" -> password)

  /** Logs `browser` in as a customer and checks that it worked and that a cookie was set. */
  def loginAsCustomer(
    browser: ApiClient,
    email: String = Accounts.customer.email,
    password: String = Accounts.customerPassword
  ): Result = {
    implicit val mat: Materializer = browser.mat
    val result                     = browser.requestJson(POST, userLogin, credentials(email, password))
    withClue(s"customer login must answer 200 and start a session, got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe 200
      browser.cookies must not be empty
    }
    result
  }

  /** Logs `browser` in as the employee and checks that it worked and that a cookie was set. */
  def loginAsEmployee(browser: ApiClient): Result = {
    implicit val mat: Materializer = browser.mat
    val result = browser.requestJson(POST, dashLogin, credentials(Accounts.employee.email, Accounts.employeePassword))
    withClue(s"employee login must answer 200 and start a session, got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe 200
      browser.cookies must not be empty
    }
    result
  }

  /** Checks that `call` answers 401 { "error": "Not authenticated" } with no session and with a customer session, and
    * that the EmployeeModel was never asked to read or write data.
    */
  def mustRequireEmployee(fixture: UserDashboardFixture)(call: ApiClient => Result): Unit = {
    import fixture.mat
    val anonymous = call(fixture.client())
    withClue(s"without a session the endpoint must answer 401, got ${Answer.describe(anonymous)}: ") {
      Answer.status(anonymous) mustBe 401
      Answer.json(anonymous) mustBe notAuthenticatedDashboard
    }

    val customer = fixture.client()
    loginAsCustomer(customer)
    val asCustomer = call(customer)
    withClue(s"with a customer session the endpoint must answer 401, got ${Answer.describe(asCustomer)}: ") {
      Answer.status(asCustomer) mustBe 401
      Answer.json(asCustomer) mustBe notAuthenticatedDashboard
    }

    withClue("the EmployeeModel must not be used without an employee session: ") {
      fixture.employees.dataCalls mustBe empty
    }
    withClue("the XmlImportModel must not be used without an employee session: ") {
      fixture.imports.calls mustBe empty
    }
  }
}
