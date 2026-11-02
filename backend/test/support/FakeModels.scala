package support

import models._
import models.generated.tables.pojos.Genres
import scala.collection.mutable.ListBuffer

/** One recorded call of a fake model: the method name and its arguments. */
case class Call(method: String, args: List[Any])

/** An in-memory MovieModel for controller unit tests. It answers from a fixed list of movies (filtering, sorting and
  * paging in memory) and records every call, so a test can check what the controller asked the model for. No database
  * is involved: the DSLContext is never used.
  */
class FakeMovieModel(movies: List[MovieDetail]) extends MovieModel(null) {

  /** Every call received, in order. */
  val calls: ListBuffer[Call] = ListBuffer.empty[Call]

  private def record(method: String, args: Any*): Unit = calls += Call(method, args.toList)

  private def sorted(list: List[MovieDetail], sortBy: String, sortOrder: String): List[MovieDetail] = {
    val ascending = sortBy match {
      case "rating" => list.sortBy(_.rating)
      case "year"   => list.sortBy(_.year)
      case _        => list.sortBy(_.title)
    }
    if (sortOrder == "desc") ascending.reverse else ascending
  }

  private def page(list: List[MovieDetail], page: Int, pageSize: Int): List[MovieDetail] =
    list.slice((page - 1) * pageSize, page * pageSize)

  private def byGenre(genreId: Int): List[MovieDetail] = movies.filter(_.genres.exists(_.id == genreId))

  private def byTitle(letter: String): List[MovieDetail] =
    movies.filter(_.title.toLowerCase.startsWith(letter.toLowerCase))

  private def bySearch(title: String, year: Option[Int], director: String, star: String): List[MovieDetail] =
    movies.filter { m =>
      m.title.toLowerCase.contains(title.toLowerCase) &&
      year.forall(_ == m.year) &&
      m.director.toLowerCase.contains(director.toLowerCase) &&
      (star.isEmpty || m.stars.exists(_.name.toLowerCase.contains(star.toLowerCase)))
    }

  private def byFullText(query: String): List[MovieDetail] =
    movies.filter(_.title.toLowerCase.contains(query.toLowerCase))

  override def findById(movieId: String): Option[MovieDetail] = {
    record("findById", movieId)
    movies.find(_.id == movieId)
  }

  override def countByGenre(genreId: Int): Int = {
    record("countByGenre", genreId)
    byGenre(genreId).size
  }

  override def findByGenre(genreId: Int): List[MovieDetail] = {
    record("findByGenre", genreId)
    byGenre(genreId)
  }

  override def findByGenreOptimized(
    genreId: Int,
    page: Int,
    pageSize: Int,
    sortBy: String,
    sortOrder: String
  ): List[MovieDetail] = {
    record("findByGenreOptimized", genreId, page, pageSize, sortBy, sortOrder)
    this.page(sorted(byGenre(genreId), sortBy, sortOrder), page, pageSize)
  }

  override def findByTitle(letter: String): List[MovieDetail] = {
    record("findByTitle", letter)
    byTitle(letter)
  }

  override def countByTitle(letter: String): Int = {
    record("countByTitle", letter)
    byTitle(letter).size
  }

  override def findByTitleOptimized(
    letter: String,
    page: Int,
    pageSize: Int,
    sortBy: String,
    sortOrder: String
  ): List[MovieDetail] = {
    record("findByTitleOptimized", letter, page, pageSize, sortBy, sortOrder)
    this.page(sorted(byTitle(letter), sortBy, sortOrder), page, pageSize)
  }

  override def search(
    title: String,
    year: Option[Int],
    director: String,
    star: String,
    page: Int,
    pageSize: Int,
    sortBy: String,
    sortOrder: String
  ): List[MovieDetail] = {
    record("search", title, year, director, star, page, pageSize, sortBy, sortOrder)
    this.page(sorted(bySearch(title, year, director, star), sortBy, sortOrder), page, pageSize)
  }

  override def countSearch(title: String, year: Option[Int], director: String, star: String): Int = {
    record("countSearch", title, year, director, star)
    bySearch(title, year, director, star).size
  }

  override def fullTextSearch(query: String, page: Int, pageSize: Int): List[MovieDetail] = {
    record("fullTextSearch", query, page, pageSize)
    this.page(byFullText(query), page, pageSize)
  }

  override def countFullTextSearch(query: String): Int = {
    record("countFullTextSearch", query)
    byFullText(query).size
  }

  override def autocomplete(query: String): List[(String, String)] = {
    record("autocomplete", query)
    byFullText(query).take(10).map(m => (m.id, m.title))
  }
}

/** An in-memory StarModel for controller unit tests. */
class FakeStarModel(stars: List[StarDetail]) extends StarModel(null) {
  override def findById(starId: String): Option[StarDetail] = stars.find(_.id == starId)
}

/** An in-memory GenreModel for controller unit tests. */
class FakeGenreModel(genres: List[Genres]) extends GenreModel(null) {
  override def all(): List[Genres] = genres
}
