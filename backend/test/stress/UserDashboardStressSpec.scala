package stress

import java.sql.{Connection, DriverManager}
import org.apache.pekko.stream.Materializer
import org.scalatest.BeforeAndAfterAll
import org.scalatestplus.play.PlaySpec
import play.api.Application
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.{JsObject, JsValue, Json}
import play.api.mvc.Result
import play.api.test.FakeRequest
import play.api.test.Helpers._
import scala.concurrent.{Await, ExecutionContext, Future}
import scala.concurrent.duration._
import support._

/** Stress tests of the User and Dashboard APIs together, on the real PostgreSQL database.
  *
  * The app is built exactly like in production (conf/application.conf, the Play DB module and DatabaseModule, with
  * DB_URL, DB_USER and DB_PASSWORD from the environment), so the numbers measure the real database wiring. Load levels
  * come from environment variables (defaults in brackets):
  *   - STRESS_USERS [50]: customers logging in at the same time (at most 453, the customers of the IMDb data)
  *   - STRESS_EMPLOYEES [10]: employees adding stars and movies at the same time
  *   - STRESS_DUPLICATES [20]: identical "add movie" requests sent at the same time
  *   - STRESS_IMPORT_MOVIES [300]: movies in the large XML import
  *   - STRESS_TARGET_MS [500]: maximum average response time of a login (course target)
  *   - STRESS_TIMEOUT_S [120]: maximum time of a scenario (a deadlock shows up as a timeout)
  *
  * Rows written start with "P3Q" (stars and movies) or "P3S" (import) and are deleted afterwards. Until Phase 4 the
  * endpoints answer 501, so the scenarios fail with "expected no 5xx/only 200, got 501 ...".
  */
class UserDashboardStressSpec extends PlaySpec with BeforeAndAfterAll with AuthSteps {

  private def setting(name: String, default: Int): Int = sys.env.get(name).map(_.trim.toInt).getOrElse(default)

  private val users      = math.min(setting("STRESS_USERS", 50), 453)
  private val employees  = setting("STRESS_EMPLOYEES", 10)
  private val duplicates = setting("STRESS_DUPLICATES", 20)
  private val importSize = setting("STRESS_IMPORT_MOVIES", 300)
  private val targetMs   = setting("STRESS_TARGET_MS", 500)
  private val timeout    = setting("STRESS_TIMEOUT_S", 120).seconds

  private var connection: Connection           = _
  private var app: Application                 = _
  private var accounts: List[(String, String)] = Nil

  implicit private def mat: Materializer    = app.materializer
  implicit private def ec: ExecutionContext = app.actorSystem.dispatcher

  override def beforeAll(): Unit = {
    val env = sys.env
    connection = DriverManager.getConnection(env("DB_URL"), env("DB_USER"), env("DB_PASSWORD"))
    cleanup()
    accounts = DashboardDb
      .queryStrings(connection, "SELECT email || chr(9) || password FROM customers ORDER BY id")
      .map(_.split('\t') match { case Array(e, p) => e -> p })
    app = new GuiceApplicationBuilder().build()
  }

  override def afterAll(): Unit = {
    if (app != null) Await.result(app.stop(), 30.seconds)
    if (connection != null) { cleanup(); connection.close() }
  }

  private def cleanup(): Unit = {
    DashboardDb.cleanup(connection, "P3Q")
    DashboardDb.cleanup(connection, "P3S")
  }

  /** A timed answer: status, body and milliseconds. */
  private case class Timed(status: Int, body: String, millis: Double)

  private def timed(call: => Future[Result]): Future[Timed] = {
    val start = System.nanoTime()
    call.map(r => Timed(r.header.status, Answer.body(r), (System.nanoTime() - start) / 1e6))
  }

  private def await[T](f: Future[T]): T = Await.result(f, timeout)

  private def report(name: String, answers: Seq[Timed]): Unit = {
    val sorted = answers.map(_.millis).sorted
    if (sorted.nonEmpty) {
      val avg = sorted.sum / sorted.size
      val p95 = sorted((sorted.size * 95 / 100).min(sorted.size - 1))
      println(f"[stress] $name: ${answers.size} requests, avg $avg%.0f ms, p95 $p95%.0f ms, max ${sorted.last}%.0f ms")
    }
  }

  private def mustAllBe(name: String, answers: Seq[Timed], expected: Int*): Unit = {
    val wrong = answers.filterNot(a => expected.contains(a.status))
    withClue(
      s"$name: expected only ${expected.mkString("/")}, got ${wrong.size} other answers, e.g. " +
        s"${wrong.take(3).map(a => s"${a.status}: ${a.body.take(100)}").mkString("; ")}: "
    ) {
      wrong mustBe empty
    }
  }

  private def employeeBrowsers(n: Int): Seq[ApiClient] = (1 to n).map { _ =>
    val b = new ApiClient(app)
    loginAsEmployee(b)
    b
  }

  /** Logs `n` different customers in at the same time, then checks who each browser is. */
  private def customerLogins(n: Int): Future[Seq[(String, Timed, Timed)]] =
    Future.sequence(accounts.take(n).map { case (email, password) =>
      val b = new ApiClient(app)
      for {
        login <- timed(b.sendAsync(FakeRequest(POST, userLogin).withJsonBody(credentials(email, password))))
        who   <- timed(b.sendAsync(FakeRequest(GET, userAuthenticate)))
      } yield (email, login, who)
    })

  private def addStar(b: ApiClient, i: Int): Future[Timed] =
    timed(
      b.sendAsync(FakeRequest(POST, dashStar).withJsonBody(Json.obj("name" -> s"P3Q Star $i", "birthYear" -> 1980)))
    )

  private def addMovie(b: ApiClient, body: JsValue): Future[Timed] =
    timed(b.sendAsync(FakeRequest(POST, dashMovie).withJsonBody(body)))

  private def movie(i: Int): JsObject = Json.obj(
    "title"     -> s"P3Q Movie $i",
    "year"      -> 2001,
    "director"  -> "P3Q Director",
    "starName"  -> s"P3Q Star For Movie $i",
    "genreName" -> "Drama"
  )

  "POST /api/v1/user/login under load" must {
    s"log $users customers in at the same time: no 5xx, no session mix-up, average time under $targetMs ms" in {
      val results = await(customerLogins(users))
      val logins  = results.map(_._2)
      report("concurrent customer logins", logins)
      mustAllBe("logins", logins, OK)
      results.foreach { case (email, _, who) =>
        withClue(s"$email must see their own account after login (no session mix-up): ") {
          who.status mustBe OK
          (Json.parse(who.body) \ "email").as[String] mustBe email
        }
      }
      (logins.map(_.millis).sum / logins.size) must be <= targetMs.toDouble
    }
  }

  "Dashboard writes and customer logins at the same time" must {
    s"answer $employees employees adding stars and movies while $users customers log in and browse, without 5xx" in {
      try {
        val staff  = employeeBrowsers(employees)
        val writes = staff.zipWithIndex.flatMap { case (b, i) => Seq(addStar(b, i), addMovie(b, movie(i))) }
        val browse =
          (1 to users).map(_ => timed(new ApiClient(app).sendAsync(FakeRequest(GET, "/api/v1/movie/genres"))))
        val logins = customerLogins(users)
        val w      = await(Future.sequence(writes))
        val g      = await(Future.sequence(browse))
        val l      = await(logins)
        report("employee writes", w)
        report("customer browsing (genres)", g)
        report("customer logins", l.map(_._2))
        mustAllBe("employee writes", w, OK)
        mustAllBe("customer browsing", g, OK)
        mustAllBe("customer logins", l.map(_._2), OK)
        DashboardDb.queryInt(connection, "SELECT COUNT(*) FROM movies WHERE title LIKE 'P3Q Movie %'") mustBe employees
        DashboardDb.queryInt(connection, "SELECT COUNT(*) FROM stars WHERE name LIKE 'P3Q Star %'") mustBe
          employees * 2
      } finally cleanup()
    }
  }

  "POST /api/v1/dashboard/movie with the same movie at the same time" must {
    s"accept exactly one of $duplicates identical requests, answer 409 to the others, and store one row" in {
      try {
        val staff   = employeeBrowsers(math.min(duplicates, 5))
        val body    = movie(0) ++ Json.obj("title" -> "P3Q Movie Duplicate")
        val answers = await(Future.sequence((0 until duplicates).map(i => addMovie(staff(i % staff.size), body))))
        report("identical add-movie requests", answers)
        mustAllBe("identical add-movie requests", answers, OK, CONFLICT)
        answers.count(_.status == OK) mustBe 1
        answers.count(_.status == CONFLICT) mustBe duplicates - 1
        DashboardDb.queryInt(
          connection,
          "SELECT COUNT(*) FROM movies WHERE title = 'P3Q Movie Duplicate' AND year = 2001 AND director = 'P3Q Director'"
        ) mustBe 1
      } finally cleanup()
    }
  }

  "POST /api/v1/dashboard/import of a large file while others work" must {
    s"import $importSize movies while $employees employees add stars and $users customers log in: no 5xx, no deadlock" in {
      try {
        val (mains, actors, casts) = XmlFixtures.large(importSize)
        val importer               = employeeBrowsers(1).head
        val staff                  = employeeBrowsers(employees)
        val start                  = System.nanoTime()
        val upload = timed(
          importer.sendAsync(
            FakeRequest(POST, dashImport)
              .withMultipartFormDataBody(XmlFixtures.form(Some(mains), Some(actors), Some(casts)))
          )
        )
        val writes = staff.zipWithIndex.map { case (b, i) => addStar(b, 1000 + i) }
        val logins = customerLogins(users)
        val i      = await(upload)
        val w      = await(Future.sequence(writes))
        val l      = await(logins)
        println(
          f"[stress] large import of $importSize movies: ${i.millis}%.0f ms (whole scenario ${(System.nanoTime() - start) / 1e6}%.0f ms)"
        )
        report("employee writes during import", w)
        report("customer logins during import", l.map(_._2))
        mustAllBe("import", Seq(i), OK)
        (Json.parse(i.body) \ "moviesInserted").as[Int] mustBe importSize
        mustAllBe("employee writes during import", w, OK)
        mustAllBe("customer logins during import", l.map(_._2), OK)
        DashboardDb.queryInt(connection, "SELECT COUNT(*) FROM movies WHERE id LIKE 'P3S%'") mustBe importSize
      } finally cleanup()
    }
  }
}
