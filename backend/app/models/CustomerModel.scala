package models

import javax.inject._
import org.jooq.DSLContext
import generated.tables.pojos._

/** Database access for customers (jOOQ). */
@Singleton
class CustomerModel @Inject() (dsl: DSLContext) {

  /** Finds one customer by email (used by login). TODO (Phase 4): SELECT * FROM customers WHERE
    * email = ?
    */
  def findByEmail(email: String): Option[Customers] = ???
}
