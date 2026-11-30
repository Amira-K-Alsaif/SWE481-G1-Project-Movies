package integration

import models.{MovieModel, RecommendationModel}
import org.jooq.SQLDialect
import org.jooq.impl.DSL
import org.scalatest.BeforeAndAfterAll
import org.scalatestplus.play.PlaySpec
import java.sql.{Connection, DriverManager}
import support.{Accounts, DashboardDb}

/** Integration tests for RecommendationModel against the real PostgreSQL database (Phase 7 bonus).
  *
  * The tests write their own movies, whose ids and titles start with "P3N", and remove them at the end. The customer is
  * customer 490001 of DB/data-loading.sql: its browsing history is emptied before every test, because the end-to-end
  * tests open movies as the same customer.
  */
class RecommendationDatabaseSpec extends PlaySpec with BeforeAndAfterAll {

  private var connection: Connection = _

  private lazy val dsl             = DSL.using(connection, SQLDialect.POSTGRES)
  private lazy val movies          = new MovieModel(dsl)
  private lazy val recommendations = new RecommendationModel(dsl, movies)

  private val customer = Accounts.customer.id

  // P3N0000001 is the movie the customer opens. The next three share one thing with it: the director, the star and the
  // genre. P3N0000005 shares nothing.
  private val opened   = "P3N0000001"
  private val director = "P3N0000002"
  private val star     = "P3N0000003"
  private val genre    = "P3N0000004"
  private val nothing  = "P3N0000005"

  private def execute(sql: String, params: Any*): Unit = {
    val statement = connection.prepareStatement(sql)
    try {
      params.zipWithIndex.foreach {
        case (value: Int, index)    => statement.setInt(index + 1, value)
        case (value: String, index) => statement.setString(index + 1, value)
        case (value, _)             => throw new IllegalArgumentException(s"unsupported parameter $value")
      }
      statement.executeUpdate()
    } finally statement.close()
  }

  private def clearHistory(): Unit = execute("DELETE FROM browsing_history WHERE customerId = ?", customer)

  private def viewRows(movieId: String): Int =
    DashboardDb.queryInt(
      connection,
      s"SELECT COUNT(*) FROM browsing_history WHERE customerId = $customer AND movieId = ?",
      movieId
    )

  override def beforeAll(): Unit = {
    val env = sys.env
    connection = DriverManager.getConnection(env("DB_URL"), env("DB_USER"), env("DB_PASSWORD"))
    clearHistory()
    DashboardDb.cleanup(connection, "P3N")

    execute("INSERT INTO genres (name) VALUES (?)", "P3N Genre")
    execute("INSERT INTO stars (id, name) VALUES (?, ?)", "P3N0000090", "P3N Star")
    Seq(
      (opened, "P3N Opened", "P3N Director"),
      (director, "P3N Same director", "P3N Director"),
      (star, "P3N Same star", "P3N Someone"),
      (genre, "P3N Same genre", "P3N Someone"),
      (nothing, "P3N Nothing in common", "P3N Someone")
    ).foreach { case (id, title, directorName) =>
      execute("INSERT INTO movies (id, title, year, director) VALUES (?, ?, 2001, ?)", id, title, directorName)
    }
    Seq(opened, star).foreach(id =>
      execute("INSERT INTO stars_in_movies (starId, movieId) VALUES ('P3N0000090', ?)", id)
    )
    Seq(opened, genre).foreach(id =>
      execute(
        "INSERT INTO genres_in_movies (genreId, movieId) VALUES ((SELECT id FROM genres WHERE name = 'P3N Genre'), ?)",
        id
      )
    )
  }

  override def afterAll(): Unit =
    if (connection != null) {
      try {
        clearHistory()
        DashboardDb.cleanup(connection, "P3N")
      } finally connection.close()
    }

  "RecommendationModel.recordView" must {
    "keep one row for a movie that is opened twice" in {
      clearHistory()
      recommendations.recordView(customer, opened)
      viewRows(opened) mustBe 1
      recommendations.recordView(customer, opened)
      viewRows(opened) mustBe 1
    }
  }

  "RecommendationModel.recommendationsFor" must {
    "rank the director first, then the star, then the genre, and never recommend the opened movie" in {
      clearHistory()
      recommendations.recordView(customer, opened)
      val ids = recommendations.recommendationsFor(customer, 10).map(_.id)
      ids.take(3) mustBe Seq(director, star, genre)
      ids must not contain opened
    }

    "recommend the best rated movies to a customer who opened nothing" in {
      clearHistory()
      val expected = DashboardDb.queryStrings(
        connection,
        """SELECT m.id FROM movies m LEFT JOIN ratings r ON r.movieId = m.id
          |ORDER BY COALESCE(r.rating, 0) DESC, COALESCE(r.numVotes, 0) DESC, m.id LIMIT 5""".stripMargin
      )
      recommendations.recommendationsFor(customer, 5).map(_.id) mustBe expected
    }

    "answer as many movies as the limit, with their rating, genres and stars" in {
      clearHistory()
      recommendations.recordView(customer, opened)
      val found = recommendations.recommendationsFor(customer, 4)
      found.size mustBe 4
      val byId = found.map(m => m.id -> m).toMap
      byId(director).director mustBe "P3N Director"
      byId(star).stars.map(_.name) mustBe List("P3N Star")
      byId(genre).genres.map(_.text) mustBe List("P3N Genre")
    }

    "not recommend a movie the customer opened, and use only the history of that customer" in {
      clearHistory()
      recommendations.recordView(customer, opened)
      recommendations.recordView(customer, director)
      val ids = recommendations.recommendationsFor(customer, 10).map(_.id)
      ids must not contain opened
      ids must not contain director
      ids.take(2) mustBe Seq(star, genre)
    }
  }
}
