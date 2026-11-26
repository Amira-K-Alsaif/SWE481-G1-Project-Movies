package models

import javax.inject.{Inject, Singleton}
import models.generated.Tables.{EMPLOYEES, GENRES, GENRES_IN_MOVIES, MOVIES, STARS, STARS_IN_MOVIES}
import org.jooq.{Configuration, DSLContext, TableField}
import org.jooq.impl.{DSL, SQLDataType}
import scala.jdk.CollectionConverters._
import scala.jdk.OptionConverters._

/** An employee account, as returned by credential lookup. */
case class Employee(email: String, fullname: String)

/** Thrown by EmployeeModel.addMovie when a movie with the same title, year and director already exists. The controller
  * answers 409 { "error": "Movie already exists" }.
  */
class MovieAlreadyExistsException(message: String) extends RuntimeException(message)

@Singleton
class EmployeeModel @Inject() (dsl: DSLContext) {

  /** Looks up an employee by email and password, returning None if no employee matches both. */
  def authenticate(email: String, password: String): Option[Employee] =
    dsl
      .select(EMPLOYEES.EMAIL, EMPLOYEES.FULLNAME)
      .from(EMPLOYEES)
      .where(EMPLOYEES.EMAIL.eq(email).and(EMPLOYEES.PASSWORD.eq(password)))
      .fetchOptional()
      .toScala
      .map(r => Employee(r.get(EMPLOYEES.EMAIL), Option(r.get(EMPLOYEES.FULLNAME)).getOrElse("")))

  /** Looks up an employee by email (for the employee of a live session), returning None if there is none. */
  def findByEmail(email: String): Option[Employee] =
    dsl
      .select(EMPLOYEES.EMAIL, EMPLOYEES.FULLNAME)
      .from(EMPLOYEES)
      .where(EMPLOYEES.EMAIL.eq(email))
      .fetchOptional()
      .toScala
      .map(r => Employee(r.get(EMPLOYEES.EMAIL), Option(r.get(EMPLOYEES.FULLNAME)).getOrElse("")))

  /** Inserts a new star with a generated ID, optionally including a birth year, and returns the new star's ID. */
  def insertStar(name: String, birthYear: Option[Int]): String =
    dsl.transactionResult { (_: Configuration) =>
      lockDashboardWrites()
      val id = nextStarId()
      createStar(id, name, birthYear)
      id
    }

  /** Waits until no other dashboard write holds the lock, then holds it until the current transaction ends. */
  private def lockDashboardWrites(): Unit =
    dsl
      .select(DSL.function("pg_advisory_xact_lock", SQLDataType.OTHER, DSL.value(Long.box(EmployeeModel.WriteLockKey))))
      .fetch()

  /** The highest number of the ids made of `prefix` and digits (e.g. nm0000123), or 0 when there is none. */
  private def highestNumber(id: TableField[_, String], prefix: String): Int =
    Option(
      dsl
        .select(DSL.max(DSL.substring(id, prefix.length + 1).cast(SQLDataType.INTEGER)))
        .from(id.getTable)
        .where(id.likeRegex(s"^$prefix[0-9]{1,9}$$"))
        .fetchOne(0, classOf[Integer])
    ).map(_.intValue).getOrElse(0)

  /** The id after the highest star id, in the nm0000000 format used by the data and the XML import. */
  private def nextStarId(): String = f"nm${highestNumber(STARS.ID, "nm") + 1}%07d"

  private def createStar(id: String, name: String, birthYear: Option[Int]): Unit =
    dsl
      .insertInto(STARS)
      .set(STARS.ID, id)
      .set(STARS.NAME, name)
      .set(STARS.BIRTHYEAR, birthYear.map(Int.box).orNull)
      .execute()

  /** Returns the database schema (table name, column name, data type) for every column in the public schema, used to
    * populate dashboard form metadata.
    */
  def getMetadata(): List[Map[String, String]] = {
    val columns    = DSL.table(DSL.name("information_schema", "columns"))
    val schema     = DSL.field(DSL.name("table_schema"), classOf[String])
    val table      = DSL.field(DSL.name("table_name"), classOf[String])
    val column     = DSL.field(DSL.name("column_name"), classOf[String])
    val columnType = DSL.field(DSL.name("data_type"), classOf[String])
    val position   = DSL.field(DSL.name("ordinal_position"), classOf[Integer])
    dsl
      .select(table, column, columnType)
      .from(columns)
      .where(schema.eq("public"))
      .orderBy(table, position)
      .fetch()
      .asScala
      .map(r => Map("table" -> r.get(table), "column" -> r.get(column), "type" -> r.get(columnType)))
      .toList
  }

  /** Inserts a new movie along with a single genre and star, creating the genre and/or star first if they don't already
    * exist by name, and returns the new movie's ID. Everything is inserted in one transaction. Throws
    * MovieAlreadyExistsException when a movie with the same title, year and director already exists.
    */
  def addMovie(
    title: String,
    year: Int,
    director: String,
    starName: String,
    genreName: String
  ): String =
    dsl.transactionResult { (_: Configuration) =>
      // Under the lock, two identical requests cannot both see "no such movie" and both insert it
      lockDashboardWrites()
      val sameMovie = MOVIES.TITLE.eq(title).and(MOVIES.YEAR.eq(Int.box(year))).and(MOVIES.DIRECTOR.eq(director))
      if (dsl.fetchExists(MOVIES, sameMovie))
        throw new MovieAlreadyExistsException(s"Movie '$title' ($year, $director) already exists")

      val starId = dsl
        .select(STARS.ID)
        .from(STARS)
        .where(STARS.NAME.eq(starName))
        .orderBy(STARS.ID)
        .limit(1)
        .fetchOptional(STARS.ID)
        .toScala
        .getOrElse {
          val id = nextStarId()
          createStar(id, starName, None)
          id
        }
      val genreId = dsl
        .select(GENRES.ID)
        .from(GENRES)
        .where(GENRES.NAME.eq(genreName))
        .orderBy(GENRES.ID)
        .limit(1)
        .fetchOptional(GENRES.ID)
        .toScala
        .getOrElse(dsl.insertInto(GENRES).set(GENRES.NAME, genreName).returning(GENRES.ID).fetchOne().getId)

      val movieId = f"tt${highestNumber(MOVIES.ID, "tt") + 1}%07d"
      dsl
        .insertInto(MOVIES)
        .set(MOVIES.ID, movieId)
        .set(MOVIES.TITLE, title)
        .set(MOVIES.YEAR, Int.box(year))
        .set(MOVIES.DIRECTOR, director)
        .execute()
      dsl
        .insertInto(GENRES_IN_MOVIES)
        .set(GENRES_IN_MOVIES.GENREID, genreId)
        .set(GENRES_IN_MOVIES.MOVIEID, movieId)
        .execute()
      dsl
        .insertInto(STARS_IN_MOVIES)
        .set(STARS_IN_MOVIES.STARID, starId)
        .set(STARS_IN_MOVIES.MOVIEID, movieId)
        .execute()
      movieId
    }
}

object EmployeeModel {

  /** The PostgreSQL advisory lock key taken (with pg_advisory_xact_lock) by every write that creates star or movie ids.
    * The writes wait for each other, so two of them never pick the same new id or add the same movie twice.
    */
  val WriteLockKey: Long = 481001L
}
