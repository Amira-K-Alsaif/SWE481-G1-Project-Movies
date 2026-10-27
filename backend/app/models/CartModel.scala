package models

import java.time.LocalDate
import java.time.format.DateTimeParseException
import javax.inject.{Inject, Singleton}
import models.generated.Tables.{CREDITCARDS, CUSTOMERS, MOVIES, SALES}
import org.jooq.DSLContext
import scala.jdk.CollectionConverters._

@Singleton
class CartModel @Inject() (dsl: DSLContext) {

  /** Validates that a credit card matching the given number/name/expiration exists. Returns false if the card doesn't
    * exist.
    *
    * The card must also belong to the given customer, and an expiration that is not a valid date never matches.
    */
  def validateCard(
    customerId: Int,
    firstName: String,
    lastName: String,
    cardNumber: String,
    expiration: String
  ): Boolean =
    parseDate(expiration).exists { expirationDate =>
      dsl
        .selectOne()
        .from(CREDITCARDS)
        .join(CUSTOMERS)
        .on(CUSTOMERS.CCID.eq(CREDITCARDS.ID))
        .where(CUSTOMERS.ID.eq(Int.box(customerId)))
        .and(CREDITCARDS.ID.eq(cardNumber))
        .and(CREDITCARDS.FIRSTNAME.eq(firstName))
        .and(CREDITCARDS.LASTNAME.eq(lastName))
        .and(CREDITCARDS.EXPIRATION.eq(expirationDate))
        .fetch()
        .isNotEmpty
    }

  /** Records one sale row per cart item, associated with the given customer. */
  def recordSales(customerId: Int, items: List[String]): Unit =
    if (items.nonEmpty) {
      val today = LocalDate.now()
      val insert = items.foldLeft(
        dsl.insertInto(SALES, SALES.CUSTOMERID, SALES.MOVIEID, SALES.SALEDATE)
      )((statement, movieId) => statement.values(Int.box(customerId), movieId, today))
      insert.execute()
      ()
    }

  /** Finds the titles of the given movies, as a map from movie ID to title. Movies that do not exist are left out, and
    * an empty list of IDs does not query the database.
    */
  def findTitles(movieIds: List[String]): Map[String, String] =
    if (movieIds.isEmpty) Map.empty
    else
      dsl
        .select(MOVIES.ID, MOVIES.TITLE)
        .from(MOVIES)
        .where(MOVIES.ID.in(movieIds.asJava))
        .fetch()
        .asScala
        .map(row => row.get(MOVIES.ID) -> row.get(MOVIES.TITLE))
        .toMap

  /** Parses an ISO date (yyyy-MM-dd); returns None if the text is not a valid date. */
  private def parseDate(text: String): Option[LocalDate] =
    try Some(LocalDate.parse(text))
    catch { case _: DateTimeParseException => None }
}
