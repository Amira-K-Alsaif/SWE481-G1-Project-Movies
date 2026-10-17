package support

import java.sql.SQLTimeoutException
import org.apache.pekko.stream.Materializer
import org.jooq.{DSLContext, SQLDialect}
import org.jooq.impl.DSL
import org.jooq.tools.jdbc.{MockConnection, MockDataProvider, MockExecuteContext, MockResult}
import org.scalatest.matchers.must.Matchers
import play.api.libs.json.JsString
import play.api.mvc.{Cookie, Result}

/** Shared checks of the User and Dashboard robustness tests. */
trait FailureChecks extends Matchers {

  /** A database that hangs for `delayMillis` and then times out (as if PostgreSQL did not answer). */
  def slowDsl(delayMillis: Long): DSLContext = DSL.using(
    new MockConnection(new MockDataProvider {
      override def execute(ctx: MockExecuteContext): Array[MockResult] = {
        Thread.sleep(delayMillis)
        throw new SQLTimeoutException("simulated DB failure: query timed out")
      }
    }),
    SQLDialect.POSTGRES
  )

  /** Checks a controlled server error: 500, a JSON body with an "error" text, and nothing internal in it (no exception
    * name, stack trace, SQL message, JDBC URL or database password).
    */
  def mustBeControlledError(result: Result)(implicit mat: Materializer): Unit = {
    withClue(s"expected 500 with a JSON error, got ${Answer.describe(result)}: ") {
      Answer.status(result) mustBe 500
      (Answer.json(result) \ "error").toOption.collect { case JsString(text) => text } must not be empty
    }
    mustNotLeak(result)
  }

  /** Checks that the body shows nothing internal. */
  def mustNotLeak(result: Result)(implicit mat: Materializer): Unit = {
    val body      = Answer.body(result)
    val secrets   = Seq("DB_PASSWORD", "DB_URL").flatMap(sys.env.get).filter(_.length >= 4)
    val internals = Seq("Exception", "simulated", "\tat ", "at models.", "at controllers.", "jdbc:", "org.jooq", "SQL")
    (internals ++ secrets).foreach { text =>
      withClue(s"the answer must not show '$text' (internal detail or credential): ") {
        body must not include text
      }
    }
  }

  /** The same cookies with their values changed (one character flipped in the middle). */
  def tampered(cookies: Seq[Cookie]): Seq[Cookie] = cookies.map { c =>
    val i       = c.value.length / 2
    val flipped = if (c.value.isEmpty) "x" else c.value.updated(i, if (c.value(i) == 'A') 'B' else 'A')
    c.copy(value = flipped)
  }

  /** The same cookie names with made-up values. */
  def forged(cookies: Seq[Cookie]): Seq[Cookie] = cookies.map(_.copy(value = "forged-session-value"))
}
