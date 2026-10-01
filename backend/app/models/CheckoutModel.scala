package models

import java.time.LocalDate
import javax.inject._
import org.jooq.DSLContext

/** Database access for checkout: credit cards and sales (jOOQ). */
@Singleton
class CheckoutModel @Inject() (dsl: DSLContext) {

  /** Checks that the payment information matches a credit card record. TODO (Phase 4): SELECT 1
    * FROM creditcards WHERE id = ? AND firstName = ? AND lastName = ? AND expiration = ?
    */
  def cardMatches(
      firstName: String,
      lastName: String,
      cardNumber: String,
      expiration: LocalDate
  ): Boolean = ???

  /** Records one sale per movie and returns the new sale ids. TODO (Phase 4): INSERT INTO sales
    * (customerId, movieId, saleDate) VALUES (?, ?, ?)
    */
  def insertSales(customerId: Int, movieIds: Seq[String], saleDate: LocalDate): Seq[Int] = ???
}
