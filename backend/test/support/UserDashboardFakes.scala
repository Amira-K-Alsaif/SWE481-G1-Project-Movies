package support

import models._
import org.apache.pekko.stream.Materializer
import org.jooq.DSLContext
import org.scalatest.Inspectors
import org.scalatest.matchers.must.Matchers
import play.api.Application
import play.api.inject.bind
import play.api.http.Writeable
import play.api.libs.json.{JsValue, Json}
import play.api.mvc.{Cookie, Result}
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.collection.mutable
import scala.concurrent.{Await, Future}
import scala.concurrent.duration._

/** Accounts used by the User and Dashboard tests. They are real rows of DB/database-schema.sql and DB/data-loading.sql,
  * so the same values work with the fakes and with the real database.
  */
object Accounts {

  /** Customer 490001 of DB/data-loading.sql. */
  val customer: User           = User(490001, "James", "Brown", "jbrown@ics185.edu")
  val customerPassword: String = "keyboard"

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
    (Accounts.customer.email, Accounts.customerPassword) -> Accounts.customer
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

  /** Methods that touch the data (everything except the lookups of an employee: authenticate and findByEmail). */
  def dataCalls: List[Call] =
    synchronized(calls.toList.filterNot(call => Set("authenticate", "findByEmail").contains(call.method)))

  override def authenticate(email: String, password: String): Option[Employee] = synchronized {
    calls += Call("authenticate", List(email, password))
    accounts.get((email, password))
  }

  override def findByEmail(email: String): Option[Employee] = synchronized {
    calls += Call("findByEmail", List(email))
    accounts.values.find(_.email == email)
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

/** Sends requests through the real router of a Play app and waits for the answer. The `cookies` (the session of a
  * logged-in user, none by default) are added to every request.
  */
class JsonClient(app: Application, cookies: Seq[Cookie] = Nil) {

  implicit val mat: Materializer = app.materializer

  def sendAsync[T: Writeable](request: FakeRequest[T]): Future[Result] =
    route(app, if (cookies.isEmpty) request else request.withCookies(request.cookies.toSeq ++ cookies: _*)).get

  def send[T: Writeable](request: FakeRequest[T]): Result = Await.result(sendAsync(request), 30.seconds)

  def request(method: String, url: String): Result = send(FakeRequest(method, url))

  def requestJson(method: String, url: String, body: JsValue): Result =
    send(FakeRequest(method, url).withJsonBody(body))
}

object JsonClient {

  /** A client that has a live employee session: the protected Dashboard endpoints accept its requests. */
  def asEmployee(app: Application): JsonClient = new JsonClient(app, Seq(TestSession.employee(app)))

  /** A client that has a live customer session. */
  def asCustomer(app: Application): JsonClient = new JsonClient(app, Seq(TestSession.customer(app)))
}

/** Reads the status and body of a Result that is already complete. */
object Answer {
  def status(result: Result): Int = result.header.status

  def body(result: Result)(implicit mat: Materializer): String =
    Await.result(result.body.consumeData, 30.seconds).utf8String

  def json(result: Result)(implicit mat: Materializer): JsValue = Json.parse(body(result))

  /** The status and the start of the body, used in failure messages. */
  def describe(result: Result)(implicit mat: Materializer): String = s"${status(result)}: ${body(result).take(300)}"
}

/** The fake models above in a Play app (TestApp.build): the real router and controllers, no PostgreSQL. `dsl` is the
  * database seen by every other model (empty by default).
  */
class UserDashboardFixture(
  val users: FakeUserModel = new FakeUserModel(),
  val employees: FakeEmployeeModel = new FakeEmployeeModel(),
  val imports: FakeXmlImportModel = new FakeXmlImportModel(),
  dsl: DSLContext = TestApp.emptyDsl
) {
  val app: Application = TestApp.build(
    dsl,
    bind[UserModel].toInstance(users),
    bind[EmployeeModel].toInstance(employees),
    bind[XmlImportModel].toInstance(imports)
  )

  implicit val mat: Materializer = app.materializer

  def client(): JsonClient = new JsonClient(app)

  /** A client with an employee session, for the endpoints that need one. */
  def employeeClient(): JsonClient = JsonClient.asEmployee(app)

  /** A client with a customer session. */
  def customerClient(): JsonClient = JsonClient.asCustomer(app)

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

/** Steps shared by the User and Dashboard specs. */
trait UserDashboardSteps extends Matchers with Inspectors {

  /** Runs `check` for every named case. Every failing case is reported with its name. */
  def eachCase[A](cases: (String, A)*)(check: A => Unit): Unit =
    forEvery(cases) { case (name, input) => withClue(s"[$name] ")(check(input)) }

  val userLogin    = "/api/v1/user/login"
  val userLogout   = "/api/v1/user/logout"
  val dashLogin    = "/api/v1/dashboard/login"
  val dashLogout   = "/api/v1/dashboard/logout"
  val dashAuth     = "/api/v1/dashboard/authenticate"
  val dashStar     = "/api/v1/dashboard/star"
  val dashMetadata = "/api/v1/dashboard/metadata"
  val dashMovie    = "/api/v1/dashboard/movie"
  val dashImport   = "/api/v1/dashboard/import"

  def credentials(email: String, password: String): JsValue = Json.obj("email" -> email, "password" -> password)

  /** Logs in as a customer and checks that the login answered 200. */
  def loginAsCustomer(
    client: JsonClient,
    email: String = Accounts.customer.email,
    password: String = Accounts.customerPassword
  ): Result = {
    implicit val mat: Materializer = client.mat
    val result                     = client.requestJson(POST, userLogin, credentials(email, password))
    withClue(s"customer login must answer 200, got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe 200
    }
    result
  }

  /** Logs in as the employee and checks that the login answered 200. */
  def loginAsEmployee(client: JsonClient): Result = {
    implicit val mat: Materializer = client.mat
    val result = client.requestJson(POST, dashLogin, credentials(Accounts.employee.email, Accounts.employeePassword))
    withClue(s"employee login must answer 200, got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe 200
    }
    result
  }
}
