package integration

import models.{GenreModel, MovieModel, StarModel}
import org.jooq.SQLDialect
import org.jooq.impl.DSL
import org.scalatest.BeforeAndAfterAll
import org.scalatestplus.play.PlaySpec
import java.sql.{Connection, DriverManager}

/** Integration tests for MovieModel, StarModel and GenreModel against the real PostgreSQL database (Phase 3).
  *
  * The models are used directly (no HTTP). The expected values are real facts of the IMDb sample data loaded from
  * DB/data-loading.sql. The connection comes from DB_URL, DB_USER and DB_PASSWORD (backend/.env locally, workflow
  * variables in CI). Until Phase 4 every model method throws NotImplementedError("not implemented yet").
  */
class MovieModelsDatabaseSpec extends PlaySpec with BeforeAndAfterAll {

  private var connection: Connection = _

  private lazy val dsl    = DSL.using(connection, SQLDialect.POSTGRES)
  private lazy val movies = new MovieModel(dsl)
  private lazy val stars  = new StarModel(dsl)
  private lazy val genres = new GenreModel(dsl)

  override def beforeAll(): Unit = {
    val env = sys.env
    connection = DriverManager.getConnection(env("DB_URL"), env("DB_USER"), env("DB_PASSWORD"))
  }

  override def afterAll(): Unit = if (connection != null) connection.close()

  "GenreModel" must {
    "list the 23 genres" in {
      val all = genres.all()
      all.size mustBe 23
      all.map(g => (g.getId.intValue, g.getName)) must contain((1, "Action"))
    }
  }

  "MovieModel.findById" must {
    "return Match Point with director, rating, genres and stars" in {
      val movie = movies.findById("tt0416320").get
      movie.title mustBe "Match Point"
      movie.year mustBe 2005
      movie.director mustBe "Woody Allen"
      movie.rating mustBe 7.7
      movie.genres.map(_.text) must contain allOf ("Romance", "Drama", "Thriller")
      movie.stars.map(_.name) must contain allOf ("Matthew Goode", "Scarlett Johansson")
    }

    "return None for an unknown id" in {
      movies.findById("tt0000000") mustBe None
    }
  }

  "MovieModel by genre" must {
    "count 926 Action movies and 7 Adult movies" in {
      movies.countByGenre(1) mustBe 926
      movies.countByGenre(2) mustBe 7
    }

    "return a page of 12 Action movies and 2 on the last page" in {
      movies.findByGenreOptimized(1, 1, 12).size mustBe 12
      movies.findByGenreOptimized(1, 78, 12).size mustBe 2
    }

    "return different movies on different pages" in {
      val first  = movies.findByGenreOptimized(1, 1, 12).map(_.id)
      val second = movies.findByGenreOptimized(1, 2, 12).map(_.id)
      first.intersect(second) mustBe empty
    }

    "sort by title ascending and descending" in {
      val asc  = movies.findByGenreOptimized(1, 1, 50, "title", "asc").map(_.title)
      val desc = movies.findByGenreOptimized(1, 1, 50, "title", "desc").map(_.title)
      asc mustBe asc.sortBy(_.toLowerCase)
      desc mustBe desc.sortBy(_.toLowerCase).reverse
    }

    "sort by rating from the best rated" in {
      val ratings = movies.findByGenreOptimized(1, 1, 50, "rating", "desc").map(_.rating)
      ratings mustBe ratings.sorted.reverse
    }

    "return nothing for a genre that does not exist" in {
      movies.countByGenre(999) mustBe 0
      movies.findByGenreOptimized(999) mustBe empty
    }
  }

  "MovieModel by title letter" must {
    "count 597 titles starting with A and return only those" in {
      movies.countByTitle("A") mustBe 597
      movies.findByTitleOptimized("A", 1, 12).foreach(_.title must startWith("A"))
    }
  }

  "MovieModel.search" must {
    "find the 4 movies directed by Woody Allen" in {
      movies.countSearch("", None, "woody allen", "") mustBe 4
    }

    "combine title, year and star" in {
      movies.search("Match Point", Some(2005), "", "Scarlett Johansson").map(_.id) mustBe List("tt0416320")
    }

    "find nothing for a title that is not in the database" in {
      movies.search("Inception", None, "", "") mustBe empty
      movies.countSearch("Inception", None, "", "") mustBe 0
    }

    "count all 9052 movies when no criteria are given" in {
      movies.countSearch("", None, "", "") mustBe 9052
    }
  }

  "MovieModel.fullTextSearch" must {
    "find both Match Point movies" in {
      movies.countFullTextSearch("match point") mustBe 2
      movies.fullTextSearch("match point").map(_.title) must contain("Match Point")
    }

    "find nothing for a word that is not in any title" in {
      movies.fullTextSearch("zzzzqqqq") mustBe empty
    }
  }

  "MovieModel.autocomplete" must {
    "suggest Casablanca Driver for 'casabl'" in {
      movies.autocomplete("casabl") must contain(("tt0381077", "Casablanca Driver"))
    }

    "return at most 10 suggestions" in {
      movies.autocomplete("mat").size must (be > 0 and be <= 10)
    }
  }

  "StarModel.findById" must {
    "return Marlon Brando with his movies" in {
      val star = stars.findById("nm0000008").get
      star.name mustBe "Marlon Brando"
      star.birthYear mustBe Some(1924)
      star.movies.map(_.title) must contain allOf ("Naqoyqatsi", "The Score")
    }

    "return None for an unknown star" in {
      stars.findById("nm9999999") mustBe None
    }
  }
}
