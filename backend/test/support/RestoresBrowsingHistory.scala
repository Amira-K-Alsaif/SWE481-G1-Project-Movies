package support

import java.sql.{Connection, DriverManager, Timestamp}
import org.scalatest.{BeforeAndAfterAll, Suite}

/** For the suites that open movie pages on the real database as the customer of [[ApiClient]]: since Phase 7 every
  * opened movie is saved in `browsing_history`. The rows of that customer are read before the suite; after it, the rows
  * the suite added are removed and the rows that were already there get their old `viewedAt` back.
  */
trait RestoresBrowsingHistory extends BeforeAndAfterAll { this: Suite =>

  private var historyBefore: Map[String, Timestamp] = Map.empty

  private def withConnection[T](use: Connection => T): T = {
    val env        = sys.env
    val connection = DriverManager.getConnection(env("DB_URL"), env("DB_USER"), env("DB_PASSWORD"))
    try use(connection)
    finally connection.close()
  }

  private def history(connection: Connection): Map[String, Timestamp] = {
    val statement = connection.prepareStatement("SELECT movieId, viewedAt FROM browsing_history WHERE customerId = ?")
    try {
      statement.setInt(1, ApiClient.CustomerId)
      val rows = statement.executeQuery()
      Iterator.continually(rows).takeWhile(_.next()).map(r => r.getString(1) -> r.getTimestamp(2)).toMap
    } finally statement.close()
  }

  private def update(connection: Connection, sql: String, movieId: String, viewedAt: Option[Timestamp]): Unit = {
    val statement = connection.prepareStatement(sql)
    try {
      viewedAt match {
        case Some(time) =>
          statement.setTimestamp(1, time)
          statement.setInt(2, ApiClient.CustomerId)
          statement.setString(3, movieId)
        case None =>
          statement.setInt(1, ApiClient.CustomerId)
          statement.setString(2, movieId)
      }
      statement.executeUpdate()
    } finally statement.close()
  }

  override def beforeAll(): Unit = {
    super.beforeAll()
    historyBefore = withConnection(history)
  }

  override def afterAll(): Unit =
    try
      withConnection { connection =>
        history(connection).keys.foreach { movieId =>
          historyBefore.get(movieId) match {
            case None =>
              update(connection, "DELETE FROM browsing_history WHERE customerId = ? AND movieId = ?", movieId, None)
            case before =>
              update(
                connection,
                "UPDATE browsing_history SET viewedAt = ? WHERE customerId = ? AND movieId = ?",
                movieId,
                before
              )
          }
        }
      }
    finally super.afterAll()
}
