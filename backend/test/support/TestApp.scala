package support

import java.sql.SQLException
import org.jooq.{DSLContext, SQLDialect}
import org.jooq.impl.DSL
import org.jooq.tools.jdbc.{MockConnection, MockDataProvider, MockExecuteContext, MockResult}
import play.api.Application
import play.api.inject.Binding
import play.api.inject.bind
import play.api.inject.guice.GuiceApplicationBuilder

/** Builds Play apps whose database is a mock: no PostgreSQL and no secrets are needed. */
object TestApp {

  /** A database with no rows at all: every query finds nothing. */
  def emptyDsl: DSLContext = DSL.using(
    new MockConnection(new MockDataProvider {
      override def execute(ctx: MockExecuteContext): Array[MockResult] = Array(new MockResult(0))
    }),
    SQLDialect.POSTGRES
  )

  /** A database that is down: every query throws SQLException. */
  def failingDsl: DSLContext = DSL.using(
    new MockConnection(new MockDataProvider {
      override def execute(ctx: MockExecuteContext): Array[MockResult] =
        throw new SQLException("simulated DB failure: connection refused")
    }),
    SQLDialect.POSTGRES
  )

  def build(dsl: DSLContext, extra: Binding[_]*): Application = build(dsl, Map.empty[String, Any], extra: _*)

  /** The same, with extra Play configuration (for example a short session lifetime). */
  def build(dsl: DSLContext, config: Map[String, Any], extra: Binding[_]*): Application = {
    val base = new GuiceApplicationBuilder()
      .configure("play.modules.disabled" -> Seq("play.api.db.DBModule", "play.api.db.HikariCPModule"))
      .configure(config)
      .overrides(bind[DSLContext].toInstance(dsl))
    extra.foldLeft(base)((builder, binding) => builder.overrides(binding)).build()
  }
}
