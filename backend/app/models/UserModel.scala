package models

import javax.inject.{Inject, Singleton}
import models.generated.Tables.CUSTOMERS
import org.jooq.DSLContext
import scala.jdk.OptionConverters._

/** A customer account, as returned by credential lookup. */
case class User(id: Int, firstname: String, lastname: String, email: String)

@Singleton
class UserModel @Inject() (dsl: DSLContext) {

  /** Looks up a customer by email and password, returning None if no row matches both. */
  def findByCredentials(email: String, password: String): Option[User] =
    dsl
      .select(CUSTOMERS.ID, CUSTOMERS.FIRSTNAME, CUSTOMERS.LASTNAME, CUSTOMERS.EMAIL)
      .from(CUSTOMERS)
      .where(CUSTOMERS.EMAIL.eq(email).and(CUSTOMERS.PASSWORD.eq(password)))
      .limit(1)
      .fetchOptional()
      .toScala
      .map(r =>
        User(
          r.get(CUSTOMERS.ID).intValue,
          Option(r.get(CUSTOMERS.FIRSTNAME)).getOrElse(""),
          Option(r.get(CUSTOMERS.LASTNAME)).getOrElse(""),
          r.get(CUSTOMERS.EMAIL)
        )
      )
}
