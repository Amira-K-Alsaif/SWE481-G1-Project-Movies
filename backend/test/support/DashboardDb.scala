package support

import java.sql.{Connection, SQLException}
import java.util.concurrent.atomic.AtomicInteger
import org.jooq.{DSLContext, ExecuteContext, SQLDialect}
import org.jooq.exception.DataAccessException
import org.jooq.impl.{DSL, DefaultExecuteListener, DefaultExecuteListenerProvider}

/** Helpers for the User/Dashboard tests that use the real PostgreSQL database. Each spec opens its own connection from
  * DB_URL, DB_USER and DB_PASSWORD and passes it in here.
  */
object DashboardDb {

  /** A DSLContext on the real connection where every SQL statement for which `failWhen` is true fails as if the
    * connection was lost (SQLState 08006), before it reaches the database. Used with TestApp.build to check that a
    * failure in the middle of a write leaves no partial data. The counter tells how many statements were failed.
    */
  def failingOn(connection: Connection)(failWhen: String => Boolean): (DSLContext, AtomicInteger) = {
    val triggered = new AtomicInteger(0)
    val listener = new DefaultExecuteListener {
      override def executeStart(ctx: ExecuteContext): Unit = {
        val sqls = Option(ctx.batchSQL()).map(_.toSeq).getOrElse(Nil) ++ Option(ctx.sql()).toSeq
        if (sqls.exists(sql => failWhen(sql.toLowerCase))) {
          triggered.incrementAndGet()
          throw new DataAccessException(
            "simulated failure in the middle of the write",
            new SQLException("simulated: connection lost", "08006")
          )
        }
      }
    }
    val dsl = DSL
      .using(connection, SQLDialect.POSTGRES)
      .configuration()
      .derive(new DefaultExecuteListenerProvider(listener))
      .dsl()
    (dsl, triggered)
  }

  /** The last write of adding a movie or importing a cast: an INSERT into stars_in_movies, or a call to an add_movie
    * stored procedure (CALL, or SELECT for a PostgreSQL function).
    */
  def isStarLinkWrite(sql: String): Boolean =
    (sql.contains("insert") && sql.contains("stars_in_movies")) ||
      """(call|select)\b[^;]*\badd_movie\b""".r.findFirstIn(sql).isDefined

  def queryInt(connection: Connection, sql: String, params: String*): Int = {
    val statement = connection.prepareStatement(sql)
    try {
      params.zipWithIndex.foreach { case (value, index) => statement.setString(index + 1, value) }
      val rows = statement.executeQuery()
      rows.next()
      rows.getInt(1)
    } finally statement.close()
  }

  def queryStrings(connection: Connection, sql: String, params: String*): List[String] = {
    val statement = connection.prepareStatement(sql)
    try {
      params.zipWithIndex.foreach { case (value, index) => statement.setString(index + 1, value) }
      val rows = statement.executeQuery()
      val out  = List.newBuilder[String]
      while (rows.next()) out += rows.getString(1)
      out.result()
    } finally statement.close()
  }

  def tableExists(connection: Connection, table: String): Boolean =
    queryInt(connection, "SELECT COUNT(*) FROM information_schema.tables WHERE table_name = ?", table) == 1

  /** Deletes every movie whose id or title starts with `prefix`, every star and genre whose name starts with it, and
    * their links. The prefix must be "P3" and one capital letter (P3T, P3X, P3Q, P3S, P3R), so IMDb data is never
    * touched.
    */
  def cleanup(connection: Connection, prefix: String): Unit = {
    if (!prefix.matches("P3[A-Z]"))
      throw new IllegalArgumentException(s"cleanup prefix must be P3 and one capital letter, got '$prefix'")
    val movies = "SELECT id FROM movies WHERE id LIKE ? OR title LIKE ?"
    Seq(
      s"DELETE FROM stars_in_movies WHERE movieId IN ($movies) OR starId IN (SELECT id FROM stars WHERE name LIKE ?)",
      s"DELETE FROM genres_in_movies WHERE movieId IN ($movies) OR genreId IN (SELECT id FROM genres WHERE name LIKE ?)",
      s"DELETE FROM browsing_history WHERE movieId IN ($movies)",
      s"DELETE FROM ratings WHERE movieId IN ($movies)",
      s"DELETE FROM sales WHERE movieId IN ($movies)",
      "DELETE FROM movies WHERE id LIKE ? OR title LIKE ?",
      "DELETE FROM stars WHERE name LIKE ?",
      "DELETE FROM genres WHERE name LIKE ?"
    ).foreach { sql =>
      val statement = connection.prepareStatement(sql)
      try {
        (1 to sql.count(_ == '?')).foreach(i => statement.setString(i, prefix + "%"))
        statement.executeUpdate()
      } finally statement.close()
    }
  }
}
