package models

import javax.inject.{Inject, Singleton}
import models.generated.Tables.{GENRES, GENRES_IN_MOVIES, MOVIES, RATINGS, STARS, STARS_IN_MOVIES}
import org.jooq.{Condition, DSLContext, Field, Record1, Record5, ResultQuery, SelectJoinStep, SortField}
import org.jooq.impl.DSL
import scala.jdk.CollectionConverters._

/** A single genre, as attached to a movie. */
case class GenreSummary(id: Int, text: String)

/** A single cast member, as attached to a movie. */
case class StarSummary(starID: String, name: String)

/** A movie's full detail: core fields plus its rating, genres, and cast. */
case class MovieDetail(
  id: String,
  title: String,
  year: Int,
  director: String,
  rating: Double,
  genres: List[GenreSummary],
  stars: List[StarSummary]
)

@Singleton
class MovieModel @Inject() (dsl: DSLContext) {

  /** The columns every movie list needs: the movie itself plus its rating (0 when it has none). */
  private type MovieRow = Record5[String, String, Integer, String, java.lang.Double]

  /** Builds full movie details from movie rows, loading the genres and the cast of all of them in two queries. The
    * genres of a movie keep the order they have in the data (Romance, Drama, Thriller for Match Point), which is the
    * order the movie page shows.
    */
  private def withGenresAndStars(rows: List[MovieRow]): List[MovieDetail] = {
    val ids = rows.map(_.value1())
    if (ids.isEmpty) Nil
    else {
      val genres = dsl
        .select(GENRES_IN_MOVIES.MOVIEID, GENRES.ID, GENRES.NAME)
        .from(GENRES_IN_MOVIES)
        .join(GENRES)
        .on(GENRES.ID.eq(GENRES_IN_MOVIES.GENREID))
        .where(GENRES_IN_MOVIES.MOVIEID.in(ids.asJava))
        .orderBy(DSL.field("{0}.ctid", classOf[Object], GENRES_IN_MOVIES))
        .fetch()
        .asScala
        .toList
        .groupMap(_.value1())(r => GenreSummary(r.value2().intValue, r.value3()))

      val stars = dsl
        .select(STARS_IN_MOVIES.MOVIEID, STARS.ID, STARS.NAME)
        .from(STARS_IN_MOVIES)
        .join(STARS)
        .on(STARS.ID.eq(STARS_IN_MOVIES.STARID))
        .where(STARS_IN_MOVIES.MOVIEID.in(ids.asJava))
        .orderBy(STARS.NAME)
        .fetch()
        .asScala
        .toList
        .groupMap(_.value1())(r => StarSummary(r.value2(), r.value3()))

      rows.map { r =>
        MovieDetail(
          id = r.value1(),
          title = r.value2(),
          year = r.value3().intValue,
          director = r.value4(),
          rating = Option(r.value5()).map(_.doubleValue).getOrElse(0.0),
          genres = genres.getOrElse(r.value1(), Nil),
          stars = stars.getOrElse(r.value1(), Nil)
        )
      }
    }
  }

  /** Every movie with its rating, ready to be filtered, sorted and paged. */
  private def movieRows: SelectJoinStep[MovieRow] =
    dsl
      .select(MOVIES.ID, MOVIES.TITLE, MOVIES.YEAR, MOVIES.DIRECTOR, RATINGS.RATING)
      .from(MOVIES)
      .leftJoin(RATINGS)
      .on(RATINGS.MOVIEID.eq(MOVIES.ID))

  /** The ORDER BY of a movie list. Anything other than rating or year sorts by title, ignoring case, and anything other
    * than "desc" sorts ascending. The ID breaks ties so that a movie never moves between two pages.
    */
  private def sortFields(sortBy: String, sortOrder: String): List[SortField[_]] = {
    val descending = sortOrder.equalsIgnoreCase("desc")
    val primary: SortField[_] = sortBy match {
      case "rating" => if (descending) RATINGS.RATING.desc().nullsLast() else RATINGS.RATING.asc().nullsFirst()
      case "year"   => if (descending) MOVIES.YEAR.desc() else MOVIES.YEAR.asc()
      case _ =>
        val title: Field[String] = DSL.field("lower({0}) collate \"C\"", classOf[String], MOVIES.TITLE)
        if (descending) title.desc() else title.asc()
    }
    List(primary, MOVIES.ID.asc())
  }

  /** Counts the rows of a COUNT query, 0 when it returns nothing. */
  private def countOf(query: ResultQuery[Record1[Integer]]): Int =
    Option(query.fetchOne(0, classOf[Integer])).map(_.intValue).getOrElse(0)

  /** Escapes the LIKE wildcards of a text, so that it is matched as it is written. */
  private def escapeLike(text: String): String =
    text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

  /** Matches the titles that start with a given text, ignoring case. */
  private def titleStartsWith(prefix: String): Condition =
    MOVIES.TITLE.likeIgnoreCase(escapeLike(prefix) + "%", '\\')

  /** Matches the values of a column that contain a given text, ignoring case. */
  private def containsText(column: Field[String], text: String): Condition =
    column.likeIgnoreCase("%" + escapeLike(text) + "%", '\\')

  /** The filters of the advanced search. A title, director or star left empty and a year left out are ignored. */
  private def searchCondition(title: String, year: Option[Int], director: String, star: String): Condition = {
    val filters = List(
      Option.when(title.nonEmpty)(containsText(MOVIES.TITLE, title)),
      year.map(y => MOVIES.YEAR.eq(Int.box(y))),
      Option.when(director.nonEmpty)(containsText(MOVIES.DIRECTOR, director)),
      Option.when(star.nonEmpty)(
        DSL.exists(
          dsl
            .selectOne()
            .from(STARS_IN_MOVIES)
            .join(STARS)
            .on(STARS.ID.eq(STARS_IN_MOVIES.STARID))
            .where(STARS_IN_MOVIES.MOVIEID.eq(MOVIES.ID))
            .and(containsText(STARS.NAME, star))
        )
      )
    ).flatten

    filters.foldLeft[Condition](DSL.noCondition())(_.and(_))
  }

  /** Matches the titles that contain every word of a text. With `prefixAll`, every word may be only the beginning of a
    * word, as in the full text search. With `prefixLast`, only the last word may be, as when someone is still typing.
    * Nothing matches a text without words.
    */
  private def titleHasWords(text: String, prefixLast: Boolean, prefixAll: Boolean = false): Condition = {
    val words = text.toLowerCase.split("[^\\p{L}\\p{N}]+").filter(_.nonEmpty).toList
    if (words.isEmpty) DSL.falseCondition()
    else {
      val query = words.zipWithIndex
        .map { case (word, index) =>
          if (prefixAll || (prefixLast && index == words.size - 1)) s"$word:*" else word
        }
        .mkString(" & ")
      DSL.condition("to_tsvector('simple', {0}) @@ to_tsquery('simple', {1})", MOVIES.TITLE, query)
    }
  }

  /** Looks up a movie by ID, including its rating, genres, and cast, returning None if no movie has that ID. */
  def findById(movieId: String): Option[MovieDetail] = {
    val rows = movieRows.where(MOVIES.ID.eq(movieId)).fetch().asScala.toList

    withGenresAndStars(rows).headOption
  }

  /** Returns the full detail of the movies with the given IDs, in the order of the IDs. An ID that matches no movie is
    * left out.
    */
  def findByIds(ids: List[String]): List[MovieDetail] =
    if (ids.isEmpty) Nil
    else {
      val found = withGenresAndStars(movieRows.where(MOVIES.ID.in(ids.asJava)).fetch().asScala.toList)
      val byId  = found.map(movie => movie.id -> movie).toMap
      ids.flatMap(byId.get)
    }

  /** Counts how many movies are tagged with a given genre. */
  def countByGenre(genreId: Int): Int =
    countOf(dsl.selectCount().from(GENRES_IN_MOVIES).where(GENRES_IN_MOVIES.GENREID.eq(Int.box(genreId))))

  /** Returns full detail for every movie tagged with a given genre. */
  def findByGenre(genreId: Int): List[MovieDetail] =
    withGenresAndStars(
      movieRows
        .join(GENRES_IN_MOVIES)
        .on(GENRES_IN_MOVIES.MOVIEID.eq(MOVIES.ID))
        .where(GENRES_IN_MOVIES.GENREID.eq(Int.box(genreId)))
        .orderBy(sortFields("title", "asc"): _*)
        .fetch()
        .asScala
        .toList
    )

  /** Returns a paginated, sorted page of movies tagged with a given genre. Genres and stars for the whole page are
    * batched into a fixed number of queries regardless of page size, rather than queried once per movie.
    */
  def findByGenreOptimized(
    genreId: Int,
    page: Int = 1,
    pageSize: Int = 12,
    sortBy: String = "title",
    sortOrder: String = "asc"
  ): List[MovieDetail] =
    withGenresAndStars(
      movieRows
        .join(GENRES_IN_MOVIES)
        .on(GENRES_IN_MOVIES.MOVIEID.eq(MOVIES.ID))
        .where(GENRES_IN_MOVIES.GENREID.eq(Int.box(genreId)))
        .orderBy(sortFields(sortBy, sortOrder): _*)
        .limit(math.max(pageSize, 1))
        .offset((math.max(page, 1) - 1) * math.max(pageSize, 1))
        .fetch()
        .asScala
        .toList
    )

  /** Returns full detail for every movie whose title starts with a given letter/prefix. */
  def findByTitle(letter: String): List[MovieDetail] =
    withGenresAndStars(
      movieRows
        .where(titleStartsWith(letter))
        .orderBy(sortFields("title", "asc"): _*)
        .fetch()
        .asScala
        .toList
    )

  /** Counts how many movies have a title starting with a given letter/prefix. */
  def countByTitle(letter: String): Int =
    countOf(dsl.selectCount().from(MOVIES).where(titleStartsWith(letter)))

  /** Returns a paginated, sorted page of movies whose title starts with a given letter/prefix, batched the same way as
    * findByGenreOptimized.
    */
  def findByTitleOptimized(
    letter: String,
    page: Int = 1,
    pageSize: Int = 12,
    sortBy: String = "title",
    sortOrder: String = "asc"
  ): List[MovieDetail] =
    withGenresAndStars(
      movieRows
        .where(titleStartsWith(letter))
        .orderBy(sortFields(sortBy, sortOrder): _*)
        .limit(math.max(pageSize, 1))
        .offset((math.max(page, 1) - 1) * math.max(pageSize, 1))
        .fetch()
        .asScala
        .toList
    )

  /** Returns a paginated, sorted page of movies matching any combination of title/year/director/star filters. Any
    * filter left empty/None is ignored.
    */
  def search(
    title: String,
    year: Option[Int],
    director: String,
    star: String,
    page: Int = 1,
    pageSize: Int = 12,
    sortBy: String = "title",
    sortOrder: String = "asc"
  ): List[MovieDetail] =
    withGenresAndStars(
      movieRows
        .where(searchCondition(title, year, director, star))
        .orderBy(sortFields(sortBy, sortOrder): _*)
        .limit(math.max(pageSize, 1))
        .offset((math.max(page, 1) - 1) * math.max(pageSize, 1))
        .fetch()
        .asScala
        .toList
    )

  /** Counts how many movies match the same filters as search, ignoring pagination. */
  def countSearch(title: String, year: Option[Int], director: String, star: String): Int =
    countOf(dsl.selectCount().from(MOVIES).where(searchCondition(title, year, director, star)))

  /** Returns a paginated page of movies whose title matches a full-text search query. */
  def fullTextSearch(query: String, page: Int = 1, pageSize: Int = 12): List[MovieDetail] =
    withGenresAndStars(
      movieRows
        .where(titleHasWords(query, prefixLast = false, prefixAll = true))
        .orderBy(sortFields("title", "asc"): _*)
        .limit(math.max(pageSize, 1))
        .offset((math.max(page, 1) - 1) * math.max(pageSize, 1))
        .fetch()
        .asScala
        .toList
    )

  /** Counts how many movies match a full-text search query. */
  def countFullTextSearch(query: String): Int =
    countOf(dsl.selectCount().from(MOVIES).where(titleHasWords(query, prefixLast = false, prefixAll = true)))

  /** Returns up to 10 (id, title) pairs for movies matching a full-text search query, for autocomplete suggestions. The
    * last word of the query may be unfinished, so "casabl" suggests "Casablanca Driver".
    */
  def autocomplete(query: String): List[(String, String)] =
    dsl
      .select(MOVIES.ID, MOVIES.TITLE)
      .from(MOVIES)
      .where(titleHasWords(query, prefixLast = true))
      .orderBy(sortFields("title", "asc"): _*)
      .limit(10)
      .fetch()
      .asScala
      .map(row => (row.get(MOVIES.ID), row.get(MOVIES.TITLE)))
      .toList
}
